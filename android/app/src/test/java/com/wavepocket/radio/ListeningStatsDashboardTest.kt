package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ListeningStatsDashboardTest {
    private fun local(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long = Calendar.getInstance().apply {
        clear(); set(year, month - 1, day, hour, minute)
    }.timeInMillis

    @Test
    fun usesLocalDayAndMondayWeekBoundariesAndCountsOnlyFiveSecondEntries() {
        val now = local(2026, 12, 14, 10)
        val entries = listOf(
            ListeningEntry("오늘", "가수", false, local(2026, 12, 14, 0), 5_000),
            ListeningEntry("어제", "가수", false, local(2026, 12, 13, 23, 59), 8_000),
            ListeningEntry("컷오프 미만", "가수", false, now, 4_999),
            ListeningEntry("이번 주 방송", "FM", true, local(2026, 12, 8), 12_000),
            ListeningEntry("지난 주", "가수", false, local(2026, 12, 7, 23, 59), 20_000)
        )
        val stats = buildListeningStats(entries, now)
        assertEquals(7, stats.daily.size)
        assertEquals(5_000L, stats.daily.last().listenedMs)
        assertEquals(8_000L, stats.daily[5].listenedMs)
        assertEquals(40_000L, stats.weekly[5].listenedMs)
        assertEquals(5_000L, stats.weekly.last().listenedMs)
        val monday = Calendar.getInstance().apply { timeInMillis = stats.weekly.last().startMs }
        assertEquals(Calendar.MONDAY, monday.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun independentlyRanksTopFiveTracksAndStations() {
        val now = local(2026, 12, 14)
        val entries = buildList {
            repeat(6) { add(ListeningEntry("곡$it", "가수", false, now, (6 - it) * 10_000L)) }
            repeat(6) { add(ListeningEntry("방송$it", "", true, now, (it + 1) * 10_000L)) }
            add(ListeningEntry("무시", "", false, now, 4_999))
        }
        val stats = buildListeningStats(entries, now)
        assertEquals(5, stats.topTracks.size)
        assertEquals("곡0", stats.topTracks.first().title)
        assertEquals(5, stats.topStations.size)
        assertEquals("방송5", stats.topStations.first().title)
        assertTrue(stats.topTracks.none { it.isStation })
        assertTrue(stats.topStations.all { it.isStation })
    }

    @Test
    fun emptyHistoryHasSevenZeroBucketsAndEmptyTopLists() {
        val stats = buildListeningStats(emptyList(), local(2026, 12, 14))
        assertEquals(7, stats.daily.size)
        assertTrue(stats.daily.all { it.listenedMs == 0L })
        assertTrue(stats.weekly.all { it.listenedMs == 0L })
        assertTrue(stats.topTracks.isEmpty())
        assertTrue(stats.topStations.isEmpty())
    }
}
