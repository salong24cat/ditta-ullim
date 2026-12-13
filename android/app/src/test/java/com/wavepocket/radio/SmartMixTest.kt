package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartMixTest {
    private val now = 1_800_000_000_000L

    @Test fun noHistoryMeansNoRandomOldTracks() {
        val tracks = listOf(track("old", "Old Song"), track("new", "New Song"))
        assertTrue(smartMixTracks(tracks, emptyList(), now).isEmpty())
    }

    @Test fun onlyReceiptMatchedLocalTracksAreEligibleAndStationsAreIgnored() {
        val tracks = listOf(track("a", "A"), track("b", "B"), track("c", "C"))
        val history = listOf(entry("A", now - DAY), entry("External radio", now, station = true), entry("C", now - DAY * 2))
        assertEquals(setOf("a", "c"), smartMixTracks(tracks, history, now).map { it.id }.toSet())
    }

    @Test fun frequencyAndListeningDurationContributeToRanking() {
        val tracks = listOf(track("one", "One"), track("two", "Two"))
        val history = listOf(entry("One", now - DAY)) +
            (1..4).map { entry("Two", now - DAY * it, duration = 60_000L) }
        val result = smartMixCandidates(tracks, history, now)
        assertEquals("two", result.first().track.id)
        assertEquals(4, result.first().playCount)
        assertEquals(4 * 60_000L, result.first().listenedMs)
    }

    @Test fun invalidFutureShortAndNonpositiveLimitAreIgnored() {
        val track = track("a", "A")
        val rows = listOf(entry("A", now + DAY), entry("A", now, duration = 4_999L), entry("A", now, duration = 0L))
        assertTrue(smartMixTracks(listOf(track), rows, now).isEmpty())
        assertTrue(smartMixTracks(listOf(track), listOf(entry("A", now)), now, 0).isEmpty())
    }

    @Test fun titleArtistMatchingTrimsWhitespaceAndDuplicateIdsAreDeduplicated() {
        val first = track("a", " A ")
        val duplicate = first.copy(title = "different duplicate")
        val history = listOf(entry("A", now - DAY * 10))
        assertEquals(listOf("a"), smartMixTracks(listOf(first, duplicate), history, now).map { it.id })
    }

    private fun track(id: String, title: String) = LocalTrack(id = id, uri = "file:///$id", title = title, artist = "Artist")
    private fun entry(title: String, at: Long, duration: Long = 10_000L, station: Boolean = false) =
        ListeningEntry(title, "Artist", station, at, duration)

    companion object { private const val DAY = 86_400_000L }
}
