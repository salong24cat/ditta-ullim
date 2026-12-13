package com.wavepocket.radio

import android.content.Context
import java.util.Calendar
import java.util.Locale

/** One listened segment: the track or station that played and for how long. */
data class ListeningEntry(
    val title: String,
    val artist: String,
    val isStation: Boolean,
    val startedAtMs: Long,
    val listenedMs: Long
)

data class ListeningAggregate(
    val title: String,
    val artist: String,
    val isStation: Boolean,
    val playCount: Int,
    val listenedMs: Long
)

internal const val LISTENING_RECEIPT_PREFS = "listening_receipt"
private const val LISTENING_ENTRIES_KEY = "entries"
internal const val MIN_RECORDED_LISTENING_MS = 5_000L
internal const val MAX_STORED_LISTENING_ENTRIES = 3_000

internal fun listeningKey(title: String, artist: String, isStation: Boolean): String =
    (if (isStation) "station|" else "track|") + title.trim() + "|" + artist.trim()

internal fun aggregateListening(entries: List<ListeningEntry>, sinceMs: Long?, limit: Int): List<ListeningAggregate> {
    if (limit <= 0) return emptyList()
    val grouped = LinkedHashMap<String, ListeningAggregate>()
    entries.forEach { entry ->
        if (entry.listenedMs <= 0L) return@forEach
        if (sinceMs != null && entry.startedAtMs < sinceMs) return@forEach
        val key = listeningKey(entry.title, entry.artist, entry.isStation)
        val existing = grouped[key]
        grouped[key] = if (existing == null) {
            ListeningAggregate(entry.title.trim(), entry.artist.trim(), entry.isStation, 1, entry.listenedMs)
        } else {
            existing.copy(playCount = existing.playCount + 1, listenedMs = existing.listenedMs + entry.listenedMs)
        }
    }
    return grouped.values
        .sortedWith(
            compareByDescending<ListeningAggregate> { it.listenedMs }
                .thenByDescending { it.playCount }
                .thenBy { it.title }
        )
        .take(limit)
}

internal fun formatListeningDuration(milliseconds: Long): String {
    val totalMinutes = milliseconds.coerceAtLeast(0L) / 60_000L
    return when {
        totalMinutes >= 60L -> "${totalMinutes / 60L}시간 ${totalMinutes % 60L}분"
        totalMinutes > 0L -> "${totalMinutes}분"
        else -> "${milliseconds.coerceAtLeast(0L) / 1000L}초"
    }
}

internal fun monthStartMillis(nowMs: Long): Long {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = nowMs
    calendar.set(Calendar.DAY_OF_MONTH, 1)
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}

internal fun listeningEntriesInRange(
    entries: List<ListeningEntry>,
    startInclusiveMs: Long,
    endExclusiveMs: Long
): List<ListeningEntry> = entries.filter { entry ->
    entry.startedAtMs >= startInclusiveMs && entry.startedAtMs < endExclusiveMs
}

internal fun encodeListeningEntry(entry: ListeningEntry): String = listOf(
    escapeListeningField(entry.title),
    escapeListeningField(entry.artist),
    if (entry.isStation) "1" else "0",
    entry.startedAtMs.toString(),
    entry.listenedMs.toString()
).joinToString("\t")

internal fun decodeListeningEntry(line: String): ListeningEntry? {
    if (line.isBlank()) return null
    val parts = line.split('\t')
    if (parts.size < 5) return null
    val startedAt = parts[3].trim().toLongOrNull() ?: return null
    val listened = parts[4].trim().toLongOrNull() ?: return null
    return ListeningEntry(
        title = unescapeListeningField(parts[0]),
        artist = unescapeListeningField(parts[1]),
        isStation = parts[2].trim() == "1",
        startedAtMs = startedAt,
        listenedMs = listened
    )
}

private fun escapeListeningField(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\t", "\\t")
    .replace("\n", "\\n")
    .replace("\r", "\\r")

private fun unescapeListeningField(value: String): String {
    val builder = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val character = value[index]
        if (character == '\\' && index + 1 < value.length) {
            when (value[index + 1]) {
                't' -> builder.append('\t')
                'n' -> builder.append('\n')
                'r' -> builder.append('\r')
                '\\' -> builder.append('\\')
                else -> builder.append(value[index + 1])
            }
            index += 2
        } else {
            builder.append(character)
            index += 1
        }
    }
    return builder.toString()
}

/** Keeps the play log in SharedPreferences; the log never leaves the device unless shared. */
class ListeningReceiptStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(LISTENING_RECEIPT_PREFS, Context.MODE_PRIVATE)
    private val lock = Any()
    private var generation = 0L

    fun generationToken(): Long = synchronized(lock) { generation }

    fun entries(): List<ListeningEntry> = synchronized(lock) { readEntriesLocked() }

    private fun readEntriesLocked(): List<ListeningEntry> {
        val raw = runCatching { prefs.getString(LISTENING_ENTRIES_KEY, null) }.getOrNull()
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split('\n').mapNotNull(::decodeListeningEntry)
    }

    fun record(entry: ListeningEntry, expectedGeneration: Long? = null) {
        if (entry.listenedMs < MIN_RECORDED_LISTENING_MS) return
        synchronized(lock) {
            if (expectedGeneration != null && expectedGeneration != generation) return
            val updated = (readEntriesLocked() + entry).takeLast(MAX_STORED_LISTENING_ENTRIES)
            runCatching {
                prefs.edit().putString(LISTENING_ENTRIES_KEY, updated.joinToString("\n", transform = ::encodeListeningEntry)).apply()
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            generation += 1
            runCatching { prefs.edit().remove(LISTENING_ENTRIES_KEY).apply() }
        }
    }
}

/**
 * Turns the "what is playing right now" signal into recorded segments. Repeats of the same
 * title keep accumulating; a pause or a new title closes the segment.
 */
class ListeningSessionTracker(
    private val record: (ListeningEntry) -> Unit,
    private val clock: () -> Long,
    private val minimumListeningMs: Long = MIN_RECORDED_LISTENING_MS
) {
    private var pending: ListeningEntry? = null
    private var pendingKey: String? = null
    private var segmentStartMs: Long = 0L

    fun update(title: String, artist: String, isStation: Boolean) {
        val cleanTitle = title.trim()
        val key = if (cleanTitle.isEmpty()) "" else listeningKey(cleanTitle, artist, isStation)
        if (key == pendingKey) return
        flush()
        if (key.isEmpty()) return
        pendingKey = key
        segmentStartMs = clock()
        pending = ListeningEntry(cleanTitle, artist.trim(), isStation, segmentStartMs, 0L)
    }

    fun flush() {
        val entry = pending
        val startedAt = segmentStartMs
        pending = null
        pendingKey = null
        if (entry == null) return
        val elapsed = (clock() - startedAt).coerceAtLeast(0L)
        if (elapsed >= minimumListeningMs) record(entry.copy(listenedMs = elapsed))
    }
}

/** "2026년 12월" style label for the receipt header. */
internal fun listeningMonthLabel(nowMs: Long): String {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = nowMs
    return String.format(Locale.KOREA, "%d년 %d월", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1)
}
