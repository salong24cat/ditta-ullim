package com.wavepocket.radio

import java.util.Locale
import java.net.URI

private const val HANGUL_INITIALS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"

private fun initialOf(char: Char): Char? = when (char) {
    in '\uAC00'..'\uD7A3' -> HANGUL_INITIALS[(char.code - 0xAC00) / 588]
    in '\u1100'..'\u1112' -> HANGUL_INITIALS[char.code - 0x1100]
    in HANGUL_INITIALS -> char
    else -> null
}

/** Only a query made entirely of leading consonants opts into initial search. */
private fun initialSearchQuery(query: String): String? {
    val compact = query.filterNot(Char::isWhitespace)
    if (compact.isEmpty()) return null
    val result = StringBuilder(compact.length)
    for (char in compact) {
        // Complete syllables must keep their existing ordinary substring semantics.
        if (char in '\uAC00'..'\uD7A3') return null
        result.append(initialOf(char) ?: return null)
    }
    return result.toString()
}

private fun matchesSearch(value: String, needle: String, initials: String?): Boolean {
    val lower = value.lowercase(Locale.ROOT)
    if (lower.contains(needle)) return true
    if (initials == null) return false
    val searchable = buildString(lower.length) {
        for (char in lower) {
            if (!char.isWhitespace()) append(initialOf(char) ?: char)
        }
    }
    return searchable.contains(initials)
}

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
    val initials = initialSearchQuery(needle)
    return tracks.filter { track ->
        val uriName = track.uri.substringAfterLast('/').substringAfterLast(':')
        listOf(track.title, track.artist, track.album, track.fileName, uriName)
            .any { matchesSearch(it, needle, initials) }
    }
}

internal fun filterStationsForSearch(stations: List<Station>, query: String): List<Station> {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isBlank()) return stations
    val initials = initialSearchQuery(needle)
    return stations.filter { matchesSearch(it.name, needle, initials) }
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
