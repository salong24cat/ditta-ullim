package com.wavepocket.radio

import java.util.Calendar
import java.util.Locale

/** Local-time period used to choose a transparent mood-tag preference. */
enum class QueueDaypart { MORNING, AFTERNOON, NIGHT }

/** One ranked local track plus the arithmetic behind its ranking. */
data class AutomaticMoodQueueItem(
    val track: LocalTrack,
    val score: Int,
    val matchedTags: List<String>,
    val recentPlayCount: Int,
    val lastPlayedAtMs: Long?
)

/**
 * Pure, offline queue builder. The caller supplies locally available tracks and persisted mood tags
 * (e.g. TrackMoodTagStore.all()) and listening receipt history (e.g. ListeningReceiptStore.entries()).
 * Nothing is read from or written to storage, no network/API is used, and stations are never output.
 *
 * Scoring: each matching daypart tag earns +10 (at most once per preference), each distinct matching
 * tag earns +2, and each qualifying play in the last 24 hours costs 6 points (capped at -18).
 * Tracks with no matching daypart tag remain eligible at score 0, so an untagged library still works.
 * Recent play count considers valid, non-station entries >=5 seconds old no more than 24 hours ago.
 * Equal scores use track.id ascending for reproducibility. Duplicate track IDs are collapsed.
 *
 * Host example: val items = automaticMoodQueue(appTracks, moodTagStore.all(), receiptStore.entries(), nowMs)
 * then call the existing queue/player callback with items.map { it.track }.
 */
fun automaticMoodQueue(
    tracks: List<LocalTrack>,
    moodTags: List<TrackMoodTag>,
    history: List<ListeningEntry>,
    nowMs: Long,
    limit: Int = 30,
    daypart: QueueDaypart = daypartAt(nowMs)
): List<AutomaticMoodQueueItem> {
    if (limit <= 0 || tracks.isEmpty()) return emptyList()
    val preferences = DAYPART_TAGS.getValue(daypart)
    val tagsByTrack = moodTags.asSequence()
        .filter { it.trackId.isNotBlank() && normalizeMoodTag(it.tag).isNotBlank() }
        .groupBy { it.trackId }
        .mapValues { (_, rows) -> rows.map { normalizeMoodTag(it.tag) }.distinctBy(::tagKey) }
    val playsByTrackKey = history.asSequence()
        .filter { !it.isStation && it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs <= nowMs && nowMs - it.startedAtMs <= RECENT_WINDOW_MS }
        .groupingBy { listeningKey(it.title, it.artist, false) }
        .eachCount()
    val lastPlayedByKey = history.asSequence()
        .filter { !it.isStation && it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs <= nowMs && nowMs - it.startedAtMs <= RECENT_WINDOW_MS }
        .groupBy { listeningKey(it.title, it.artist, false) }
        .mapValues { (_, rows) -> rows.maxOf { it.startedAtMs } }

    return tracks.distinctBy { it.id }.map { track ->
        val matching = tagsByTrack[track.id].orEmpty()
        val matchedPreferences = preferences.filter { pref -> matching.any { tagKey(it) in pref } }
        val recentCount = playsByTrackKey[listeningKey(track.title, track.artist, false)] ?: 0
        val score = matchedPreferences.size * PREFERENCE_POINTS +
            matching.count { tag -> preferences.any { tagKey(tag) in it } } * MATCHED_TAG_POINTS -
            recentCount.coerceAtMost(MAX_RECENT_PLAY_PENALTY_COUNT) * RECENT_PLAY_PENALTY
        AutomaticMoodQueueItem(
            track = track,
            score = score,
            matchedTags = matching.filter { tag -> preferences.any { tagKey(tag) in it } },
            recentPlayCount = recentCount,
            lastPlayedAtMs = lastPlayedByKey[listeningKey(track.title, track.artist, false)]
        )
    }.sortedWith(compareByDescending<AutomaticMoodQueueItem> { it.score }.thenBy { it.track.id })
        .take(limit)
}

/** Local timezone is obtained from Calendar; callers can pass daypart directly for deterministic tests. */
fun daypartAt(nowMs: Long): QueueDaypart {
    val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> QueueDaypart.MORNING
        in 12..17 -> QueueDaypart.AFTERNOON
        else -> QueueDaypart.NIGHT
    }
}

private fun tagKey(tag: String): String = normalizeMoodTag(tag).lowercase(Locale.ROOT)

private const val PREFERENCE_POINTS = 10
private const val MATCHED_TAG_POINTS = 2
private const val RECENT_PLAY_PENALTY = 6
private const val MAX_RECENT_PLAY_PENALTY_COUNT = 3
private const val RECENT_WINDOW_MS = 24L * 60L * 60L * 1000L

private val DAYPART_TAGS: Map<QueueDaypart, List<Set<String>>> = mapOf(
    QueueDaypart.MORNING to listOf(setOf("morning", "아침", "상쾌", "기상", "uplifting"), setOf("focus", "집중", "차분", "calm")),
    QueueDaypart.AFTERNOON to listOf(setOf("afternoon", "오후", "활기", "upbeat", "energy"), setOf("focus", "집중", "work", "업무")),
    QueueDaypart.NIGHT to listOf(setOf("night", "밤", "야간", "수면", "sleep"), setOf("calm", "차분", "relax", "휴식", "ambient"))
)
