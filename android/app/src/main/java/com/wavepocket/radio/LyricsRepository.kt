package com.wavepocket.radio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class LyricsResult(
    val plainLyrics: String,
    val syncedLyrics: String? = null,
    val source: String = "LRCLIB"
)

internal data class SyncedLyricLine(val timeMs: Long, val text: String)

private val lrcTimestampPattern = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{2,3}))?]")

internal fun parseSyncedLyrics(raw: String?): List<SyncedLyricLine> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence().flatMap { line ->
        val timestamps = lrcTimestampPattern.findAll(line).toList()
        if (timestamps.isEmpty()) return@flatMap emptySequence()
        val text = line.substring(timestamps.last().range.last + 1).trim()
        timestamps.mapNotNull { match ->
            val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fractionText = match.groupValues[3]
            val fractionMs = when (fractionText.length) {
                2 -> fractionText.toLongOrNull()?.times(10L) ?: 0L
                3 -> fractionText.toLongOrNull() ?: 0L
                else -> 0L
            }
            SyncedLyricLine((minutes * 60L + seconds) * 1_000L + fractionMs, text)
        }.asSequence()
    }.sortedBy { it.timeMs }.toList()
}

internal fun activeLyricLineIndex(lines: List<SyncedLyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    return lines.indexOfLast { it.timeMs <= positionMs }
}

/** Fetches lyrics only when requested and stores the result on-device by title/artist/album. */
internal class LyricsRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("lyrics_cache", Context.MODE_PRIVATE)

    suspend fun find(title: String, artist: String, album: String, durationMs: Long): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val key = cacheKey(title, artist, album)
        readCache(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val exactParams = linkedMapOf("artist_name" to artist, "track_name" to title)
                .apply {
                    album.takeIf(String::isNotBlank)?.let { put("album_name", it) }
                    (durationMs / 1_000L).takeIf { it > 0L }?.let { put("duration", it.toString()) }
                }
            val exact = request("https://lrclib.net/api/get?${encodeQuery(exactParams)}")
            val result = exact ?: requestSearch(title, artist)
            result?.let { saveCache(key, it) }
            result
        }
    }

    private fun requestSearch(title: String, artist: String): LyricsResult? {
        val response = requestRaw("https://lrclib.net/api/search?${encodeQuery(linkedMapOf("track_name" to title, "artist_name" to artist))}")
            ?: return null
        val list = runCatching { JSONArray(response) }.getOrNull() ?: return null
        for (index in 0 until list.length()) {
            val item = list.optJSONObject(index) ?: continue
            parseResult(item)?.let { return it }
        }
        return null
    }

    private fun request(url: String): LyricsResult? = requestRaw(url)
        ?.let { body -> runCatching { parseResult(JSONObject(body)) }.getOrNull() }

    private fun requestRaw(url: String): String? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "DittaUllim/1.1 Android music player")
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun parseResult(item: JSONObject): LyricsResult? {
        val plain = item.optString("plainLyrics").takeIf(String::isNotBlank)
        val synced = item.optString("syncedLyrics").takeIf(String::isNotBlank)
        val fallback = synced?.let { raw -> parseSyncedLyrics(raw).joinToString("\n") { it.text } }
        val text = plain ?: fallback ?: return null
        return LyricsResult(text, synced)
    }

    private fun readCache(key: String): LyricsResult? = runCatching {
        val raw = preferences.getString(key, null) ?: return null
        val json = JSONObject(raw)
        LyricsResult(
            plainLyrics = json.optString("plain"),
            syncedLyrics = json.optString("synced").takeIf(String::isNotBlank),
            source = json.optString("source", "LRCLIB")
        ).takeIf { it.plainLyrics.isNotBlank() }
    }.getOrNull()

    private fun saveCache(key: String, result: LyricsResult) {
        runCatching {
            preferences.edit().putString(
                key,
                JSONObject()
                    .put("plain", result.plainLyrics)
                    .put("synced", result.syncedLyrics.orEmpty())
                    .put("source", result.source)
                    .toString()
            ).apply()
        }
    }

    private fun cacheKey(title: String, artist: String, album: String): String {
        val normalized = listOf(title, artist, album).joinToString("\u0000") { it.trim().lowercase(Locale.ROOT) }
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return "lyrics_${digest.joinToString("") { "%02x".format(it) }}"
    }

    private fun encodeQuery(values: Map<String, String>): String = values.entries.joinToString("&") { (key, value) ->
        "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
    }
}
