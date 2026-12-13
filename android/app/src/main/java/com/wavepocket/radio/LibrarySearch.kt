package com.wavepocket.radio

import java.util.Locale
import java.net.URI

internal fun isSafeStationThumbnailReference(value: String): Boolean {
    val candidate = value.trim()
    if (candidate.isEmpty()) return true
    val parsed = runCatching { URI(candidate) }.getOrNull() ?: return false
    return parsed.scheme.equals("https", ignoreCase = true) &&
        !parsed.host.isNullOrBlank() && parsed.rawUserInfo == null
}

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


internal fun filterStations(
    stations: List<Station>, query: String = "", genre: String? = null, country: String? = null
): List<Station> {
    val searched = filterStationsForSearch(stations, query)
    return searched.filter { station ->
        (genre.isNullOrBlank() || station.genre.equals(genre, ignoreCase = true)) &&
            (country.isNullOrBlank() || station.country.equals(country, ignoreCase = true))
    }
}
