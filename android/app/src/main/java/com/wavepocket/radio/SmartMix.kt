package com.wavepocket.radio

import kotlin.math.ln
import kotlin.math.sqrt

/** A track selected from positive listening evidence; score details are useful for explanation/debugging. */
data class SmartMixCandidate(val track: LocalTrack, val score: Double, val playCount: Int, val listenedMs: Long, val lastPlayedAtMs: Long)

/**
 * Builds a listening-based mix without mutating storage. Only tracks with receipt evidence are
 * eligible: an absent receipt is unknown, not a signal that an old track should be resurfaced.
 * Frequency and time spent provide affinity; recency gently favors tracks not heard very recently.
 */
fun smartMixCandidates(
    tracks: List<LocalTrack>,
    history: List<ListeningEntry>,
    nowMs: Long,
    limit: Int = 30
): List<SmartMixCandidate> {
    if (limit <= 0 || tracks.isEmpty() || history.isEmpty()) return emptyList()
    val aggregates = LinkedHashMap<String, MutableList<ListeningEntry>>()
    history.asSequence()
        .filter { !it.isStation && it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs <= nowMs }
        .forEach { entry -> aggregates.getOrPut(listeningKey(entry.title, entry.artist, false)) { mutableListOf() }.add(entry) }

    return tracks.distinctBy { it.id }.mapNotNull { track ->
        val rows = aggregates[listeningKey(track.title, track.artist, false)] ?: return@mapNotNull null
        val count = rows.size
        val listened = rows.sumOf { it.listenedMs }
        val lastPlayed = rows.maxOf { it.startedAtMs }
        // Log-scaled affinity avoids letting a single heavily replayed song dominate the mix.
        val affinity = ln(1.0 + count.toDouble()) * 2.0 + ln(1.0 + listened.toDouble() / 60_000.0)
        val ageDays = ((nowMs - lastPlayed).coerceAtLeast(0L) / 86_400_000.0)
        val recencyFactor = 0.55 + 0.45 * (1.0 - 1.0 / (1.0 + ageDays / 3.0))
        val favoriteBoost = if (track.isFavorite) 1.15 else 1.0
        SmartMixCandidate(track, affinity * recencyFactor * favoriteBoost, count, listened, lastPlayed)
    }.sortedWith(compareByDescending<SmartMixCandidate> { it.score }.thenByDescending { it.lastPlayedAtMs }.thenBy { it.track.id })
        .take(limit)
}

/** Convenience API for callers that only need tracks to pass to the playback queue. */
fun smartMixTracks(tracks: List<LocalTrack>, history: List<ListeningEntry>, nowMs: Long, limit: Int = 30): List<LocalTrack> =
    smartMixCandidates(tracks, history, nowMs, limit).map { it.track }
