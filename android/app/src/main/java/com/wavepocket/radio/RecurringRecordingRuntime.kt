package com.wavepocket.radio

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.TimeZone

object RecurringRecordingAlarm {
    private const val ACTION = "com.wavepocket.radio.action.RECURRING_RECORD"

    fun schedule(context: Context, schedule: ScheduledRecording) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            throw SecurityException("정확한 예약 알람 권한이 필요합니다.")
        }
        val pending = requireNotNull(pendingIntent(context, schedule))
        val at = schedule.recording.nextOccurrence(System.currentTimeMillis(), TimeZone.getDefault())
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    fun cancel(context: Context, schedule: ScheduledRecording) {
        val pending = pendingIntent(context, schedule, PendingIntent.FLAG_NO_CREATE) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
    }

    private fun pendingIntent(context: Context, schedule: ScheduledRecording, extraFlags: Int = 0): PendingIntent? {
        val intent = Intent(context, RecurringRecordingReceiver::class.java).apply {
            action = "$ACTION.${schedule.id}"
            putExtra("recurring_id", schedule.id)
        }
        return PendingIntent.getBroadcast(context, schedule.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE or extraFlags)
    }
}

class RecurringRecordingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("recurring_id") ?: return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                val storage = AppStorage(app)
                val data = storage.load()
                val item = data.recurringRecordings.firstOrNull { it.id == id } ?: return@Thread
                val station = data.stations.firstOrNull { it.id == item.recording.stationId && it.permissionConfirmed &&
                    (it.url.startsWith("http://", true) || it.url.startsWith("https://", true)) }
                if (station == null) {
                    RecurringRecordingService.report(app, id, "등록 방송국이 없거나 사용 허가 확인이 해제되어 녹음하지 않았습니다.")
                } else {
                    runCatching {
                        ContextCompat.startForegroundService(app, Intent(app, RecurringRecordingService::class.java).apply {
                            action = RecurringRecordingService.ACTION_START
                            putExtra(RecurringRecordingService.EXTRA_ID, id)
                            putExtra(RecurringRecordingService.EXTRA_URL, station.url)
                            putExtra(RecurringRecordingService.EXTRA_STATION, station.name)
                            putExtra(RecurringRecordingService.EXTRA_DURATION, item.recording.durationMinutes)
                            putExtra(RecurringRecordingService.EXTRA_STOP_AFTER, item.recording.stopAfterCompletion)
                        })
                    }.onFailure { RecurringRecordingService.report(app, id, it.localizedMessage ?: "예약 녹음을 시작하지 못했습니다.") }
                }
                runCatching { RecurringRecordingAlarm.schedule(app, item) }
                    .onFailure { RecurringRecordingService.report(app, id, "다음 예약을 설정하지 못했습니다. 알람 권한을 확인하세요.") }
            } finally { pending.finish() }
        }.apply { name = "wavepocket-recurring-alarm" }.start()
    }
}

class RecurringRecordingBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) return
        val pending = goAsync()
        Thread {
            try {
                AppStorage(context).load().recurringRecordings.forEach { item ->
                    runCatching { RecurringRecordingAlarm.schedule(context, item) }
                }
            } finally { pending.finish() }
        }.start()
    }
}

class RecurringRecordingService : android.app.Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: StreamRecorder? = null
    private var currentId: String? = null
    private var recordingWakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) { stopSelf(startId); return START_NOT_STICKY }
        val id = intent.getStringExtra(EXTRA_ID) ?: run { stopSelf(startId); return START_NOT_STICKY }
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val station = intent.getStringExtra(EXTRA_STATION) ?: "라디오"
        val duration = intent.getIntExtra(EXTRA_DURATION, 0)
        val stopAfter = intent.getBooleanExtra(EXTRA_STOP_AFTER, false)
        if (url.isBlank() || duration !in RecurringRecording.MIN_DURATION_MINUTES..RecurringRecording.MAX_DURATION_MINUTES) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (recorder != null) {
            report(this, id, "다른 예약 녹음이 진행 중이어서 이번 녹음을 시작하지 못했습니다.")
            return START_NOT_STICKY
        }
        currentId = id
        val power = getSystemService(POWER_SERVICE) as PowerManager
        recordingWakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wavepocket:scheduled-recording").also {
            it.acquire(duration * 60_000L + WAKE_LOCK_GRACE_MS)
        }
        createChannel()
        startForeground(NOTIFICATION_ID, notification("$station 예약 녹음 준비 중"))
        val active = StreamRecorder(this)
        recorder = active
        active.start(url, onStarted = { file ->
            showNotification("$station 녹음 중 · ${duration}분")
        }, onError = { error ->
            report(this, id, error)
            releaseRecordingWakeLock()
            stopSelf()
        }, onFinished = { file ->
            if (file != null) runCatching { addRecordingToLibrary(this, file, station) }
                .onFailure { report(this, id, "녹음 파일은 생성됐지만 라이브러리 등록이 실패했습니다.") }
            if (stopAfter) {
                runCatching {
                    startService(Intent(this, ScheduledPlaybackService::class.java)
                        .setAction(ScheduledPlaybackService.ACTION_SLEEP_AFTER_RECORDING))
                }.onFailure { report(this, id, "녹음은 끝났지만 재생을 자동으로 멈추지 못했습니다.") }
            }
            if (file == null) report(this, id, "예약 녹음 결과가 비어 있습니다.")
            releaseRecordingWakeLock()
            stopSelf()
        })
        scope.launch {
            delay(duration * 60_000L)
            if (currentId == id) active.stop()
        }
        return START_NOT_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(CHANNEL, "예약 녹음", NotificationManager.IMPORTANCE_LOW))
    }
    private fun notification(text: String) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("디따울림 예약 녹음")
        .setContentText(text).setOngoing(true).build()
    private fun showNotification(text: String) {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification(text))
    }
    private fun releaseRecordingWakeLock() {
        recordingWakeLock?.let { lock -> if (lock.isHeld) lock.release() }
        recordingWakeLock = null
    }
    override fun onDestroy() {
        recorder?.stop()
        releaseRecordingWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.wavepocket.radio.action.START_RECURRING_RECORDING"
        const val EXTRA_ID = "rec_id"
        const val EXTRA_URL = "rec_url"
        const val EXTRA_STATION = "rec_station"
        const val EXTRA_DURATION = "rec_duration"
        const val EXTRA_STOP_AFTER = "rec_stop_after"
        const val ACTION_RECORDING_REGISTERED = "com.wavepocket.radio.action.RECORDING_REGISTERED"
        private const val CHANNEL = "recurring_recording"
        private const val NOTIFICATION_ID = 5821
        private const val WAKE_LOCK_GRACE_MS = 60_000L

        fun report(context: Context, id: String, message: String) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "예약 녹음", NotificationManager.IMPORTANCE_DEFAULT))
            manager.notify(id.hashCode(), NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("예약 녹음 오류")
                .setContentText(message.take(220)).setAutoCancel(true).build())
        }

        private fun addRecordingToLibrary(context: Context, file: File, station: String) {
            val uri = android.net.Uri.fromFile(file).toString()
            AppStorage(context).enqueueCompletedRecording(LocalTrack(
                uri = uri, title = file.nameWithoutExtension, artist = station,
                mimeType = recordingFileMime(file.name), fileName = file.name))
            context.sendBroadcast(Intent(ACTION_RECORDING_REGISTERED).setPackage(context.packageName))
        }
    }
}
