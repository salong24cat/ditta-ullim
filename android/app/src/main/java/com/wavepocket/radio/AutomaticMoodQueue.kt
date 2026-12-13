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

/** Pure, offline queue builder. No storage, playback, or network side effects. */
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
    val recent = history.asSequence()
        .filter { !it.isStation && it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs <= nowMs && nowMs - it.startedAtMs <= RECENT_WINDOW_MS }
        .toList()
    val playsByTrackKey = recent.groupingBy { listeningKey(it.title, it.artist, false) }.eachCount()
    val lastPlayedByKey = recent.groupBy { listeningKey(it.title, it.artist, false) }
        .mapValues { (_, rows) -> rows.maxOf { it.startedAtMs } }

    return tracks.distinctBy { it.id }.map { track ->
        val matching = tagsByTrack[track.id].orEmpty()
        val matchedPreferences = preferences.filter { pref -> matching.any { tagKey(it) in pref } }
        val key = listeningKey(track.title, track.artist, false)
        val recentCount = playsByTrackKey[key] ?: 0
        val score = matchedPreferences.size * PREFERENCE_POINTS +
            matching.count { tag -> preferences.any { tagKey(tag) in it } } * MATCHED_TAG_POINTS -
            recentCount.coerceAtMost(MAX_RECENT_PLAY_PENALTY_COUNT) * RECENT_PLAY_PENALTY
        AutomaticMoodQueueItem(track, score, matching.filter { tag -> preferences.any { tagKey(tag) in it } }, recentCount, lastPlayedByKey[key])
    }.sortedWith(compareByDescending<AutomaticMoodQueueItem> { it.score }.thenBy { it.track.id }).take(limit)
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

/** The next instant where local daypart changes. Used instead of periodic polling. */
fun nextDaypartBoundaryMs(nowMs: Long): Long {
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMs }
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val nextHour = when {
        hour < 5 -> 5
        hour < 12 -> 12
        hour < 18 -> 18
        else -> 29 // tomorrow at 05:00
    }
    calendar.set(Calendar.HOUR_OF_DAY, nextHour % 24)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    if (nextHour == 29) calendar.add(Calendar.DAY_OF_YEAR, 1)
    return calendar.timeInMillis
}

/** A content signature lets callers avoid recomputing when unrelated UI state changes. */
data class AutomaticMoodQueueInputs(
    val trackIds: List<String>,
    val tagAssignments: List<Pair<String, String>>,
    val recentHistory: List<Triple<String, String, Long>>,
    val daypart: QueueDaypart
)

fun automaticMoodQueueInputs(
    tracks: List<LocalTrack>, moodTags: List<TrackMoodTag>, history: List<ListeningEntry>, nowMs: Long
): AutomaticMoodQueueInputs = AutomaticMoodQueueInputs(
    trackIds = tracks.map { it.id },
    tagAssignments = moodTags.map { it.trackId to normalizeMoodTag(it.tag) },
    recentHistory = history.filter { !it.isStation && it.listenedMs >= MIN_RECORDED_LISTENING_MS && it.startedAtMs <= nowMs && nowMs - it.startedAtMs <= RECENT_WINDOW_MS }
        .map { Triple(it.title, it.artist, it.startedAtMs) },
    daypart = daypartAt(nowMs)
)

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
