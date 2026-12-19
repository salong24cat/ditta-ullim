package com.wavepocket.radio

/**
 * Reorders one playlist only when the caller's snapshot still uniquely identifies it.
 * Null means the request cannot safely be applied.
 */
internal fun reorderPlaylistSafely(
    playlists: List<Playlist>,
    playlistId: String,
    expectedIds: List<String>,
    fromIndex: Int,
    toIndex: Int
): List<Playlist>? {
    val matches = playlists.withIndex().filter { it.value.id == playlistId }
    if (matches.size != 1) return null

    val (playlistIndex, playlist) = matches.single()
    if (playlist.trackIds != expectedIds) return null
    if (fromIndex !in playlist.trackIds.indices || toIndex !in playlist.trackIds.indices) return null
    if (fromIndex == toIndex) return null

    val reorderedIds = playlist.trackIds.toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
    return playlists.toMutableList().also {
        it[playlistIndex] = playlist.copy(trackIds = reorderedIds)
    }
}
