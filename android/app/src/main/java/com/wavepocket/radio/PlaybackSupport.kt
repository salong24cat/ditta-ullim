package com.wavepocket.radio

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.HttpURLConnection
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
    val lower = rawUrl.lowercase(Locale.ROOT)
    if (!lower.endsWith(".m3u") && !lower.endsWith(".pls")) return rawUrl
    return withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(rawUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", RADIO_USER_AGENT)
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                val candidate = text.lineSequence()
                    .map { it.trim() }
                    .firstNotNullOfOrNull { line ->
                        when {
                            line.startsWith("http://", true) || line.startsWith("https://", true) -> line
                            line.startsWith("File", true) && line.contains('=') ->
                                line.substringAfter('=').trim().takeIf { it.startsWith("http", true) }
                            else -> null
                        }
                    }
                candidate ?: rawUrl
            } finally {
                runCatching { connection.disconnect() }
            }
        }.getOrDefault(rawUrl)
    }
}

internal const val RADIO_USER_AGENT = "Ddittauurim/1.1 (Android)"
