package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutomaticMoodQueueTest {
    private fun track(id: String, title: String = id, artist: String = "Artist") =
        LocalTrack(id = id, uri = "file:///$id", title = title, artist = artist)

    private fun local(hour: Int): Long = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.DECEMBER, 14, hour, 0)
    }.timeInMillis

    private fun tag(id: String, value: String) = TrackMoodTag(id, id, value)
    private fun entry(title: String, started: Long, duration: Long = 10_000, station: Boolean = false, artist: String = "Artist") =
        ListeningEntry(title, artist, station, started, duration)

    @Test fun daypartBoundariesUseLocalMorningAfternoonAndNight() {
        assertEquals(QueueDaypart.NIGHT, daypartAt(local(4)))
        assertEquals(QueueDaypart.MORNING, daypartAt(local(5)))
        assertEquals(QueueDaypart.MORNING, daypartAt(local(11)))
        assertEquals(QueueDaypart.AFTERNOON, daypartAt(local(12)))
        assertEquals(QueueDaypart.AFTERNOON, daypartAt(local(17)))
        assertEquals(QueueDaypart.NIGHT, daypartAt(local(18)))
        assertEquals(QueueDaypart.NIGHT, daypartAt(local(23)))
    }

    @Test fun daypartTagsRankHigherAndExposeScoreExplanation() {
        val tracks = listOf(track("untagged"), track("morning"), track("focus"), track("night"))
        val tags = listOf(tag("morning", "  아침 "), tag("focus", "FOCUS"), tag("night", "밤"))
        val result = automaticMoodQueue(tracks, tags, emptyList(), local(8), daypart = QueueDaypart.MORNING)
        assertEquals(listOf("focus", "morning", "night", "untagged"), result.map { it.track.id })
        assertEquals(12, result.first { it.track.id == "focus" }.score)
        assertEquals(listOf("FOCUS"), result.first { it.track.id == "focus" }.matchedTags)
        assertEquals(12, result.first { it.track.id == "morning" }.score)
        assertEquals(0, result.last().score)
    }

    @Test fun nightAndAfternoonHaveDistinctPreferences() {
        val tracks = listOf(track("sleep"), track("energy"), track("work"))
        val tags = listOf(tag("sleep", "sleep"), tag("energy", "upbeat"), tag("work", "업무"))
        val afternoon = automaticMoodQueue(tracks, tags, emptyList(), local(13), daypart = QueueDaypart.AFTERNOON)
        val night = automaticMoodQueue(tracks, tags, emptyList(), local(21), daypart = QueueDaypart.NIGHT)
        assertEquals("energy", afternoon.first().track.id)
        assertEquals("work", afternoon[1].track.id)
        assertEquals("sleep", night.first().track.id)
        assertTrue(afternoon.first().score > night.first { it.track.id == "energy" }.score)
    }

    @Test fun validRecentLocalTrackPlaysPenalizeScoreAndExposeHistoryEvidence() {
        val now = local(12)
        val tracks = listOf(track("heard", title = "A"), track("fresh", title = "B"))
        val history = listOf(entry("A", now - 1_000), entry("A", now - 2_000), entry("A", now - 3_000), entry("A", now - 4_000))
        val result = automaticMoodQueue(tracks, listOf(tag("heard", "upbeat"), tag("fresh", "upbeat")), history, now, daypart = QueueDaypart.AFTERNOON)
        val heard = result.first { it.track.id == "heard" }
        assertEquals(4, heard.recentPlayCount)
        assertEquals(now - 1_000, heard.lastPlayedAtMs)
        assertEquals(-6, heard.score) // +12 tag affinity, -18 capped recent penalty
        assertEquals("fresh", result.first().track.id)
    }

    @Test fun invalidStationShortListenFutureAndOlderThanWindowDoNotAffectQueue() {
        val now = local(12)
        val history = listOf(
            entry("A", now - 1000, station = true),
            entry("A", now - 2000, duration = 4_999),
            entry("A", now + 1000),
            entry("A", now - 24L * 60 * 60 * 1000 - 1)
        )
        val item = automaticMoodQueue(listOf(track("a", "A")), emptyList(), history, now).single()
        assertEquals(0, item.recentPlayCount)
        assertNull(item.lastPlayedAtMs)
    }

    @Test fun duplicateTrackIdsAreCollapsedAndEqualScoresUseStableIdOrder() {
        val tracks = listOf(track("z"), track("a"), track("a", title = "second copy"), track("m"))
        val first = automaticMoodQueue(tracks, emptyList(), emptyList(), local(12))
        val second = automaticMoodQueue(tracks.reversed(), emptyList(), emptyList(), local(12))
        assertEquals(listOf("a", "m", "z"), first.map { it.track.id })
        assertEquals(first.map { it.track.id }, second.map { it.track.id })
    }

    @Test fun zeroLimitAndEmptyLibraryReturnEmptyAndLimitIsAppliedAfterRanking() {
        assertTrue(automaticMoodQueue(emptyList(), emptyList(), emptyList(), local(12)).isEmpty())
        assertTrue(automaticMoodQueue(listOf(track("a")), emptyList(), emptyList(), local(12), limit = 0).isEmpty())
        assertEquals(2, automaticMoodQueue((1..5).map { track("$it") }, emptyList(), emptyList(), local(12), limit = 2).size)
    }

    @Test fun onlySuppliedLocalTracksCanBeReturnedAndUnknownTagsStayEligible() {
        val items = automaticMoodQueue(
            tracks = listOf(track("local")),
            moodTags = listOf(tag("not-in-library", "morning")),
            history = listOf(entry("remote", local(12))),
            nowMs = local(12)
        )
        assertEquals(listOf("local"), items.map { it.track.id })
        assertEquals(0, items.single().score)
    }

    @Test fun nextBoundaryIsTheNextLocalMoodTransitionWithoutPolling() {
        assertEquals(local(5), nextDaypartBoundaryMs(local(4)))
        assertEquals(local(12), nextDaypartBoundaryMs(local(8)))
        assertEquals(local(18), nextDaypartBoundaryMs(local(17)))
        val late = Calendar.getInstance().apply { timeInMillis = local(23) }
        late.add(Calendar.DAY_OF_YEAR, 1)
        late.set(Calendar.HOUR_OF_DAY, 5)
        late.set(Calendar.MINUTE, 0)
        late.set(Calendar.SECOND, 0)
        late.set(Calendar.MILLISECOND, 0)
        assertEquals(late.timeInMillis, nextDaypartBoundaryMs(local(23)))
    }

    @Test fun queueInputsReflectDaypartTagHistoryAndTrackChanges() {
        val now = local(8)
        val tracks = listOf(track("one"))
        val tags = listOf(tag("one", "focus"))
        val history = listOf(entry("one", now - 10_000))
        val initial = automaticMoodQueueInputs(tracks, tags, emptyList(), now)
        assertEquals(QueueDaypart.MORNING, initial.daypart)
        assertEquals(listOf("one"), initial.trackIds)
        assertEquals(emptyList<Triple<String, String, Long>>(), initial.recentHistory)
        val updated = automaticMoodQueueInputs(tracks + track("two"), tags + tag("two", "night"), history, now)
        assertEquals(listOf("one", "two"), updated.trackIds)
        assertEquals(listOf("one" to "focus", "two" to "night"), updated.tagAssignments)
        assertEquals(1, updated.recentHistory.size)
        assertTrue(initial != updated)
    }

}
