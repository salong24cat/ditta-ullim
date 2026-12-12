package com.wavepocket.radio

import java.util.Locale

/** Plain-text playlist representation; intentionally excludes local and remote source URIs. */
internal fun buildPlaylistShareText(playlistName: String, tracks: List<LocalTrack>): String = buildString {
    appendLine(playlistName.trim().ifBlank { "내 플레이리스트" })
    appendLine("${tracks.size}곡 · 디따울림")
    tracks.forEachIndexed { index, track ->
        appendLine()
        append("${index + 1}. ${track.title.trim().ifBlank { "제목 없음" }}")
        val metadata = buildList {
            track.artist.trim().takeIf { it.isNotBlank() && it != "알 수 없는 아티스트" }?.let(::add)
            track.album.trim().takeIf(String::isNotBlank)?.let(::add)
            audioFormatLabel(track.mimeType)?.let(::add)
            track.sampleRateHz?.takeIf { it > 0 }?.let { hz ->
                val rate = if (hz % 1000 == 0) {
                    (hz / 1000).toString()
                } else {
                    String.format(Locale.ROOT, "%.1f", hz / 1000.0)
                }
                add("$rate kHz")
            }
            track.bitsPerSample?.takeIf { it in 4..32 }?.let { add("$it-bit") }
        }
        if (metadata.isNotEmpty()) {
            appendLine()
            append("   ${metadata.joinToString(" · ")}")
        }
    }
}.trim()

private fun audioFormatLabel(mimeType: String?): String? = when (mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)) {
    "audio/flac", "audio/x-flac" -> "FLAC"
    "audio/mpeg", "audio/mp3" -> "MP3"
    "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
    "audio/aac", "audio/x-aac" -> "AAC"
    "audio/ogg", "application/ogg" -> "OGG"
    "audio/opus" -> "OPUS"
    "audio/alac" -> "ALAC"
    else -> null
}
