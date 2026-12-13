package com.wavepocket.radio

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun crossfadePromotionReady(
    currentIndex: Int,
    expectedIndex: Int,
    currentMediaId: String?,
    incomingMediaId: String?,
    playbackState: Int
): Boolean = currentIndex == expectedIndex && currentMediaId == incomingMediaId && playbackState == Player.STATE_READY

internal data class CrossfadeFadeWindow(val startPositionMs: Long, val durationMs: Long)

internal fun crossfadeFadeWindow(currentPositionMs: Long, trackDurationMs: Long, configuredDurationMs: Long): CrossfadeFadeWindow? {
    if (currentPositionMs < 0L || trackDurationMs <= currentPositionMs || configuredDurationMs <= 0L) return null
    return CrossfadeFadeWindow(currentPositionMs, minOf(configuredDurationMs, trackDurationMs - currentPositionMs))
}

/**
 * Side-effect-free coordinator for a local two-player crossfade. Kept for deterministic policy
 * tests; [LocalCrossfadeController] below is the executable integration layer.
 */
internal class CrossfadeRuntime {
    enum class Phase { IDLE, PREPARING, FADING, PROMOTING }
    enum class CancelReason { PAUSE, SEEK, ROUTE_CHANGE, QUEUE_CHANGE, REPEAT_OR_SHUFFLE, ERROR, APP_VOLUME, ALARM_FADE }
    enum class CommandType { PREPARE_SHADOW_MUTED, PLAY_SHADOW_MUTED, SET_GAINS, SEEK_MAIN_TO_SHADOW, RESTORE_MAIN_GAIN, RELEASE_SHADOW }

    data class Command(
        val type: CommandType,
        val mainGain: Float = 1f,
        val shadowGain: Float = 0f,
        val positionMs: Long? = null
    )

    data class State(val phase: Phase, val mainId: String?, val shadowId: String?, val generation: Long)

    private var phase = Phase.IDLE
    private var mainId: String? = null
    private var shadowId: String? = null
    private var generation = 0L

    fun prepare(mainId: String, nextId: String, localRoute: Boolean, enabled: Boolean,
                repeatOrShuffle: Boolean, appOrAlarmFadeActive: Boolean): List<Command> {
        cancel(CancelReason.QUEUE_CHANGE)
        if (!localRoute || !enabled || repeatOrShuffle || appOrAlarmFadeActive ||
            mainId.isBlank() || nextId.isBlank() || mainId == nextId) return emptyList()
        this.mainId = mainId
        this.shadowId = nextId
        phase = Phase.PREPARING
        return listOf(Command(CommandType.PREPARE_SHADOW_MUTED))
    }

    fun shadowReady(mainStillPlaying: Boolean, appOrAlarmFadeActive: Boolean): List<Command> {
        if (phase != Phase.PREPARING || !mainStillPlaying || appOrAlarmFadeActive) return cancel(CancelReason.ERROR)
        phase = Phase.FADING
        return listOf(Command(CommandType.PLAY_SHADOW_MUTED))
    }

    fun gains(outgoing: Float, incoming: Float, bothAdvancing: Boolean, appOrAlarmFadeActive: Boolean): List<Command> {
        if (phase != Phase.FADING) return emptyList()
        if (!bothAdvancing || appOrAlarmFadeActive) return cancel(if (appOrAlarmFadeActive) CancelReason.APP_VOLUME else CancelReason.ERROR)
        return listOf(Command(CommandType.SET_GAINS, outgoing.coerceIn(0f, 1f), incoming.coerceIn(0f, 1f)))
    }

    fun fadeComplete(shadowPositionMs: Long, mainReady: Boolean, sameRoute: Boolean): List<Command> {
        if (phase != Phase.FADING || shadowPositionMs < 0 || !mainReady || !sameRoute) return cancel(CancelReason.ERROR)
        phase = Phase.PROMOTING
        return listOf(Command(CommandType.SEEK_MAIN_TO_SHADOW, positionMs = shadowPositionMs))
    }

    fun mainAlignedAndReady(mainId: String, shadowId: String): List<Command> {
        if (phase != Phase.PROMOTING || this.mainId != mainId || this.shadowId != shadowId) return cancel(CancelReason.ERROR)
        val commands = listOf(Command(CommandType.RESTORE_MAIN_GAIN), Command(CommandType.RELEASE_SHADOW))
        reset()
        return commands
    }

    fun cancel(reason: CancelReason): List<Command> {
        if (phase == Phase.IDLE) { generation++; return emptyList() }
        val commands = listOf(Command(CommandType.RELEASE_SHADOW), Command(CommandType.RESTORE_MAIN_GAIN))
        reset()
        return commands
    }

    fun state() = State(phase, mainId, shadowId, generation)

    private fun reset() {
        phase = Phase.IDLE
        mainId = null
        shadowId = null
        generation++
    }
}

/**
 * Executes a local-only overlap while leaving the supplied Player (normally the service's
 * CastPlayer facade) authoritative for its queue and MediaSession. Callbacks intentionally keep
 * settings and route/alarm/app-volume policy in the service; all reads are live on every poll.
 *
 * The service must create the shadow ExoPlayer with its normal data-source/renderers/audio
 * processors and audio attributes, but with handleAudioFocus=false; this class never requests
 * focus. Do not reuse the authoritative local ExoPlayer as shadow. Call [start] once after players
 * are created, and [release] before the service releases either player.
 */
@UnstableApi
internal class LocalCrossfadeController(
    private val scope: CoroutineScope,
    private val mainPlayer: () -> Player?,
    private val createShadowPlayer: () -> ExoPlayer,
    private val configuredSeconds: () -> Int,
    private val localRoute: () -> Boolean,
    private val conflictingFadeActive: () -> Boolean,
    private val baseVolume: () -> Float,
    private val pollIntervalMs: Long = 50L
) {
    private var shadow: ExoPlayer? = null
    private var pollJob: Job? = null
    private var listenerPlayer: Player? = null
    private var fading = false
    private var promoting = false
    private var expectedIndex = C.INDEX_UNSET
    private var outgoingId: String? = null
    private var incomingId: String? = null
    private var fadeDurationMs = 0L
    private var fadeStartPositionMs = 0L
    private var fadeHasStarted = false
    private var lastMainGain = 1f
    private var lastShadowGain = 0f
    private var ignoredDiscontinuity = false
    private var promotionStartedAtMs = 0L
    private val promotionTimeoutMs = 15_000L
    private val promotionGuardMs = 120L

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            if (promoting && mediaItem?.mediaId == incomingId) return
            cancelAndRestore()
        }
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (promoting && mainPlayer()?.currentMediaItem?.mediaId == incomingId) return
            cancelAndRestore()
        }
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            val expected = promoting && ignoredDiscontinuity &&
                oldPosition.mediaItemIndex != expectedIndex && newPosition.mediaItemIndex == expectedIndex &&
                mainPlayer()?.currentMediaItem?.mediaId == incomingId
            if (expected) ignoredDiscontinuity = false else cancelAndRestore()
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { if (!playWhenReady) cancelAndRestore() }
        override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) cancelAndRestore() }
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = cancelAndRestore()
        override fun onRepeatModeChanged(repeatMode: Int) = cancelAndRestore()
        override fun onPlayerError(error: PlaybackException) = cancelAndRestore()
    }

    private val shadowListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) = cancelAndRestore()
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (fading && !promoting && playbackState == Player.STATE_IDLE) cancelAndRestore()
        }
    }

    fun start() {
        if (pollJob != null) return
        pollJob = scope.launch {
            while (true) {
                runCatching { tick() }.onFailure { cancelAndRestore() }
                delay(pollIntervalMs.coerceAtLeast(20L))
            }
        }
    }

    private fun tick() {
        val main = mainPlayer()
        if (main !== listenerPlayer) {
            listenerPlayer?.removeListener(listener)
            cancelAndRestore()
            listenerPlayer = main
            main?.addListener(listener)
        }
        if (main == null) { cancelAndRestore(); return }
        if (!localRoute() || conflictingFadeActive() ||
            !main.playWhenReady || main.shuffleModeEnabled || main.repeatMode != Player.REPEAT_MODE_OFF
        ) { cancelAndRestore(); return }
        if (promoting) {
            if (System.currentTimeMillis() - promotionStartedAtMs > promotionTimeoutMs) {
                cancelAndRestore(); return
            }
            if (crossfadePromotionReady(
                    main.currentMediaItemIndex, expectedIndex, main.currentMediaItem?.mediaId, incomingId, main.playbackState
                )) finish()
            return
        }
        if (main.playbackState != Player.STATE_READY) { cancelAndRestore(); return }

        val duration = main.duration
        val index = main.currentMediaItemIndex
        val next = main.nextMediaItemIndex
        if (duration <= 0L || duration == C.TIME_UNSET || index == C.INDEX_UNSET || next == C.INDEX_UNSET || next !in 0 until main.mediaItemCount) {
            cancelAndRestore(); return
        }
        val current = main.currentMediaItem ?: run { cancelAndRestore(); return }
        val nextItem = main.getMediaItemAt(next)
        if (current.mediaId.isBlank() || nextItem.mediaId.isBlank() || current.mediaId == nextItem.mediaId) {
            cancelAndRestore(); return
        }
        val seconds = configuredSeconds().coerceIn(0, 12)
        if (seconds == 0) { cancelAndRestore(); return }
        val windowMs = minOf(seconds * 1_000L, duration)
        val startAt = duration - windowMs
        val prepareAt = (startAt - minOf(10_000L, windowMs)).coerceAtLeast(0L)
        if (main.currentPosition < prepareAt) { if (fading) cancelAndRestore(); return }
        if (!fading) {
            begin(main, nextItem, next, current.mediaId, windowMs, startAt) ?: return
        }
        val sh = shadow ?: run { cancelAndRestore(); return }
        if (main.currentMediaItem?.mediaId != outgoingId || main.nextMediaItemIndex != expectedIndex ||
            sh.currentMediaItem?.mediaId != incomingId || main.playbackState != Player.STATE_READY || !main.playWhenReady
        ) { cancelAndRestore(); return }
        // A changed main volume indicates that app/user volume or a scheduled alarm fade owns it.
        if (kotlin.math.abs(main.volume - lastMainGain * safeBaseVolume()) > 0.025f) { cancelAndRestore(); return }
        if (conflictingFadeActive()) { cancelAndRestore(); return }
        if (sh.playbackState != Player.STATE_READY) {
            if (sh.playWhenReady) cancelAndRestore()
            return
        }
        if (main.currentPosition < startAt) return
        if (!fadeHasStarted) {
            val window = crossfadeFadeWindow(main.currentPosition, duration, fadeDurationMs) ?: run {
                cancelAndRestore()
                return
            }
            fadeStartPositionMs = window.startPositionMs
            fadeDurationMs = window.durationMs
            fadeHasStarted = true
        }
        if (!sh.isPlaying) sh.play()
        val elapsed = (main.currentPosition - fadeStartPositionMs).coerceIn(0L, fadeDurationMs)
        val progress = elapsed.toFloat() / fadeDurationMs.coerceAtLeast(1L)
        lastMainGain = 1f - progress
        lastShadowGain = progress
        main.volume = safeBaseVolume() * lastMainGain
        sh.volume = safeBaseVolume() * lastShadowGain
        if (fadeDurationMs - elapsed <= promotionGuardMs) {
            promoting = true
            promotionStartedAtMs = System.currentTimeMillis()
            main.volume = 0f
            ignoredDiscontinuity = true
            main.seekTo(expectedIndex, sh.currentPosition)
        }
    }

    private fun begin(main: Player, item: androidx.media3.common.MediaItem, nextIndex: Int, fromId: String, duration: Long, startAt: Long): Unit? {
        val fresh = runCatching { createShadowPlayer() }.getOrNull() ?: run { cancelAndRestore(); return null }
        shadow = fresh
        outgoingId = fromId
        incomingId = item.mediaId
        expectedIndex = nextIndex
        fadeDurationMs = duration
        fadeStartPositionMs = startAt
        fadeHasStarted = false
        fresh.addListener(shadowListener)
        lastMainGain = 1f
        lastShadowGain = 0f
        fading = true
        fresh.volume = 0f
        fresh.playbackParameters = main.playbackParameters
        fresh.setMediaItem(item, 0L)
        fresh.prepare()
        // A prepared shadow remains paused and silent until the fade window begins.
        return Unit
    }

    private fun safeBaseVolume() = baseVolume().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_PLAYBACK_VOLUME

    private fun finish() {
        val main = mainPlayer()
        if (main != null) main.volume = safeBaseVolume()
        releaseShadow()
        fading = false
        promoting = false
        outgoingId = null
        incomingId = null
        expectedIndex = C.INDEX_UNSET
        ignoredDiscontinuity = false
        promotionStartedAtMs = 0L
    }

    private fun cancelAndRestore() {
        val active = fading || promoting
        releaseShadow()
        if (active) mainPlayer()?.volume = safeBaseVolume()
        fading = false
        promoting = false
        outgoingId = null
        incomingId = null
        expectedIndex = C.INDEX_UNSET
        ignoredDiscontinuity = false
        promotionStartedAtMs = 0L
        lastMainGain = 1f
        lastShadowGain = 0f
    }

    private fun releaseShadow() {
        shadow?.let { runCatching { it.removeListener(shadowListener); it.pause(); it.volume = 0f; it.clearMediaItems(); it.release() } }
        shadow = null
    }

    fun release() {
        pollJob?.cancel()
        pollJob = null
        listenerPlayer?.removeListener(listener)
        listenerPlayer = null
        cancelAndRestore()
    }

    /** Stop any in-flight overlap immediately, e.g. before a service-owned alarm starts. */
    fun cancel() = cancelAndRestore()
}
