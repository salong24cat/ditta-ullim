package com.wavepocket.radio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.cast.CastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class ScheduledPlaybackService : MediaSessionService() {
    private var castPlayer: CastPlayer? = null
    private var localPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null

    private val audioManager: AudioManager by lazy {
        getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    /**
     * The phone's speaker, a Bluetooth speaker, a USB DAC or wired headphones were plugged in or
     * removed. Android moves the output itself, but ExoPlayer can stay stuck on the previous route
     * (silent speaker) or keep a volume left behind by an interrupted fade, so both are re-asserted.
     */
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = onOutputRouteChanged()

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = onOutputRouteChanged()
    }

    override fun onCreate() {
        super.onCreate()
        val initialVolume = normalizedPlaybackVolume(
            runCatching {
                getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE)
                    .getFloat(PLAYBACK_VOLUME_KEY, DEFAULT_PLAYBACK_VOLUME)
            }.getOrNull()
        )
        // Radio streams often redirect http -> https; ExoPlayer refuses cross-protocol redirects by default.
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent(RADIO_USER_AGENT)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(DefaultDataSource.Factory(this, httpDataSourceFactory))
        val player = ExoPlayer.Builder(this)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                volume = initialVolume
                setAudioAttributes(playbackAudioAttributes(), true)
            }
        localPlayer = player
        castPlayer = CastPlayer.Builder(this)
            .setLocalPlayer(player)
            .build()
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachEqualizer(audioSessionId)
            }

            // The session id is often only final once the first audio track exists; retry here.
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) attachEqualizer(player.audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) attachEqualizer(player.audioSessionId)
            }
        })
        // Some devices create the audio session late (or recreate it after a route change), so keep
        // asking for a while while the equalizer is switched on.
        serviceScope.launch {
            while (isActive) {
                delay(1_500)
                if (AudioEqualizerManager.needsAttach) attachEqualizer(localPlayer?.audioSessionId ?: 0)
            }
        }
        runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, null) }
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

    private fun playbackAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

    private fun attachEqualizer(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        runCatching { AudioEqualizerManager.attach(this, audioSessionId) }
    }

    private fun onOutputRouteChanged() {
        val player = localPlayer ?: return
        runCatching { player.setAudioAttributes(playbackAudioAttributes(), true) }
        val preferred = normalizedPlaybackVolume(
            runCatching {
                getSharedPreferences(PLAYBACK_VOLUME_PREFS, MODE_PRIVATE)
                    .getFloat(PLAYBACK_VOLUME_KEY, DEFAULT_PLAYBACK_VOLUME)
            }.getOrNull()
        )
        val current = runCatching { player.volume }.getOrDefault(1f)
        if (current <= 0.02f && preferred > 0.02f) {
            runCatching { player.volume = preferred }
        }
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            runCatching { player.play() }
        }
        attachEqualizer(runCatching { player.audioSessionId }.getOrDefault(0))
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
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        serviceScope.cancel()
        AudioEqualizerManager.detach()
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        castPlayer = null
        localPlayer = null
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
