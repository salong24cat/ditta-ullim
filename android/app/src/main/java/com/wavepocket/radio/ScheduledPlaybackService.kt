package com.wavepocket.radio

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.PlayerTransferState
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class ScheduledPlaybackService : MediaLibraryService() {
    private var castPlayer: CastPlayer? = null
    private var mediaSession: MediaLibrarySession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null
    private var reconnectJob: Job? = null
    private var stableJob: Job? = null
    private var reconnectAttempts = 0

    override fun onCreate() {
        super.onCreate()
        // Radio streams often redirect http -> https; ExoPlayer refuses cross-protocol redirects by default.
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent(RADIO_USER_AGENT)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(DefaultDataSource.Factory(this, httpDataSourceFactory))
        ListeningAudioSettings.load(this)
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(ListeningAudioProcessor()))
                    .build()
            }
        }
        val localPlayer = ExoPlayer.Builder(this, renderers)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                volume = 1f
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true
                )
            }
        castPlayer = CastPlayer.Builder(this)
            .setLocalPlayer(localPlayer)
            .setTransferCallback { sourcePlayer, targetPlayer ->
                if (targetPlayer is RemoteCastPlayer && sourcePlayer.mediaItemCount > CAST_QUEUE_BATCH_SIZE) {
                    // Cast's load message has a 512 KiB ceiling. Let the activity rebuild a
                    // playable queue as small insertions after the route becomes active.
                    PlayerTransferState.fromPlayer(sourcePlayer)
                        .buildUpon()
                        .setMediaItems(emptyList())
                        .setCurrentMediaItemIndex(0)
                        .setCurrentPosition(0L)
                        .build()
                        .setToPlayer(targetPlayer)
                } else {
                    CastPlayer.TransferCallback.DEFAULT.transferState(sourcePlayer, targetPlayer)
                }
            }
            .build()
        castPlayer?.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                NowPlayingWidgetSupport.updateFromPlayer(this@ScheduledPlaybackService, player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                reconnectJob?.cancel()
                stableJob?.cancel()
                reconnectAttempts = 0
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) reconnectJob?.cancel()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    stableJob?.cancel()
                    stableJob = serviceScope.launch {
                        delay(30_000L)
                        reconnectAttempts = 0
                    }
                } else {
                    stableJob?.cancel()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val player = castPlayer ?: return
                val mediaId = player.currentMediaItem?.mediaId ?: return
                if (!mediaId.startsWith("station:")) return
                if (error.errorCode !in setOf(
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
                        PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                    )) return
                reconnectJob?.cancel()
                val waitMs = radioReconnectDelayMs(reconnectAttempts++)
                reconnectJob = serviceScope.launch {
                    delay(waitMs)
                    if (player.currentMediaItem?.mediaId == mediaId && player.playWhenReady) {
                        player.prepare()
                        player.play()
                    }
                }
            }
        })
        localPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                ListeningAudioSettings.audioSessionId = audioSessionId
                if (audioSessionId != 0) {
                    AudioEqualizerManager.attach(this@ScheduledPlaybackService, audioSessionId)
                    AudioEnhancementManager.attach(this@ScheduledPlaybackService, audioSessionId)
                } else {
                    AudioEnhancementManager.detach()
                }
            }
        })
        localPlayer.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                AudioPipelineDiagnostics.onAudioInputFormatChanged(format)
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                AudioPipelineDiagnostics.onAudioDecoderInitialized(decoderName)
            }
        })
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaSession = MediaLibrarySession.Builder(this, requireNotNull(castPlayer), object : MediaLibrarySession.Callback {

            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(
                if (isAllowedBrowser(browser)) LibraryResult.ofItem(folder(ROOT_ID, "디따울림"), params)
                else LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params)
            )

            override fun onGetChildren(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                if (!isAllowedBrowser(browser)) {
                    return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED, params))
                }
                if (page < 0 || pageSize <= 0) {
                    return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, params))
                }
                val data = AppStorage(this@ScheduledPlaybackService).load()
                val all = when (parentId) {
                    ROOT_ID -> listOf(folder(MUSIC_ID, "내 음악"), folder(RADIO_ID, "라디오"))
                    MUSIC_ID -> data.tracks.mapNotNull { track ->
                        track.uri.takeIf(String::isNotBlank)?.let { uri ->
                            playable("$TRACK_PREFIX${track.id}", uri, track.title, track.artist, track.album)
                        }
                    }
                    RADIO_ID -> data.stations.filter(::isPermittedStation).map { station ->
                        playable("$STATION_PREFIX${station.id}", station.url, station.name, "라디오")
                    }
                    else -> emptyList()
                }
                val start = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
                val end = (start.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
                return Futures.immediateFuture(LibraryResult.ofItemList(all.subList(start, end), params))
            }

            override fun onGetItem(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                mediaId: String
            ): ListenableFuture<LibraryResult<MediaItem>> {
                if (!isAllowedBrowser(browser)) {
                    return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED))
                }
                val item = browserItem(mediaId)
                return Futures.immediateFuture(
                    if (item == null) LibraryResult.ofError(LibraryResult.RESULT_ERROR_PERMISSION_DENIED)
                    else LibraryResult.ofItem(item, null)
                )
            }

            override fun onSetMediaItems(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>,
                startIndex: Int,
                startPositionMs: Long
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val resolved = mediaItems.mapNotNull { requested ->
                    browserItem(requested.mediaId) ?: if (requested.mediaId.startsWith(TRACK_PREFIX) || requested.mediaId.startsWith(STATION_PREFIX)) null else requested
                }
                return if (resolved.isEmpty() || resolved.size != mediaItems.size) {
                    Futures.immediateFailedFuture(IllegalArgumentException("Unknown or unauthorized browser item"))
                } else Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(resolved, startIndex.coerceIn(0, resolved.lastIndex), startPositionMs)
                )
            }
        })
            .setSessionActivity(sessionActivity)
            .build()
        restoreSleepTimer()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    private fun browserItem(mediaId: String): MediaItem? {
        val data = AppStorage(this).load()
        return when {
            mediaId.startsWith(TRACK_PREFIX) -> data.tracks.firstOrNull { it.id == mediaId.removePrefix(TRACK_PREFIX) }
                ?.takeIf { it.uri.isNotBlank() }
                ?.let { playable(mediaId, it.uri, it.title, it.artist, it.album) }
            mediaId.startsWith(STATION_PREFIX) -> data.stations.firstOrNull { it.id == mediaId.removePrefix(STATION_PREFIX) }
                ?.takeIf(::isPermittedStation)
                ?.let { playable(mediaId, it.url, it.name, "라디오") }
            mediaId == ROOT_ID -> folder(ROOT_ID, "디따울림")
            mediaId == MUSIC_ID -> folder(MUSIC_ID, "내 음악")
            mediaId == RADIO_ID -> folder(RADIO_ID, "라디오")
            else -> null
        }
    }

    private fun isAllowedBrowser(controller: MediaSession.ControllerInfo): Boolean =
        controller.packageName == packageName || controller.packageName == ANDROID_AUTO_PACKAGE

    private fun isPermittedStation(station: Station): Boolean = station.permissionConfirmed &&
        (station.url.startsWith("http://", true) || station.url.startsWith("https://", true))

    private fun folder(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build())
        .build()

    private fun playable(id: String, uri: String, title: String, artist: String, album: String = ""): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
            .setIsBrowsable(false).setIsPlayable(true).build())
        .build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_SET_SLEEP_TIMER -> {
                val deadline = intent.getLongExtra(EXTRA_SLEEP_TIMER_DEADLINE, 0L)
                if (deadline > System.currentTimeMillis()) {
                    getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE).edit()
                        .putLong(SLEEP_TIMER_DEADLINE_KEY, deadline)
                        .apply()
                    scheduleSleepTimer(deadline)
                }
            }
            ACTION_CANCEL_SLEEP_TIMER -> {
                sleepTimerJob?.cancel()
                sleepTimerJob = null
                getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE).edit()
                    .remove(SLEEP_TIMER_DEADLINE_KEY)
                    .apply()
            }
            ACTION_SLEEP_AFTER_RECORDING -> castPlayer?.pause()
        }
        if (intent?.action == ACTION_PLAY) {
            val stationName = intent.getStringExtra(EXTRA_STATION_NAME) ?: "예약 방송"
            val stationUrl = intent.getStringExtra(EXTRA_STATION_URL)
            if (!stationUrl.isNullOrBlank()) {
                val item = MediaItem.Builder()
                    .setMediaId("station:scheduled:${stationUrl.hashCode()}")
                    .setUri(stationUrl)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(stationName)
                            .setArtist("예약 재생")
                            .build()
                    )
                    .build()
                runCatching {
                    castPlayer?.apply {
                        setMediaItem(item)
                        prepare()
                        play()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        reconnectJob?.cancel()
        stableJob?.cancel()
        serviceScope.cancel()
        AudioEqualizerManager.detach()
        AudioEnhancementManager.detach()
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        castPlayer = null
        super.onDestroy()
    }

    private fun restoreSleepTimer() {
        val preferences = getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE)
        val deadline = runCatching { preferences.getLong(SLEEP_TIMER_DEADLINE_KEY, 0L) }.getOrDefault(0L)
        if (deadline > System.currentTimeMillis()) scheduleSleepTimer(deadline)
        else preferences.edit().remove(SLEEP_TIMER_DEADLINE_KEY).apply()
    }

    private fun scheduleSleepTimer(deadline: Long) {
        sleepTimerJob?.cancel()
        sleepTimerJob = serviceScope.launch {
            delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
            val preferences = getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE)
            val currentDeadline = runCatching { preferences.getLong(SLEEP_TIMER_DEADLINE_KEY, 0L) }.getOrDefault(0L)
            if (currentDeadline == deadline) {
                castPlayer?.stop()
                preferences.edit().remove(SLEEP_TIMER_DEADLINE_KEY).apply()
            }
        }
    }

    companion object {
        private const val ROOT_ID = "root"
        private const val MUSIC_ID = "music"
        private const val RADIO_ID = "radio"
        private const val TRACK_PREFIX = "library-track:"
        private const val STATION_PREFIX = "library-station:"
        private const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
        const val ACTION_PLAY = "com.wavepocket.radio.action.PLAY_SCHEDULED_STATION"
        const val ACTION_SET_SLEEP_TIMER = "com.wavepocket.radio.action.SET_SLEEP_TIMER"
        const val ACTION_CANCEL_SLEEP_TIMER = "com.wavepocket.radio.action.CANCEL_SLEEP_TIMER"
        const val ACTION_SLEEP_AFTER_RECORDING = "com.wavepocket.radio.action.SLEEP_AFTER_RECORDING"
        const val EXTRA_STATION_NAME = "scheduled_station_name"
        const val EXTRA_STATION_URL = "scheduled_station_url"
        const val EXTRA_SLEEP_TIMER_DEADLINE = "sleep_timer_deadline_ms"
    }
}
