package com.wavepocket.radio

/**
 * Deterministic policy/state machine for a two-player crossfade.
 *
 * This class deliberately does not own ExoPlayers or mutate a Media3 queue. The service is
 * responsible for preparing a shadow player from the authoritative queue's next item, keeping
 * it silent until ready, and atomically promoting the queue at [PromotionPoint.INCOMING_AUDIBLE].
 * Keeping those side effects outside this state machine makes route changes and player failures
 * explicit instead of allowing a hidden second player to diverge from the MediaSession queue.
 */
internal class CrossfadeEngine {
    enum class PromotionPoint { NONE, INCOMING_AUDIBLE, COMPLETE }

    data class Snapshot(
        val outgoingId: String,
        val incomingId: String,
        val durationMs: Long,
        val elapsedMs: Long,
        val outgoingGain: Float,
        val incomingGain: Float,
        val promotionPoint: PromotionPoint
    )

    private var transition: Snapshot? = null
    private var generation = 0L

    /** Starts a transition only for finite-duration, locally managed, consecutive queue items. */
    fun begin(
        outgoingId: String,
        incomingId: String,
        outgoingDurationMs: Long,
        positionMs: Long,
        configuredSeconds: Int,
        outgoingPlaying: Boolean,
        incomingReady: Boolean,
        isLocalRoute: Boolean,
        repeatOne: Boolean
    ): Snapshot? {
        cancel()
        val seconds = configuredSeconds.coerceIn(0, 12)
        if (seconds == 0 || !outgoingPlaying || !incomingReady || !isLocalRoute || repeatOne ||
            outgoingId.isBlank() || incomingId.isBlank() || outgoingId == incomingId ||
            outgoingDurationMs <= 0L || positionMs < 0L
        ) return null
        val duration = minOf(seconds * 1_000L, outgoingDurationMs)
        if (duration <= 0L || positionMs >= outgoingDurationMs) return null
        val startAt = outgoingDurationMs - duration
        if (positionMs < startAt) return null
        val progress = ((positionMs - startAt).toDouble() / duration).coerceIn(0.0, 1.0).toFloat()
        val promotion = if (progress > 0f) PromotionPoint.INCOMING_AUDIBLE else PromotionPoint.NONE
        return Snapshot(
            outgoingId, incomingId, duration, (positionMs - startAt).coerceIn(0L, duration),
            1f - progress, progress, promotion
        ).also { transition = it }
    }

    /** Advances using outgoing media time; call only while both players are actively advancing. */
    fun update(outgoingId: String, incomingId: String, positionMs: Long, outgoingDurationMs: Long): Snapshot? {
        val active = transition ?: return null
        if (active.outgoingId != outgoingId || active.incomingId != incomingId ||
            positionMs < 0L || outgoingDurationMs <= 0L
        ) {
            cancel()
            return null
        }
        val elapsed = (positionMs - (outgoingDurationMs - active.durationMs)).coerceIn(0L, active.durationMs)
        val progress = elapsed.toDouble().div(active.durationMs).toFloat().coerceIn(0f, 1f)
        val promotion = when {
            progress >= 1f -> PromotionPoint.COMPLETE
            progress > 0f -> PromotionPoint.INCOMING_AUDIBLE
            else -> PromotionPoint.NONE
        }
        return active.copy(
            elapsedMs = elapsed,
            outgoingGain = 1f - progress,
            incomingGain = progress,
            promotionPoint = promotion
        ).also { transition = it }
    }

    /** Cancels on pause, seek, route/player change, explicit queue edit, stop, or an error. */
    fun cancel() {
        generation++
        transition = null
    }

    fun active(): Snapshot? = transition
    fun generation(): Long = generation

    companion object {
        fun clampSeconds(seconds: Int): Int = seconds.coerceIn(0, 12)
    }
}
