package com.wavepocket.radio

import android.app.PendingIntent
import android.content.Intent
import android.content.Context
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
import androidx.media3.session.SessionError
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

internal fun scheduledAlarmFadeVolume(step: Int, totalSteps: Int): Float =
    if (totalSteps <= 0) 1f else (step.toFloat() / totalSteps).coerceIn(0f, 1f)

internal fun notifyMorningAlarmFailure(context: Context, alarmId: String?, message: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(android.app.NotificationChannel("morning_alarm", "아침 알람", android.app.NotificationManager.IMPORTANCE_HIGH))
    }
    val launch = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pending = PendingIntent.getActivity(context, alarmId?.hashCode() ?: 33033, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = androidx.core.app.NotificationCompat.Builder(context, "morning_alarm")
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle("아침 알람 재생 실패")
        .setContentText(message)
        .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(message))
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build()
    manager.notify(alarmId?.hashCode() ?: 33033, notification)
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class ScheduledPlaybackService : MediaLibraryService() {
    private var castPlayer: CastPlayer? = null
    private var localPlayer: ExoPlayer? = null
    private var mediaSession: MediaLibrarySession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null
    private var scheduledFadeJob: Job? = null
    private var reconnectJob: Job? = null
    private var stableJob: Job? = null
    private var pendingMorningAlarmId: String? = null
    private var activeMorningAlarmId: String? = null
    private var morningAlarmMediaIds: Set<String> = emptySet()
    private var morningStartupJob: Job? = null
    private var reconnectAttempts = 0
    private var crossfadeController: LocalCrossfadeController? = null
    private var crossfadeSeconds = 0
    private var statePreferenceListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var audioRouteChangeMonitor: AudioRouteChangeMonitor? = null
    private val audioRoutePlaybackPolicy = AudioRoutePlaybackPolicy()
    private var applyingAudioRoutePause = false

    override fun onCreate() {
        super.onCreate()
        // Radio streams often redirect http -> https; ExoPlayer refuses cross-protocol redirects by default.
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent(RADIO_USER_AGENT)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(SmbRoutingDataSourceFactory(DefaultDataSource.Factory(this, httpDataSourceFactory), SmbCredentialStore(this)))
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
        this.localPlayer = localPlayer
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
                if (pendingMorningAlarmId == null && mediaItem?.mediaId?.let { it in morningAlarmMediaIds } != true) {
                    activeMorningAlarmId = null
                    morningAlarmMediaIds = emptySet()
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) reconnectJob?.cancel()
                if (playWhenReady) audioRoutePlaybackPolicy.markPlaybackStarted()
                else if (!applyingAudioRoutePause) audioRoutePlaybackPolicy.markManualPause()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    pendingMorningAlarmId?.let { id ->
                        if (castPlayer?.currentMediaItem?.mediaId?.let { it in morningAlarmMediaIds } == true) {
                            AppStorage(this@ScheduledPlaybackService).removeMorningAlarm(id)
                            pendingMorningAlarmId = null
                            morningStartupJob?.cancel()
                            morningStartupJob = null
                        }
                    }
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
                val mediaId = castPlayer?.currentMediaItem?.mediaId
                val alarmId = activeMorningAlarmId
                if (alarmId != null && mediaId?.let { it in morningAlarmMediaIds } == true) {
                    pendingMorningAlarmId = null
                    activeMorningAlarmId = null
                    morningAlarmMediaIds = emptySet()
                    morningStartupJob?.cancel()
                    morningStartupJob = null
                    notifyMorningAlarmFailure(this@ScheduledPlaybackService, alarmId, "기상 알람을 재생하지 못했습니다. 네트워크와 파일 접근 권한을 확인하세요.")
                    AppStorage(this@ScheduledPlaybackService).removeMorningAlarm(alarmId)
                }
                val player = castPlayer ?: return
                val currentMediaId = player.currentMediaItem?.mediaId ?: return
                if (!currentMediaId.startsWith("station:") && !currentMediaId.startsWith(STATION_PREFIX)) return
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
                    if (player.currentMediaItem?.mediaId == currentMediaId && player.playWhenReady) {
                        player.prepare()
                        player.play()
                    }
                }
            }
        })
        val statePrefs = getSharedPreferences("wavepocket", MODE_PRIVATE)
        crossfadeSeconds = AppStorage(this).load().fadeSeconds.coerceIn(0, 12)
        statePreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "state") crossfadeSeconds = AppStorage(this).load().fadeSeconds.coerceIn(0, 12)
        }.also(statePrefs::registerOnSharedPreferenceChangeListener)
        crossfadeController = LocalCrossfadeController(
            scope = serviceScope,
            mainPlayer = { castPlayer },
            createShadowPlayer = {
                ExoPlayer.Builder(this, renderers)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .build().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false
                        )
                    }
            },
            configuredSeconds = { crossfadeSeconds },
            localRoute = { castPlayer?.isCastSessionAvailable == false },
            conflictingFadeActive = { scheduledFadeJob?.isActive == true },
            // The app controls Android's system music volume; player gain normally stays at 1.
            baseVolume = { 1f }
        ).also { it.start() }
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
                else LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED, params)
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
                    return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED, params))
                }
                if (page < 0 || pageSize <= 0) {
                    return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params))
                }
                val data = AppStorage(this@ScheduledPlaybackService).load()
                val all = when {
                    parentId == ROOT_ID -> listOf(folder(MUSIC_ID, "내 음악"), folder(RADIO_ID, "라디오"))
                    parentId == MUSIC_ID || LibraryBrowseTree.isNodeId(parentId) -> LibraryBrowseTree.children(
                        data.tracks, parentId, MUSIC_ID, TRACK_PREFIX
                    ).mapNotNull { node ->
                        if (node.isFolder) folder(node.id, node.title)
                        else data.tracks.firstOrNull { TRACK_PREFIX + it.id == node.id }
                            ?.takeIf { isTrackUriAvailable(it.uri) }
                            ?.let { playable(node.id, it.uri, it.title, it.artist, it.album) }
                    }
                    parentId == RADIO_ID -> data.stations.filter(::isPermittedStation).map { station ->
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
                    return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
                }
                val item = browserItem(mediaId)
                return Futures.immediateFuture(
                    if (item == null) LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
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
                    val resolvedBrowserItem = browserItem(requested.mediaId)
                    when {
                        resolvedBrowserItem?.mediaMetadata?.isBrowsable == true -> null
                        resolvedBrowserItem != null -> resolvedBrowserItem
                        requested.mediaId.startsWith(TRACK_PREFIX) || requested.mediaId.startsWith(STATION_PREFIX) ||
                            LibraryBrowseTree.isNodeId(requested.mediaId) -> null
                        else -> requested
                    }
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
        audioRouteChangeMonitor = AudioRouteChangeMonitor(this) { command ->
            val player = castPlayer ?: return@AudioRouteChangeMonitor
            // A route change must not control an active Cast session.
            if (player.isCastSessionAvailable) return@AudioRouteChangeMonitor
            when (command) {
                AudioRouteChangeReceiver.COMMAND_PAUSE -> {
                    if (player.playWhenReady && player.mediaItemCount > 0) {
                        audioRoutePlaybackPolicy.markPausedByRoute()
                        applyingAudioRoutePause = true
                        try { player.pause() } finally { applyingAudioRoutePause = false }
                    }
                }
                AudioRouteChangeReceiver.COMMAND_PLAY -> {
                    if (audioRoutePlaybackPolicy.shouldResumeOnConnect(player.mediaItemCount > 0, false)) player.play()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    private fun browserItem(mediaId: String): MediaItem? {
        val data = AppStorage(this).load()
        return when {
            mediaId.startsWith(TRACK_PREFIX) -> data.tracks.firstOrNull { it.id == mediaId.removePrefix(TRACK_PREFIX) }
                ?.takeIf { isTrackUriAvailable(it.uri) }
                ?.let { playable(mediaId, it.uri, it.title, it.artist, it.album) }
            mediaId.startsWith(STATION_PREFIX) -> data.stations.firstOrNull { it.id == mediaId.removePrefix(STATION_PREFIX) }
                ?.takeIf(::isPermittedStation)
                ?.let { playable(mediaId, it.url, it.name, "라디오") }
            mediaId == ROOT_ID -> folder(ROOT_ID, "디따울림")
            mediaId == MUSIC_ID -> folder(MUSIC_ID, "내 음악")
            mediaId == RADIO_ID -> folder(RADIO_ID, "라디오")
            LibraryBrowseTree.isNodeId(mediaId) -> LibraryBrowseTree.nodeTitle(data.tracks, mediaId)?.let { folder(mediaId, it) }
            else -> null
        }
    }

    private fun isTrackUriAvailable(rawUri: String): Boolean {
        if (rawUri.isBlank()) return false
        val uri = android.net.Uri.parse(rawUri)
        return when (uri.scheme?.lowercase()) {
            "file" -> runCatching { java.io.File(uri.path.orEmpty()).isFile && java.io.File(uri.path.orEmpty()).canRead() }.getOrDefault(false)
            "content" -> runCatching { contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)
            "http", "https", "smb" -> true
            else -> false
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
        if (intent?.action == MorningAlarmReceiver.ACTION_PLAY_MORNING_ALARM) {
            val alarmId = intent.getStringExtra(MorningAlarmScheduler.EXTRA_ALARM_ID)
            val data = AppStorage(this).load()
            val alarm = data.morningAlarms.firstOrNull { it.id == alarmId && it.enabled }
            val source = alarm?.source
            val sourceId = alarm?.sourceId
            val fade = alarm?.fadeInSeconds?.coerceIn(0, 120) ?: 0
            val items: List<MediaItem> = when (source) {
                MorningAlarmSource.RADIO -> data.stations.firstOrNull { it.id == sourceId && it.permissionConfirmed && (it.url.startsWith("http://", true) || it.url.startsWith("https://", true)) }?.let { listOf(MediaItem.Builder().setMediaId("station:${it.id}").setUri(it.url).setMediaMetadata(MediaMetadata.Builder().setTitle(it.name).setArtist("아침 알람").build()).build()) } ?: emptyList()
                MorningAlarmSource.PLAYLIST -> (data.playlists.firstOrNull { it.id == sourceId }?.trackIds ?: emptyList()).mapNotNull { id -> data.tracks.firstOrNull { it.id == id && it.uri.isNotBlank() }?.let { track ->
                    val scheme = android.net.Uri.parse(track.uri).scheme?.lowercase()
                    val allowed = if (castPlayer?.isCastSessionAvailable == true) setOf("http", "https") else setOf("content", "file", "http", "https", "smb")
                    if (scheme !in allowed) null else MediaItem.Builder().setMediaId(track.id).setUri(track.uri)
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build()).build()
                } }
                null -> emptyList()
            }
            val output = localPlayer
            if (items.isEmpty() || output == null) {
                notifyMorningAlarmFailure(this, alarmId, "선택한 방송이나 플레이리스트를 현재 출력에서 재생할 수 없습니다. 네트워크·파일 접근 권한과 Cast의 HTTP(S) 지원을 확인하세요.")
                if (alarmId != null) AppStorage(this).removeMorningAlarm(alarmId)
                if (castPlayer?.isPlaying != true) stopSelfResult(startId)
            } else {
                scheduledFadeJob?.cancel()
                crossfadeController?.cancel()
                val previousVolume = output.volume
                runCatching {
                val localFade = fade > 0 && castPlayer?.isCastSessionAvailable == false
                output.volume = if (localFade) 0f else previousVolume
                pendingMorningAlarmId = alarmId
                activeMorningAlarmId = alarmId
                morningAlarmMediaIds = items.map { it.mediaId }.toSet()
                morningStartupJob?.cancel()
                morningStartupJob = serviceScope.launch {
                    delay(60_000L)
                    if (pendingMorningAlarmId == alarmId && alarmId != null) {
                        pendingMorningAlarmId = null
                        activeMorningAlarmId = null
                        morningAlarmMediaIds = emptySet()
                        notifyMorningAlarmFailure(this@ScheduledPlaybackService, alarmId, "기상 알람 재생 준비가 60초 안에 끝나지 않았습니다. 네트워크와 파일 접근 권한을 확인하세요.")
                        AppStorage(this@ScheduledPlaybackService).removeMorningAlarm(alarmId)
                    }
                }
                (castPlayer ?: error("재생 서비스를 사용할 수 없습니다.")).apply { setMediaItems(items); prepare(); play() }
                if (localFade) scheduledFadeJob = serviceScope.launch {
                    try {
                        val deadline = android.os.SystemClock.elapsedRealtime() + 60_000L
                        while (output.playWhenReady && output.playbackState == Player.STATE_BUFFERING &&
                            castPlayer?.isCastSessionAvailable == false && android.os.SystemClock.elapsedRealtime() < deadline) delay(100L)
                        if (!output.playWhenReady || output.playbackState != Player.STATE_READY || castPlayer?.isCastSessionAvailable != false) return@launch
                        val steps = (fade * 10).coerceAtLeast(1)
                        var step = 0
                        while (step < steps) {
                            if (!output.playWhenReady || output.playbackState == Player.STATE_IDLE || output.playbackState == Player.STATE_ENDED || castPlayer?.isCastSessionAvailable != false) return@launch
                            if (output.playbackState == Player.STATE_READY) {
                                step++
                                output.volume = previousVolume * scheduledAlarmFadeVolume(step, steps)
                            }
                            delay(100L)
                        }
                    } finally {
                        output.volume = previousVolume
                    }
                }
                }.onFailure { failure ->
                    pendingMorningAlarmId = null
                    activeMorningAlarmId = null
                    morningAlarmMediaIds = emptySet()
                    morningStartupJob?.cancel()
                    output.volume = previousVolume
                    notifyMorningAlarmFailure(this, alarmId, failure.localizedMessage ?: "재생 서비스를 시작하지 못했습니다. 네트워크와 파일 접근 권한을 확인하세요.")
                    if (alarmId != null) AppStorage(this).removeMorningAlarm(alarmId)
                    if (castPlayer?.isPlaying != true) stopSelfResult(startId)
                }
            }
        }
        if (intent?.action == ACTION_PLAY) {
            pendingMorningAlarmId = null
            activeMorningAlarmId = null
            morningAlarmMediaIds = emptySet()
            morningStartupJob?.cancel()
            morningStartupJob = null
            val stationName = intent.getStringExtra(EXTRA_STATION_NAME) ?: "예약 방송"
            val stationUrl = intent.getStringExtra(EXTRA_STATION_URL)
            val fadeInSeconds = intent.getIntExtra(EXTRA_FADE_IN_SECONDS, 0).coerceIn(0, 120)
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
                val localOutput = localPlayer
                val fadeLocally = fadeInSeconds > 0 && castPlayer?.isCastSessionAvailable == false && localOutput != null
                scheduledFadeJob?.cancel()
                localOutput?.volume = if (fadeLocally) 0f else 1f
                runCatching {
                    castPlayer?.apply {
                        setMediaItem(item)
                        prepare()
                        play()
                    }
                    if (fadeLocally) {
                        scheduledFadeJob = serviceScope.launch {
                            val deadline = System.currentTimeMillis() + 60_000L
                            while (localOutput.currentMediaItem?.mediaId == item.mediaId &&
                                localOutput.playbackState != Player.STATE_READY &&
                                localOutput.playbackState != Player.STATE_IDLE &&
                                localOutput.playbackState != Player.STATE_ENDED &&
                                System.currentTimeMillis() < deadline
                            ) {
                                if (!localOutput.playWhenReady) {
                                    localOutput.volume = 1f
                                    return@launch
                                }
                                delay(100L)
                            }
                            if (localOutput.currentMediaItem?.mediaId != item.mediaId || castPlayer?.isCastSessionAvailable == true) {
                                localOutput.volume = 1f
                                return@launch
                            }
                            if (localOutput.playbackState != Player.STATE_READY) {
                                localOutput.volume = 1f
                                return@launch
                            }
                            val steps = 32
                            val stepDelayMs = (fadeInSeconds * 1_000L / steps).coerceAtLeast(1L)
                            var step = 1
                            while (step <= steps) {
                                if (localOutput.currentMediaItem?.mediaId != item.mediaId || castPlayer?.isCastSessionAvailable == true) {
                                    localOutput.volume = 1f
                                    return@launch
                                }
                                if (!localOutput.playWhenReady || localOutput.playbackState == Player.STATE_IDLE ||
                                    localOutput.playbackState == Player.STATE_ENDED
                                ) {
                                    localOutput.volume = 1f
                                    return@launch
                                }
                                if (localOutput.playbackState == Player.STATE_READY) {
                                    localOutput.volume = scheduledAlarmFadeVolume(step, steps)
                                    step++
                                }
                                delay(stepDelayMs)
                            }
                        }
                    }
                }.onFailure { localOutput?.volume = 1f }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        audioRouteChangeMonitor?.close()
        audioRouteChangeMonitor = null
        crossfadeController?.release()
        crossfadeController = null
        statePreferenceListener?.let { getSharedPreferences("wavepocket", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(it) }
        statePreferenceListener = null
        sleepTimerJob?.cancel()
        scheduledFadeJob?.cancel()
        reconnectJob?.cancel()
        stableJob?.cancel()
        morningStartupJob?.cancel()
        serviceScope.cancel()
        AudioEqualizerManager.detach()
        AudioEnhancementManager.detach()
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
        const val EXTRA_FADE_IN_SECONDS = "scheduled_fade_in_seconds"
        const val EXTRA_SLEEP_TIMER_DEADLINE = "sleep_timer_deadline_ms"
    }
}
