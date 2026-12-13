package com.wavepocket.radio

import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Best-effort iTunes lookup. Only title and artist are sent; candidates must match both exactly. */
internal object OnlineArtworkMatcher {
    private const val MAX_IMAGE_BYTES = 2_000_000
    private const val CONNECT_TIMEOUT_MS = 3_500
    private const val READ_TIMEOUT_MS = 4_500

    fun find(title: String, artist: String): ByteArray? {
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        if (title.isBlank() || artist.isBlank() || artist.equals("알 수 없는 아티스트", true)) return null
        val query = listOf(title.trim(), artist.trim()).joinToString(" ")
        val endpoint = "https://itunes.apple.com/search?term=${encode(query)}&entity=song&limit=8"
        return runCatching {
            val json = request(endpoint, "application/json") ?: return null
            val results = JSONObject(json.toString(Charsets.UTF_8)).optJSONArray("results") ?: return null
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                if (!matches(title, artist, item.optString("trackName"), item.optString("artistName"))) continue
                val artwork = item.optString("artworkUrl100").takeIf { it.startsWith("https://", true) } ?: continue
                val image = request(artwork.replace("100x100", "600x600"), "image/*") ?: continue
                if (image.isNotEmpty() && image.size <= MAX_IMAGE_BYTES) return image
            }
            null
        }.getOrNull()
    }

    internal fun matches(expectedTitle: String, expectedArtist: String, candidateTitle: String, candidateArtist: String): Boolean =
        normalize(expectedTitle).isNotBlank() && normalize(expectedArtist).isNotBlank() &&
            normalize(expectedTitle) == normalize(candidateTitle) && normalize(expectedArtist) == normalize(candidateArtist)

    private fun normalize(value: String): String = value.trim().lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ").replace(Regex("[’‘]"), "'")

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun request(url: String, accept: String): ByteArray? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("User-Agent", "DittaUllim/1.2 (Android music player)")
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (out.size() + count > MAX_IMAGE_BYTES) return null
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }
}
