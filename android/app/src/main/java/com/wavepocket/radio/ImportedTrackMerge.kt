package com.wavepocket.radio

/** Result of adding one imported track without conflating unrelated same-title files. */
internal data class ImportedTrackUpsert(
    val tracks: List<LocalTrack>,
    val storedTrack: LocalTrack
)

/** Match only by stable identity or a non-empty content URI; never by display title or filename. */
internal fun upsertImportedTrack(tracks: List<LocalTrack>, incoming: LocalTrack): ImportedTrackUpsert {
    val index = tracks.indexOfFirst { existing ->
        (incoming.id.isNotBlank() && existing.id == incoming.id) ||
            (incoming.uri.isNotBlank() && existing.uri == incoming.uri)
    }
    if (index < 0) return ImportedTrackUpsert(tracks + incoming, incoming)

    val existing = tracks[index]
    val sameUri = incoming.uri.isNotBlank() && existing.uri == incoming.uri
    val stored = incoming.copy(
        // Keep the existing ID for the same URI so playlist references remain valid.
        id = if (sameUri && existing.id.isNotBlank()) existing.id else incoming.id,
        isFavorite = existing.isFavorite
    )
    return ImportedTrackUpsert(tracks.toMutableList().also { it[index] = stored }, stored)
}
