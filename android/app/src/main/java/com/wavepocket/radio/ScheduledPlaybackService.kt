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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class ScheduledPlaybackService : MediaSessionService() {
    private var castPlayer: CastPlayer? = null
    private var mediaSession: MediaSession? = null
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
        mediaSession = MediaSession.Builder(this, requireNotNull(castPlayer))
            .setSessionActivity(sessionActivity)
            .build()
        restoreSleepTimer()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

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
        const val ACTION_PLAY = "com.wavepocket.radio.action.PLAY_SCHEDULED_STATION"
        const val ACTION_SET_SLEEP_TIMER = "com.wavepocket.radio.action.SET_SLEEP_TIMER"
        const val ACTION_CANCEL_SLEEP_TIMER = "com.wavepocket.radio.action.CANCEL_SLEEP_TIMER"
        const val EXTRA_STATION_NAME = "scheduled_station_name"
        const val EXTRA_STATION_URL = "scheduled_station_url"
        const val EXTRA_SLEEP_TIMER_DEADLINE = "sleep_timer_deadline_ms"
    }
}
