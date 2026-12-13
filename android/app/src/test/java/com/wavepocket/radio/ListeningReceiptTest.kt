package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningReceiptTest {
    private val now = 1_767_000_000_000L

    private fun entry(title: String, artist: String, minutes: Int, offsetMinutes: Long = 0, station: Boolean = false) =
        ListeningEntry(
            title = title,
            artist = artist,
            isStation = station,
            startedAtMs = now + offsetMinutes * 60_000L,
            listenedMs = minutes * 60_000L
        )

    @Test
    fun sumsRepeatedTitlesIntoOneAggregate() {
        val aggregates = aggregateListening(
            listOf(
                entry("밤편지", "아이유", 3),
                entry("밤편지", "아이유", 4, offsetMinutes = 5),
                entry("Dynamite", "BTS", 2, offsetMinutes = 9)
            ),
            sinceMs = null,
            limit = 10
        )
        assertEquals(2, aggregates.size)
        assertEquals("밤편지", aggregates[0].title)
        assertEquals(2, aggregates[0].playCount)
        assertEquals(7 * 60_000L, aggregates[0].listenedMs)
    }

    @Test
    fun filtersByMonthAndHonoursLimit() {
        val lastMonth = entry("지난달 곡", "테스트", 30, offsetMinutes = -60L * 24L * 40L)
        val thisMonth = entry("이번 달 곡", "테스트", 5, offsetMinutes = -10)
        val aggregates = aggregateListening(listOf(lastMonth, thisMonth), monthStartMillis(now), 1)
        assertEquals(1, aggregates.size)
        assertEquals("이번 달 곡", aggregates[0].title)
    }

    @Test
    fun filtersCustomRangeWithInclusiveStartAndExclusiveEnd() {
        val before = entry("시작 전", "테스트", 1, offsetMinutes = -1)
        val atStart = entry("시작 경계", "테스트", 2)
        val atEnd = entry("종료 경계", "테스트", 3, offsetMinutes = 30)

        val filtered = listeningEntriesInRange(
            listOf(before, atStart, atEnd),
            startInclusiveMs = now,
            endExclusiveMs = now + 30 * 60_000L
        )

        assertEquals(listOf("시작 경계"), filtered.map { it.title })
    }

    @Test
    fun ignoresZeroLengthSegments() {
        val empty = ListeningEntry("무음", "테스트", false, now, 0L)
        assertTrue(aggregateListening(listOf(empty), null, 10).isEmpty())
    }

    @Test
    fun encodesAndDecodesEntriesWithTabsAndNewlines() {
        val tricky = ListeningEntry("제목\t탭\n줄", "아티스트\\역슬래시", true, now, 42_000L)
        val line = encodeListeningEntry(tricky)
        assertTrue(line.indexOf('\n') < 0)
        assertEquals(5, line.split('\t').size)
        assertEquals(tricky, decodeListeningEntry(line))
        assertNull(decodeListeningEntry("깨진 줄"))
    }

    @Test
    fun trackerFlushesOnlySegmentsLongEnough() {
        val recorded = mutableListOf<ListeningEntry>()
        var clock = 0L
        val tracker = ListeningSessionTracker(record = { recorded.add(it) }, clock = { clock }, minimumListeningMs = 5_000L)

        tracker.update("곡 A", "가수", false)
        clock = 3_000L
        tracker.update("곡 A", "가수", false)
        clock = 6_000L
        tracker.update("곡 B", "가수", false)
        assertEquals(1, recorded.size)
        assertEquals("곡 A", recorded[0].title)
        assertEquals(6_000L, recorded[0].listenedMs)

        clock = 8_000L
        tracker.update("곡 C", "가수", false)
        assertEquals(1, recorded.size)

        clock = 15_000L
        tracker.flush()
        assertEquals(2, recorded.size)
        assertEquals("곡 C", recorded[1].title)
        assertEquals(7_000L, recorded[1].listenedMs)
    }

    @Test
    fun trackerIgnoresBlankTitles() {
        val recorded = mutableListOf<ListeningEntry>()
        val tracker = ListeningSessionTracker(record = { recorded.add(it) }, clock = { 0L }, minimumListeningMs = 0L)
        tracker.update("   ", "", false)
        tracker.flush()
        assertTrue(recorded.isEmpty())
    }

    @Test
    fun receiptEntriesRemainRankedByListeningTimeForImageRendering() {
        val aggregates = listOf(
            entry("밤편지", "아이유", 7),
            entry("KBS 1FM", "", 90, station = true)
        )
        val ranked = aggregateListening(aggregates, sinceMs = null, limit = 20)
        assertEquals("KBS 1FM", ranked.first().title)
        assertEquals(90 * 60_000L, ranked.first().listenedMs)
        assertEquals("밤편지", ranked.last().title)
    }

    @Test
    fun formatsDurationsInKorean() {
        assertEquals("4초", formatListeningDuration(4_000L))
        assertEquals("3분", formatListeningDuration(3 * 60_000L))
        assertEquals("2시간 5분", formatListeningDuration(125 * 60_000L))
    }
}
