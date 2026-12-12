package com.wavepocket.radio

import java.util.Locale

/** Returns an explicit audio MIME for common music extensions, or null when it cannot be inferred. */
internal fun audioMimeTypeForFileName(fileName: String): String? =
    when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav", "wave" -> "audio/wav"
        "ogg", "oga", "opus" -> "audio/ogg"
        "aiff", "aif" -> "audio/aiff"
        "wma" -> "audio/x-ms-wma"
        else -> null
    }

/** Prefer Telegram's actual audio MIME; use the extension only when that MIME is absent or generic. */
internal fun preferredAudioMimeType(sourceMimeType: String?, fileName: String): String? =
    sourceMimeType?.trim()?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        ?: audioMimeTypeForFileName(fileName)

/**
 * Google Cast needs the codec as part of an OGG media type. `audio/ogg` alone does not tell the
 * receiver whether the stream contains Opus or Vorbis, so inspect the Ogg identification packet
 * and use the filename only as a fallback for Opus files.
 */
internal fun castAudioContentType(sourceMimeType: String?, fileName: String, prefix: ByteArray? = null): String? {
    val source = sourceMimeType?.trim()?.takeIf(String::isNotEmpty)
    val baseMimeType = source?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val hasFlacSignature = prefix?.containsBytes(FLAC_CAPTURE_PATTERN) == true
    if (baseMimeType in FLAC_MIME_TYPES || extension == "flac" || hasFlacSignature) return "audio/flac"

    val hasOggSignature = prefix?.startsWithBytes(OGG_CAPTURE_PATTERN) == true
    val isOgg = baseMimeType in OGG_MIME_TYPES || extension in OGG_EXTENSIONS || hasOggSignature

    if (!isOgg) {
        return source?.takeIf { it.startsWith("audio/", ignoreCase = true) }
            ?: audioMimeTypeForFileName(fileName)
    }

    val codec = prefix?.let(::oggCodecFromHeader)
        ?: source?.substringAfter("codecs=", "")?.trim()?.trim('"', '\'')?.takeIf(String::isNotEmpty)
        ?: if (baseMimeType == "audio/opus" || extension == "opus") "opus" else null
    return codec?.let { "audio/ogg; codecs=\"$it\"" } ?: "audio/ogg"
}

private fun oggCodecFromHeader(prefix: ByteArray): String? = when {
    prefix.containsBytes(OPUS_HEAD) -> "opus"
    prefix.containsBytes(VORBIS_IDENTIFICATION_PACKET) -> "vorbis"
    else -> null
}

private fun ByteArray.startsWithBytes(pattern: ByteArray): Boolean =
    size >= pattern.size && pattern.indices.all { this[it] == pattern[it] }

private fun ByteArray.containsBytes(pattern: ByteArray): Boolean {
    if (pattern.isEmpty() || size < pattern.size) return false
    for (start in 0..(size - pattern.size)) {
        if (pattern.indices.all { this[start + it] == pattern[it] }) return true
    }
    return false
}

private val OGG_CAPTURE_PATTERN = "OggS".toByteArray(Charsets.US_ASCII)
private val FLAC_CAPTURE_PATTERN = "fLaC".toByteArray(Charsets.US_ASCII)
private val OPUS_HEAD = "OpusHead".toByteArray(Charsets.US_ASCII)
private val VORBIS_IDENTIFICATION_PACKET = byteArrayOf(1) + "vorbis".toByteArray(Charsets.US_ASCII)
private val FLAC_MIME_TYPES = setOf("audio/flac", "audio/x-flac", "application/flac", "application/x-flac")
private val OGG_MIME_TYPES = setOf("audio/ogg", "application/ogg", "audio/opus", "audio/x-opus")
private val OGG_EXTENSIONS = setOf("ogg", "oga", "opus")
