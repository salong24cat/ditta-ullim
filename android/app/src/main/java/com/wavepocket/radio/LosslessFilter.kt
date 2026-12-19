package com.wavepocket.radio

/**
 * Identifies candidates from filename or MIME metadata, without probing the codec.
 * Containers such as WAV may hold compressed audio; missing or unrecognized metadata is excluded.
 */
internal fun isKnownLosslessTrack(track: LocalTrack): Boolean {
    val mimeFamilies = mapOf(
        "audio/flac" to "flac", "audio/x-flac" to "flac",
        "audio/wav" to "wav", "audio/x-wav" to "wav", "audio/wave" to "wav", "audio/vnd.wave" to "wav",
        "audio/aiff" to "aiff", "audio/x-aiff" to "aiff",
        "audio/alac" to "alac",
        "audio/ape" to "ape", "audio/x-ape" to "ape",
        "audio/wavpack" to "wavpack", "audio/x-wavpack" to "wavpack"
    )
    val extensionFamilies = mapOf(
        "flac" to "flac", "wav" to "wav", "wave" to "wav", "aif" to "aiff", "aiff" to "aiff",
        "alac" to "alac", "ape" to "ape", "wv" to "wavpack", "tta" to "tta"
    )
    val clearlyLossyExtensions = setOf("mp3", "aac", "mp2", "ac3", "eac3", "opus")
    val clearlyLossyMimeTypes = setOf("audio/mpeg", "audio/mp3", "audio/aac", "audio/x-aac", "audio/ac3", "audio/eac3", "audio/opus")
    val mime = track.mimeType?.substringBefore(';')?.trim()?.lowercase()
    val candidateNames = listOf(track.fileName, track.uri)
    val extensions = candidateNames.mapNotNull { value ->
        val path = value.substringBefore('?').substringBefore('#').trimEnd('/')
        val extension = path.substringAfterLast('/', path).substringAfterLast(':', path).substringAfterLast('.', "")
        extension.lowercase().takeIf(String::isNotBlank)
    }
    val extensionFamiliesFound = extensions.mapNotNull(extensionFamilies::get).toSet()
    val mimeFamily = mimeFamilies[mime]

    if (mime in clearlyLossyMimeTypes || extensions.any { it in clearlyLossyExtensions }) return false
    if (extensionFamiliesFound.size > 1) return false
    val extensionFamily = extensionFamiliesFound.singleOrNull()
    if (extensionFamily != null && mimeFamily != null && extensionFamily != mimeFamily) return false
    return extensionFamily != null || mimeFamily != null
}

internal fun filterLosslessTracks(tracks: List<LocalTrack>): List<LocalTrack> =
    tracks.filter(::isKnownLosslessTrack)
