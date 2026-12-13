package com.wavepocket.radio

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import kotlin.concurrent.thread

data class Station(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val permissionConfirmed: Boolean = false,
    val isFavorite: Boolean = false,
    val genre: String = "",
    val country: String = "",
    val thumbnailUri: String = ""
)

data class FtpServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 21,
    val username: String,
    val useFtps: Boolean = false,
    val filenameEncoding: String = "UTF-8"
)

data class LocalTrack(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val title: String,
    val artist: String = "알 수 없는 아티스트",
    val album: String = "",
    val sampleRateHz: Int? = null,
    val bitsPerSample: Int? = null,
    val mimeType: String? = null,
    val fileName: String = "",
    val isFavorite: Boolean = false
)

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trackIds: List<String> = emptyList()
)

data class ScheduledPlay(
    val id: String = UUID.randomUUID().toString(),
    val stationId: String,
    val stationName: String,
    val atMillis: Long,
    val fadeInSeconds: Int = 0
)

data class ScheduledRecording(
    val id: String = UUID.randomUUID().toString(),
    val recording: RecurringRecording
)

data class AppData(
    val stations: List<Station> = emptyList(),
    val ftpServers: List<FtpServer> = emptyList(),
    val tracks: List<LocalTrack> = emptyList(),
    val playlists: List<Playlist> = listOf(Playlist(name = "내 플레이리스트")),
    val schedules: List<ScheduledPlay> = emptyList(),
    val recurringRecordings: List<ScheduledRecording> = emptyList(),
    val fadeSeconds: Int = 3,
    val morningAlarms: List<MorningAlarm> = emptyList()
)

class AppStorage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("wavepocket", Context.MODE_PRIVATE)
    var recoveryWarning: String? = null
        private set

    fun load(): AppData {
        val primaryRaw = runCatching { prefs.getString("state", null) }.getOrNull()
        val backupRaw = runCatching { prefs.getString("state_backup", null) }.getOrNull()
        val resolution = resolveAppDataSnapshot(primaryRaw, backupRaw, ::decodeState)
        val editor = prefs.edit()
        var changed = false
        resolution.snapshotToRestore?.let {
            editor.putString("state", it)
            changed = true
        }
        val corruptAlreadyPreserved = runCatching { prefs.getString("state_corrupt", null) }.getOrNull()
        if (resolution.corruptSnapshotToPreserve != null && corruptAlreadyPreserved == null) {
            editor.putString("state_corrupt", resolution.corruptSnapshotToPreserve)
            changed = true
        }
        if (changed) editor.apply()
        recoveryWarning = when {
            resolution.restoredFromBackup -> "저장 데이터를 백업에서 복구했습니다."
            resolution.corruptSnapshotToPreserve != null -> "저장 데이터를 읽지 못했습니다. 손상된 원본은 보존했습니다."
            else -> null
        }
        return resolution.data
    }

    private fun decodeState(raw: String): AppData? = runCatching {
        val root = JSONObject(raw)
        require(root.optInt("schemaVersion", 0) <= 1) { "Unsupported saved-data schema" }
        val stations = root.optJSONArray("stations").asList { item ->
            Station(
                id = item.optString("id", UUID.randomUUID().toString()),
                name = item.optString("name"),
                url = item.optString("url"),
                permissionConfirmed = item.optBoolean("permissionConfirmed", false),
                isFavorite = item.optBoolean("isFavorite", false),
                genre = item.optString("genre"),
                country = item.optString("country"),
                thumbnailUri = item.optString("thumbnailUri")
            )
        }
        val ftpServers = root.optJSONArray("ftpServers").asList { item ->
            FtpServer(
                id = item.optString("id", UUID.randomUUID().toString()),
                name = item.optString("name", item.optString("host")),
                host = item.optString("host"),
                port = item.optInt("port", 21).coerceIn(1, 65535),
                username = item.optString("username", "anonymous"),
                useFtps = item.optBoolean("useFtps", false),
                filenameEncoding = item.optString("filenameEncoding", "UTF-8")
                    .takeIf { it in setOf("UTF-8", "CP949", "EUC-KR") } ?: "UTF-8"
            )
        }
        val tracks = root.optJSONArray("tracks").asList { item ->
            LocalTrack(
                id = item.optString("id", UUID.randomUUID().toString()),
                uri = item.optString("uri"),
                title = item.optString("title", "제목 없음"),
                artist = item.optString("artist", "알 수 없는 아티스트"),
                album = item.optString("album", ""),
                sampleRateHz = item.optInt("sampleRateHz", 0).takeIf { it > 0 },
                bitsPerSample = item.optInt("bitsPerSample", 0).takeIf { it in 4..32 },
                mimeType = item.optString("mimeType").takeIf(String::isNotBlank),
                fileName = item.optString("fileName"),
                isFavorite = item.optBoolean("isFavorite", false)
            )
        }
        val playlists = root.optJSONArray("playlists").asList { item ->
            Playlist(
                id = item.optString("id", UUID.randomUUID().toString()),
                name = item.optString("name", "내 플레이리스트"),
                trackIds = item.optJSONArray("trackIds").stringList()
            )
        }.ifEmpty { listOf(Playlist(name = "내 플레이리스트")) }
        val schedules = root.optJSONArray("schedules").asList { item ->
            ScheduledPlay(
                id = item.optString("id", UUID.randomUUID().toString()),
                stationId = item.optString("stationId"),
                stationName = item.optString("stationName"),
                atMillis = item.optLong("atMillis"),
                fadeInSeconds = item.optInt("fadeInSeconds", 0).coerceIn(0, 120)
            )
        }
        val recurringRecordings = root.optJSONArray("recurringRecordings").asList { item ->
            val days = item.optJSONArray("daysOfWeek").let { array ->
                buildSet { if (array != null) for (index in 0 until array.length()) add(array.optInt(index)) }
            }
            ScheduledRecording(
                id = item.optString("id", UUID.randomUUID().toString()),
                recording = RecurringRecording(
                    stationId = item.optString("stationId"), stationName = item.optString("stationName"),
                    daysOfWeek = days, startHour = item.optInt("startHour"), startMinute = item.optInt("startMinute"),
                    durationMinutes = item.optInt("durationMinutes"), stopAfterCompletion = item.optBoolean("stopAfterCompletion", false)
                )
            )
        }
        val morningAlarms = root.optJSONArray("morningAlarms").asList { item ->
            MorningAlarm(
                id = item.optString("id", UUID.randomUUID().toString()),
                atMillis = item.optLong("atMillis"),
                source = runCatching { MorningAlarmSource.valueOf(item.optString("source", "RADIO")) }.getOrDefault(MorningAlarmSource.RADIO),
                sourceId = item.optString("sourceId"), sourceName = item.optString("sourceName"),
                fadeInSeconds = item.optInt("fadeInSeconds", 30).coerceIn(0, 120),
                enabled = item.optBoolean("enabled", true)
            )
        }
        AppData(
            stations = stations,
            ftpServers = ftpServers,
            tracks = tracks,
            playlists = playlists,
            schedules = schedules,
            recurringRecordings = recurringRecordings,
            fadeSeconds = root.optInt("fadeSeconds", 3).coerceIn(0, 12),
            morningAlarms = morningAlarms
        )
    }.getOrNull()

    fun save(data: AppData) {
        synchronized(AppStorageSync.lock) {
            saveLocked(mergeCompletedRecordingTracks(data, readCompletedTracksLocked()))
            // The state is durably saved before the inbox is acknowledged. A crash before this
            // commit leaves the inbox intact; a crash after it leaves the track in state.
            prefs.edit().remove(KEY_COMPLETED_RECORDINGS).commit()
        }
    }

    /** Add a service-imported track without replacing unrelated state saved while the service ran. */
    fun addImportedTrack(track: LocalTrack): LocalTrack = synchronized(AppStorageSync.lock) {
        val current = load()
        val match = current.tracks.firstOrNull { existing ->
            existing.id == track.id || existing.uri == track.uri ||
                (track.fileName.isNotBlank() && existing.fileName == track.fileName) ||
                (existing.title == track.title && existing.artist == track.artist)
        }
        val stored = if (match == null) track else track.copy(id = match.id, isFavorite = match.isFavorite)
        val tracks = if (match == null) current.tracks + stored else current.tracks.map { existing ->
            if (existing.id == match.id) stored else existing
        }
        saveLocked(mergeCompletedRecordingTracks(current.copy(tracks = tracks), readCompletedTracksLocked()))
        check(prefs.edit().remove(KEY_COMPLETED_RECORDINGS).commit()) {
            "Could not acknowledge completed recordings"
        }
        stored
    }

    fun removeMorningAlarm(id: String) {
        synchronized(AppStorageSync.lock) {
            val latest = load()
            val remaining = latest.morningAlarms.filterNot { it.id == id }
            if (remaining != latest.morningAlarms) save(latest.copy(morningAlarms = remaining))
        }
    }

    fun disableMorningAlarms(ids: Set<String>) {
        if (ids.isEmpty()) return
        synchronized(AppStorageSync.lock) {
            val latest = load()
            val alarms = latest.morningAlarms.map { if (it.id in ids) it.copy(enabled = false) else it }
            if (alarms != latest.morningAlarms) save(latest.copy(morningAlarms = alarms))
        }
    }

    fun enqueueCompletedRecording(track: LocalTrack) {
        synchronized(AppStorageSync.lock) {
            val tracks = readCompletedTracksLocked().associateBy { it.id }.toMutableMap()
            tracks.putIfAbsent(track.id, track)
            check(prefs.edit().putString(KEY_COMPLETED_RECORDINGS, encodeCompletedTracks(tracks.values)).commit()) {
                "Could not durably queue completed recording"
            }
        }
    }

    /** Merge and acknowledge pending recordings; persist every explicit app state commit. */
    fun drainCompletedRecordings(data: AppData, persistState: Boolean = false): AppData = synchronized(AppStorageSync.lock) {
        val merged = mergeCompletedRecordingTracks(data, readCompletedTracksLocked())
        if (persistState || merged != data) saveLocked(merged)
        check(prefs.edit().remove(KEY_COMPLETED_RECORDINGS).commit()) {
            "Could not acknowledge completed recordings"
        }
        merged
    }

    private fun readCompletedTracksLocked(): List<LocalTrack> = runCatching {
        val array = JSONArray(prefs.getString(KEY_COMPLETED_RECORDINGS, "[]") ?: "[]")
        buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { item ->
                    add(LocalTrack(
                        id = item.optString("id"), uri = item.optString("uri"),
                        title = item.optString("title"), artist = item.optString("artist"),
                        album = item.optString("album"), mimeType = item.optString("mimeType").takeIf(String::isNotBlank),
                        fileName = item.optString("fileName")
                    ))
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun encodeCompletedTracks(tracks: Collection<LocalTrack>): String = JSONArray().apply {
        tracks.forEach { put(JSONObject().put("id", it.id).put("uri", it.uri).put("title", it.title)
            .put("artist", it.artist).put("album", it.album).put("mimeType", it.mimeType ?: "")
            .put("fileName", it.fileName)) }
    }.toString()

    private fun saveLocked(data: AppData) {
        val previousRaw = runCatching { prefs.getString("state", null) }.getOrNull()
        val previousIsValid = previousRaw?.let(::decodeState) != null
        val backupRaw = runCatching { prefs.getString("state_backup", null) }.getOrNull()
        val validBackup = backupRaw?.takeIf { decodeState(it) != null }
        val existingCorrupt = runCatching { prefs.getString("state_corrupt", null) }.getOrNull()
        val corruptToPreserve = previousRaw?.takeIf { !previousIsValid && existingCorrupt == null }
        val stations = JSONArray().apply {
            data.stations.forEach { station ->
                put(
                    JSONObject()
                        .put("id", station.id)
                        .put("name", station.name)
                        .put("url", station.url)
                        .put("permissionConfirmed", station.permissionConfirmed)
                        .put("isFavorite", station.isFavorite)
                        .put("genre", station.genre)
                        .put("country", station.country)
                        .put("thumbnailUri", station.thumbnailUri)
                )
            }
        }
        val ftpServers = JSONArray().apply {
            data.ftpServers.forEach { server ->
                put(
                    JSONObject()
                        .put("id", server.id)
                        .put("name", server.name)
                        .put("host", server.host)
                        .put("port", server.port)
                        .put("username", server.username)
                        .put("useFtps", server.useFtps)
                        .put("filenameEncoding", server.filenameEncoding)
                )
            }
        }
        val tracks = JSONArray().apply {
            data.tracks.forEach { track ->
                put(
                    JSONObject()
                        .put("id", track.id)
                        .put("uri", track.uri)
                            .put("title", track.title)
                            .put("artist", track.artist)
                            .put("album", track.album)
                        .apply {
                            track.sampleRateHz?.let { put("sampleRateHz", it) }
                            track.bitsPerSample?.let { put("bitsPerSample", it) }
                            track.mimeType?.takeIf(String::isNotBlank)?.let { put("mimeType", it) }
                            track.fileName.takeIf(String::isNotBlank)?.let { put("fileName", it) }
                            put("isFavorite", track.isFavorite)
                        }
                )
            }
        }
        val playlists = JSONArray().apply {
            data.playlists.forEach { playlist ->
                val ids = JSONArray().apply { playlist.trackIds.forEach { put(it) } }
                put(
                    JSONObject()
                        .put("id", playlist.id)
                        .put("name", playlist.name)
                        .put("trackIds", ids)
                )
            }
        }
        val schedules = JSONArray().apply {
            data.schedules.forEach { item ->
                put(
                    JSONObject()
                        .put("id", item.id)
                        .put("stationId", item.stationId)
                        .put("stationName", item.stationName)
                        .put("atMillis", item.atMillis)
                        .put("fadeInSeconds", item.fadeInSeconds.coerceIn(0, 120))
                )
            }
        }
        val recurringRecordings = JSONArray().apply {
            data.recurringRecordings.forEach { item ->
                put(JSONObject().put("id", item.id).put("stationId", item.recording.stationId)
                    .put("stationName", item.recording.stationName)
                    .put("daysOfWeek", JSONArray().apply { item.recording.daysOfWeek.sorted().forEach { put(it) } })
                    .put("startHour", item.recording.startHour).put("startMinute", item.recording.startMinute)
                    .put("durationMinutes", item.recording.durationMinutes)
                    .put("stopAfterCompletion", item.recording.stopAfterCompletion))
            }
        }
        val morningAlarms = JSONArray().apply {
            data.morningAlarms.forEach { alarm ->
                put(JSONObject().put("id", alarm.id).put("atMillis", alarm.atMillis)
                    .put("source", alarm.source.name).put("sourceId", alarm.sourceId)
                    .put("sourceName", alarm.sourceName).put("fadeInSeconds", alarm.fadeInSeconds.coerceIn(0, 120))
                    .put("enabled", alarm.enabled))
            }
        }
        val root = JSONObject()
            .put("schemaVersion", 1)
            .put("stations", stations)
            .put("ftpServers", ftpServers)
            .put("tracks", tracks)
            .put("playlists", playlists)
            .put("schedules", schedules)
            .put("recurringRecordings", recurringRecordings)
            .put("fadeSeconds", data.fadeSeconds)
            .put("morningAlarms", morningAlarms)
        val editor = prefs.edit()
        if (previousIsValid && previousRaw != null) {
            editor.putString("state_backup", previousRaw)
        } else {
            validBackup?.let { editor.putString("state_backup", it) }
        }
        corruptToPreserve?.let { editor.putString("state_corrupt", it) }
        check(editor.putString("state", root.toString()).commit()) { "Could not save app data" }
    }

    companion object {
        private const val KEY_COMPLETED_RECORDINGS = "completed_recordings_inbox"
    }
}

internal object AppStorageSync { val lock = Any() }

internal fun mergeCompletedRecordingTracks(data: AppData, pending: List<LocalTrack>): AppData {
    if (pending.isEmpty()) return data
    val knownUris = data.tracks.mapTo(HashSet()) { it.uri }
    val additions = pending.filter { it.uri !in knownUris }.distinctBy { it.uri }
    return if (additions.isEmpty()) data else data.copy(tracks = data.tracks + additions)
}

private inline fun <T> JSONArray?.asList(block: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            val value = optJSONObject(index) ?: continue
            runCatching { block(value) }.getOrNull()?.let(::add)
        }
    }
}

private fun JSONArray?.stringList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            optString(index).takeIf { it.isNotBlank() }?.let(::add)
        }
    }
}

object AlarmScheduler {
    fun schedule(context: Context, item: ScheduledPlay) {
        val intent = Intent(context, ScheduleReceiver::class.java).apply {
            action = "com.wavepocket.radio.SCHEDULE_${item.id}"
            putExtra("station_id", item.stationId)
            putExtra("station_name", item.stationName)
            putExtra("schedule_id", item.id)
            putExtra(ScheduledPlaybackService.EXTRA_FADE_IN_SECONDS, item.fadeInSeconds.coerceIn(0, 120))
        }
        val pending = PendingIntent.getBroadcast(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) {
            throw SecurityException("정확한 예약 알람 권한이 필요합니다.")
        }
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.atMillis, pending)
    }

    fun cancel(context: Context, item: ScheduledPlay) {
        val intent = Intent(context, ScheduleReceiver::class.java).apply {
            action = "com.wavepocket.radio.SCHEDULE_${item.id}"
        }
        val pending = PendingIntent.getBroadcast(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
    }
}

class ScheduleBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) return
        val pending = goAsync()
        thread(name = "wavepocket-schedule-restore", isDaemon = true) {
            try {
                val now = System.currentTimeMillis()
                val data = AppStorage(context).load()
                schedulesForRestoration(data.schedules, now)
                    .forEach { item -> runCatching { AlarmScheduler.schedule(context, item) } }
                val failedMorningIds = restorableMorningAlarms(data.morningAlarms, now)
                    .filter { item -> runCatching { MorningAlarmScheduler.schedule(context, item) }.isFailure }
                    .map { it.id }.toSet()
                if (failedMorningIds.isNotEmpty()) {
                    AppStorage(context).disableMorningAlarms(failedMorningIds)
                    notifyMorningAlarmFailure(context, null, "기상 알람 ${failedMorningIds.size}개의 재등록에 실패했습니다. 정확한 알람 권한을 확인하고 다시 추가하세요.")
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "예약 재생", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val stationId = intent.getStringExtra("station_id") ?: return
        val stationName = intent.getStringExtra("station_name") ?: "라디오"
        val scheduleId = intent.getStringExtra("schedule_id") ?: stationId
        val station = AppStorage(context).load().stations.firstOrNull {
            it.id == stationId && it.permissionConfirmed &&
                (it.url.startsWith("http://", true) || it.url.startsWith("https://", true))
        }
        if (station == null) {
            manager.notify(
                scheduleId.hashCode(),
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle("예약 재생을 시작하지 못했습니다")
                    .setContentText("등록된 방송국을 찾을 수 없거나 사용 허가가 확인되지 않았습니다.")
                    .setAutoCancel(true)
                    .build()
            )
            return
        }
        val playbackIntent = Intent(context, ScheduledPlaybackService::class.java).apply {
            action = ScheduledPlaybackService.ACTION_PLAY
            putExtra(ScheduledPlaybackService.EXTRA_STATION_NAME, station.name)
            putExtra(ScheduledPlaybackService.EXTRA_STATION_URL, station.url)
            putExtra(
                ScheduledPlaybackService.EXTRA_FADE_IN_SECONDS,
                intent.getIntExtra(ScheduledPlaybackService.EXTRA_FADE_IN_SECONDS, 0).coerceIn(0, 120)
            )
        }
        ContextCompat.startForegroundService(context, playbackIntent)
        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            stationId.hashCode(),
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("예약 방송을 재생합니다")
            .setContentText("${stationName} 재생을 시작했습니다. 눌러서 앱을 열 수 있습니다.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(scheduleId.hashCode(), notification)
    }

    companion object {
        private const val CHANNEL_ID = "wavepocket_schedule"
    }
}

fun nextOccurrence(hour: Int, minute: Int): Long {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
    }
    return calendar.timeInMillis
}
