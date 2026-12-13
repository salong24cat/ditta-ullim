package com.wavepocket.radio

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything needed to rebuild a player item, so a failed play can be retried or re-routed. */
internal data class PlaybackRequest(
    val uri: String,
    val title: String,
    val artist: String,
    val station: Station? = null,
    val artwork: ByteArray? = null,
    val mimeType: String? = null,
    val trackId: String? = null,
    val fileName: String? = null
)

/** Returns the queue index for a requested track, falling back safely to the first item. */
internal fun playlistStartIndex(tracks: List<LocalTrack>, trackId: String?): Int =
    trackId?.let { id -> tracks.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0

/** A playback problem with a message that is safe to show to the user. */
internal class PlaybackFailure(message: String) : Exception(message)

/** Refreshes a persisted SAF read grant for a content:// audio document. */
internal fun persistReadPermission(context: Context, uri: Uri) {
    if (!uri.scheme.equals("content", true)) return
    runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

/**
 * Some stations are registered with a plain .m3u/.pls playlist address. Read the first stream
 * inside it so ExoPlayer receives a direct HTTP(S) URL. HLS (.m3u8) is left untouched.
 */
internal suspend fun resolveRadioPlaylistUrl(rawUrl: String): String {
    val type = radioPlaylistType(rawUrl) ?: return rawUrl
    return withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(rawUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", RADIO_USER_AGENT)
                val response = connection.responseCode
                if (response !in 200..299) throw PlaybackFailure("라디오 재생목록 응답 오류: HTTP $response")
                val effectivePlaylistUrl = connection.url.toString()
                connection.inputStream.bufferedReader().use { reader ->
                    val buffer = CharArray(8_192)
                    val text = StringBuilder()
                    while (text.length < MAX_RADIO_PLAYLIST_CHARS) {
                        val count = reader.read(buffer, 0, minOf(buffer.size, MAX_RADIO_PLAYLIST_CHARS - text.length))
                        if (count < 0) break
                        text.append(buffer, 0, count)
                    }
                    parseRadioPlaylistCandidate(text.toString(), effectivePlaylistUrl, type)
                        ?: throw PlaybackFailure("라디오 재생목록에서 유효한 HTTP 스트림 주소를 찾을 수 없습니다.")
                }
            } finally {
                runCatching { connection.disconnect() }
            }
        }.getOrElse { throw PlaybackFailure(it.message ?: "라디오 재생목록을 읽지 못했습니다.") }
    }
}

private const val MAX_RADIO_PLAYLIST_CHARS = 1_048_576
internal enum class RadioPlaylistType { M3U, PLS }

/** Classify valid HTTP(S) playlist URLs by path extension; query strings cannot change the type. */
internal fun radioPlaylistType(rawUrl: String): RadioPlaylistType? = runCatching {
    val uri = URI(rawUrl)
    if (!(uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) ||
        uri.host.isNullOrBlank() || uri.rawUserInfo != null || uri.port > 65_535
    ) return@runCatching null

    when (uri.rawPath.orEmpty().substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "m3u" -> RadioPlaylistType.M3U
        "pls" -> RadioPlaylistType.PLS
        else -> null // Includes HLS (.m3u8).
    }
}.getOrNull()

/** Pure, defensive resolver: playlist references may be relative, but the result must be HTTP(S). */
internal fun parseRadioPlaylistCandidate(text: String, playlistUrl: String, type: RadioPlaylistType): String? = runCatching {
    val lines = text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val entries = when (type) {
        RadioPlaylistType.M3U -> lines.filterNot { it.startsWith('#') }
        RadioPlaylistType.PLS -> {
            val fileLine = Regex("(?i)^File(\\d+)\\s*=\\s*(.*?)\\s*$")
            lines.mapNotNull { line -> fileLine.matchEntire(line)?.let { match ->
                match.groupValues[1].toIntOrNull()?.let { index -> index to match.groupValues[2] }
            } }.sortedBy { it.first }.map { it.second }
        }
    }
    val base = URI(playlistUrl)
    entries.firstNotNullOfOrNull { entry -> runCatching {
        val resolved = base.resolve(URI(entry.trim())).normalize()
        resolved.toASCIIString().takeIf {
            resolved.host != null && (resolved.scheme.equals("http", true) || resolved.scheme.equals("https", true))
        }
    }.getOrNull() }
}.getOrNull()

internal const val RADIO_USER_AGENT = "Ddittauurim/1.1 (Android)"
