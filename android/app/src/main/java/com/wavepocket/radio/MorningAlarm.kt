package com.wavepocket.radio

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import android.os.Build
import java.util.Calendar
import java.util.UUID

/** One-shot wake alarm. Playlist references resolve against persisted AppData when it fires. */
data class MorningAlarm(
    val id: String = UUID.randomUUID().toString(),
    val atMillis: Long,
    val source: MorningAlarmSource,
    val sourceId: String,
    val sourceName: String,
    val fadeInSeconds: Int = 30,
    val enabled: Boolean = true
)

enum class MorningAlarmSource { RADIO, PLAYLIST }

internal fun validMorningAlarm(alarm: MorningAlarm, nowMillis: Long): Boolean =
    alarm.id.isNotBlank() && alarm.atMillis > nowMillis && alarm.sourceId.isNotBlank() &&
        alarm.sourceName.isNotBlank() && alarm.fadeInSeconds in 0..120

internal fun restorableMorningAlarms(alarms: List<MorningAlarm>, nowMillis: Long): List<MorningAlarm> =
    alarms.filter { it.enabled && validMorningAlarm(it, nowMillis) }

/** Keep durable grants when users pick local files; never assume a SAF URI remains accessible. */
internal fun takeMorningAlarmUriPermission(context: Context, uri: Uri, flags: Int): Boolean = runCatching {
    context.contentResolver.takePersistableUriPermission(
        uri,
        flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    )
    true
}.getOrDefault(false)

object MorningAlarmScheduler {
    fun schedule(context: Context, alarm: MorningAlarm) {
        require(alarm.enabled && alarm.atMillis > System.currentTimeMillis()) { "알람 시각이 지났거나 비활성화되었습니다." }
        val intent = Intent(context, MorningAlarmReceiver::class.java).apply {
            action = "com.wavepocket.radio.MORNING_ALARM_${alarm.id}"
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        val pending = PendingIntent.getBroadcast(context, alarm.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            throw SecurityException("정확한 예약 알람 권한이 필요합니다.")
        }
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.atMillis, pending)
    }

    fun cancel(context: Context, alarm: MorningAlarm) {
        val intent = Intent(context, MorningAlarmReceiver::class.java).apply {
            action = "com.wavepocket.radio.MORNING_ALARM_${alarm.id}"
        }
        val pending = PendingIntent.getBroadcast(context, alarm.id.hashCode(), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
    }

    const val EXTRA_ALARM_ID = "morning_alarm_id"
}

/** Contract boundary for the playback-service integration; receiver re-resolves current persisted state. */
class MorningAlarmReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(MorningAlarmScheduler.EXTRA_ALARM_ID)
        if (id.isNullOrBlank()) {
            notifyMorningAlarmFailure(context, null, "기상 알람 예약 정보를 찾을 수 없습니다. 앱에서 다시 예약해 주세요.")
            return
        }
        val data = AppStorage(context).load()
        val alarm = data.morningAlarms.firstOrNull { it.id == id && it.enabled }
        if (alarm == null) {
            notifyMorningAlarmFailure(context, id, "기상 알람 예약 정보가 만료되었거나 삭제되었습니다.")
            return
        }
        val valid = when (alarm.source) {
            MorningAlarmSource.RADIO -> data.stations.any { it.id == alarm.sourceId && it.permissionConfirmed && (it.url.startsWith("http://", true) || it.url.startsWith("https://", true)) }
            MorningAlarmSource.PLAYLIST -> data.playlists.any { list -> list.id == alarm.sourceId && list.trackIds.any { id -> data.tracks.any { it.id == id && it.uri.isNotBlank() } } }
        }
        if (!valid) {
            notifyMorningAlarmFailure(context, id, "방송 허가를 확인하거나 비어 있지 않은 재생목록을 선택하세요.")
            AppStorage(context).removeMorningAlarm(id)
            return
        }
        // Explicit service contract is intentionally exposed for the scheduled-playback integration.
        runCatching { ContextCompat.startForegroundService(context, Intent(context, ScheduledPlaybackService::class.java).apply {
            action = ACTION_PLAY_MORNING_ALARM
            putExtra(MorningAlarmScheduler.EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_SOURCE, alarm.source.name)
            putExtra(EXTRA_SOURCE_ID, alarm.sourceId)
            putExtra(EXTRA_FADE_SECONDS, alarm.fadeInSeconds)
        }) }.onFailure {
            notifyMorningAlarmFailure(context, id, "기상 알람 재생 서비스를 시작하지 못했습니다. 앱의 알람 권한을 확인하세요.")
            AppStorage(context).removeMorningAlarm(id)
        }
    }

    companion object {
        const val ACTION_PLAY_MORNING_ALARM = "com.wavepocket.radio.action.PLAY_MORNING_ALARM"
        const val EXTRA_SOURCE = "morning_alarm_source"
        const val EXTRA_SOURCE_ID = "morning_alarm_source_id"
        const val EXTRA_FADE_SECONDS = "morning_alarm_fade_seconds"
    }
}

internal fun nextMorningAlarmOccurrence(hour: Int, minute: Int, nowMillis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= nowMillis) add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
