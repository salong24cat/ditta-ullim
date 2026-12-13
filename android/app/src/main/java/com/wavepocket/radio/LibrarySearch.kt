package com.wavepocket.radio

import java.util.Locale

internal fun filterTracksForSearch(tracks: List<LocalTrack>, query: String): List<LocalTrack> {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isBlank()) return tracks
    return tracks.filter { track ->
        val uriName = track.uri.substringAfterLast('/').substringAfterLast(':')
        listOf(track.title, track.artist, track.album, track.fileName, uriName)
            .any { it.lowercase(Locale.ROOT).contains(needle) }
    }
}

internal fun filterStationsForSearch(stations: List<Station>, query: String): List<Station> {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isBlank()) return stations
    return stations.filter { it.name.lowercase(Locale.ROOT).contains(needle) }
}

internal fun toggleTrackFavorite(tracks: List<LocalTrack>, trackId: String): List<LocalTrack> =
    tracks.map { track -> if (track.id == trackId) track.copy(isFavorite = !track.isFavorite) else track }
