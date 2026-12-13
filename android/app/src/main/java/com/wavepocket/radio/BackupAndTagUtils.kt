package com.wavepocket.radio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

internal const val SETTINGS_BACKUP_PREFS = "settings_backup"
internal const val REPAIR_KOREAN_TAGS_KEY = "repair_korean_tags"
internal const val BACKUP_SCHEMA_VERSION = 2
internal const val BACKUP_APP_MARKER = "ditta-ullim"

private val UTF_8: Charset = Charsets.UTF_8
private val LATIN_1: Charset = Charsets.ISO_8859_1
private val WINDOWS_1252: Charset = runCatching { Charset.forName("windows-1252") }.getOrElse { LATIN_1 }
private val CP949: Charset = runCatching { Charset.forName("x-windows-949") }.getOrElse { Charset.forName("EUC-KR") }
private val EUC_KR: Charset = runCatching { Charset.forName("EUC-KR") }.getOrElse { CP949 }

/**
 * Repairs the two classic Korean mojibake shapes found in old tags:
 * CP949 bytes read as Latin-1 ("ÇÑ±Û") and UTF-8 bytes read as a Windows code page ("í•œê¸€").
 * A candidate only replaces the original when it scores better as Korean text, so valid tags
 * in any language pass through untouched.
 */
internal fun repairBrokenKoreanTag(text: String?): String? {
    if (text == null) return null
    if (text.isBlank()) return text
    val candidates = LinkedHashSet<String>()

    encodeStrict(text, LATIN_1)?.let { bytes ->
        decodeStrict(bytes, CP949)?.let(candidates::add)
        decodeStrict(bytes, EUC_KR)?.let(candidates::add)
    }
    if (WINDOWS_1252 != LATIN_1) {
        encodeStrict(text, WINDOWS_1252)?.let { bytes ->
            decodeStrict(bytes, UTF_8)?.let(candidates::add)
        }
    }
    encodeStrict(text, CP949)?.let { bytes ->
        decodeStrict(bytes, UTF_8)?.let(candidates::add)
    }

    val originalScore = koreanTextScore(text)
    return candidates
        .asSequence()
        .filter { it.isNotBlank() && it != text }
        .map { it to koreanTextScore(it) }
        .filter { it.second > originalScore }
        .maxByOrNull { it.second }
        ?.first
        ?: text
}

/** Rough "is this readable Korean?" score used to pick between repair candidates. */
internal fun koreanTextScore(text: String): Int {
    var score = 0
    for (character in text) {
        score += when {
            character in '\uAC00'..'\uD7A3' -> 4
            character in '\u3131'..'\u318F' -> 2
            character.isLetterOrDigit() -> 1
            character == ' ' -> 1
            character in "-_.()[]'&,+!?·:/" -> 1
            character == '\uFFFD' -> -3
            character.code in 0x80..0xFF -> -2
            else -> 0
        }
    }
    return score
}

internal fun looksLikeBrokenKorean(text: String?): Boolean {
    if (text.isNullOrBlank()) return false
    return repairBrokenKoreanTag(text) != text
}

internal fun repairTrackTags(track: LocalTrack, enabled: Boolean): LocalTrack {
    if (!enabled) return track
    val title = repairBrokenKoreanTag(track.title) ?: track.title
    val artist = repairBrokenKoreanTag(track.artist) ?: track.artist
    val album = repairBrokenKoreanTag(track.album) ?: track.album
    return if (title == track.title && artist == track.artist && album == track.album) {
        track
    } else {
        track.copy(title = title, artist = artist, album = album)
    }
}

private fun encodeStrict(text: String, charset: Charset): ByteArray? = runCatching {
    val encoder = charset.newEncoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    val buffer: ByteBuffer = encoder.encode(CharBuffer.wrap(text))
    ByteArray(buffer.remaining()).also { buffer.get(it) }
}.getOrNull()

private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = runCatching {
    val decoder = charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    decoder.decode(ByteBuffer.wrap(bytes)).toString()
}.getOrNull()

data class EqualizerBackup(
    val enabled: Boolean,
    val preset: EqualizerPreset,
    val gains: List<Float>
)

data class AppBackup(
    val data: AppData,
    val equalizer: EqualizerBackup?,
    val settings: Map<String, String>,
    val exportedAtMs: Long
)

internal fun buildBackupJson(backup: AppBackup): String {
    val stations = JSONArray()
    backup.data.stations.forEach { station ->
        stations.put(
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
    val ftpServers = JSONArray()
    backup.data.ftpServers.forEach { server ->
        ftpServers.put(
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
    val tracks = JSONArray()
    backup.data.tracks.forEach { track ->
        val item = JSONObject()
            .put("id", track.id)
            .put("uri", track.uri)
            .put("title", track.title)
            .put("artist", track.artist)
            .put("album", track.album)
            .put("isFavorite", track.isFavorite)
        track.sampleRateHz?.let { item.put("sampleRateHz", it) }
        track.bitsPerSample?.let { item.put("bitsPerSample", it) }
        track.mimeType?.takeIf(String::isNotBlank)?.let { item.put("mimeType", it) }
        track.fileName.takeIf(String::isNotBlank)?.let { item.put("fileName", it) }
        tracks.put(item)
    }
    val playlists = JSONArray()
    backup.data.playlists.forEach { playlist ->
        val ids = JSONArray()
        playlist.trackIds.forEach { ids.put(it) }
        playlists.put(
            JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("trackIds", ids)
        )
    }
    val schedules = JSONArray()
    backup.data.schedules.forEach { schedule ->
        schedules.put(
            JSONObject()
                .put("id", schedule.id)
                .put("stationId", schedule.stationId)
                .put("stationName", schedule.stationName)
                .put("atMillis", schedule.atMillis)
                .put("fadeInSeconds", schedule.fadeInSeconds.coerceIn(0, 120))
        )
    }
    val morningAlarms = JSONArray().apply { backup.data.morningAlarms.forEach { a -> put(JSONObject().put("id", a.id).put("atMillis", a.atMillis).put("source", a.source.name).put("sourceId", a.sourceId).put("sourceName", a.sourceName).put("fadeInSeconds", a.fadeInSeconds).put("enabled", a.enabled)) } }
    val data = JSONObject()
        .put("morningAlarms", morningAlarms)
        .put("stations", stations)
        .put("ftpServers", ftpServers)
        .put("tracks", tracks)
        .put("playlists", playlists)
        .put("schedules", schedules)
        .put("fadeSeconds", backup.data.fadeSeconds)

    val root = JSONObject()
        .put("schemaVersion", BACKUP_SCHEMA_VERSION)
        .put("app", BACKUP_APP_MARKER)
        .put("exportedAt", backup.exportedAtMs)
        .put("data", data)

    backup.equalizer?.let { equalizer ->
        val gains = JSONArray()
        equalizer.gains.forEach { gains.put(it.toDouble()) }
        root.put(
            "equalizer",
            JSONObject()
                .put("enabled", equalizer.enabled)
                .put("preset", equalizer.preset.name)
                .put("gains", gains)
        )
    }

    val settings = JSONObject()
    backup.settings.forEach { (key, value) -> settings.put(key, value) }
    root.put("settings", settings)

    // FTP passwords are kept in the Android Keystore and are never written to a backup.
    return root.toString(2)
}

internal fun parseBackupJson(text: String): AppBackup? {
    val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
    if (root.optString("app") != BACKUP_APP_MARKER) return null
    val data = root.optJSONObject("data") ?: return null

    val stations = data.optJSONArray("stations").objectList { item ->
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
    val ftpServers = data.optJSONArray("ftpServers").objectList { item ->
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
    val tracks = data.optJSONArray("tracks").objectList { item ->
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
    val playlists = data.optJSONArray("playlists").objectList { item ->
        Playlist(
            id = item.optString("id", UUID.randomUUID().toString()),
            name = item.optString("name", "내 플레이리스트"),
            trackIds = item.optJSONArray("trackIds").stringList()
        )
    }.ifEmpty { listOf(Playlist(name = "내 플레이리스트")) }
    val schedules = data.optJSONArray("schedules").objectList { item ->
        ScheduledPlay(
            id = item.optString("id", UUID.randomUUID().toString()),
            stationId = item.optString("stationId"),
            stationName = item.optString("stationName"),
            atMillis = item.optLong("atMillis"),
            fadeInSeconds = item.optInt("fadeInSeconds", 0).coerceIn(0, 120)
        )
    }

    val morningAlarms = data.optJSONArray("morningAlarms").objectList { item -> MorningAlarm(id=item.optString("id", UUID.randomUUID().toString()), atMillis=item.optLong("atMillis"), source=runCatching { MorningAlarmSource.valueOf(item.optString("source", "RADIO")) }.getOrDefault(MorningAlarmSource.RADIO), sourceId=item.optString("sourceId"), sourceName=item.optString("sourceName"), fadeInSeconds=item.optInt("fadeInSeconds", 30).coerceIn(0,120), enabled=item.optBoolean("enabled", true)) }
    val equalizerObject = root.optJSONObject("equalizer")
    val equalizer = equalizerObject?.let { item ->
        EqualizerBackup(
            enabled = item.optBoolean("enabled", false),
            preset = runCatching {
                EqualizerPreset.valueOf(item.optString("preset", EqualizerPreset.FLAT.name))
            }.getOrDefault(EqualizerPreset.FLAT),
            gains = normalizeEqualizerGains(item.optJSONArray("gains").floatList())
        )
    }

    val settings = LinkedHashMap<String, String>()
    root.optJSONObject("settings")?.let { obj ->
        obj.keys().forEach { key -> settings[key] = obj.optString(key, "") }
    }

    return AppBackup(
        data = AppData(
            stations = stations,
            ftpServers = ftpServers,
            tracks = tracks,
            playlists = playlists,
            schedules = schedules,
            morningAlarms = morningAlarms,
            fadeSeconds = data.optInt("fadeSeconds", 3).coerceIn(0, 12)
        ),
        equalizer = equalizer,
        settings = settings,
        exportedAtMs = root.optLong("exportedAt", 0L)
    )
}

internal fun backupFileName(exportedAtMs: Long): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(exportedAtMs))
    return "ditta-ullim-backup-$stamp.json"
}

internal fun koreanTagRepairEnabled(context: Context): Boolean {
    val prefs = runCatching {
        context.applicationContext.getSharedPreferences(SETTINGS_BACKUP_PREFS, Context.MODE_PRIVATE)
    }.getOrNull() ?: return true
    return runCatching { prefs.getBoolean(REPAIR_KOREAN_TAGS_KEY, true) }.getOrDefault(true)
}

internal fun setKoreanTagRepairEnabled(context: Context, enabled: Boolean) {
    val prefs = runCatching {
        context.applicationContext.getSharedPreferences(SETTINGS_BACKUP_PREFS, Context.MODE_PRIVATE)
    }.getOrNull() ?: return
    runCatching { prefs.edit().putBoolean(REPAIR_KOREAN_TAGS_KEY, enabled).apply() }
}

private inline fun <T> JSONArray?.objectList(block: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val result = ArrayList<T>()
    for (index in 0 until length()) {
        val item = optJSONObject(index) ?: continue
        runCatching { block(item) }.getOrNull()?.let(result::add)
    }
    return result
}

private fun JSONArray?.stringList(): List<String> {
    if (this == null) return emptyList()
    val result = ArrayList<String>()
    for (index in 0 until length()) {
        optString(index).takeIf { it.isNotBlank() }?.let(result::add)
    }
    return result
}

private fun JSONArray?.floatList(): List<Float> {
    if (this == null) return emptyList()
    val result = ArrayList<Float>()
    for (index in 0 until length()) {
        val value = optDouble(index, Double.NaN)
        if (value.isFinite()) result.add(value.toFloat())
    }
    return result
}
