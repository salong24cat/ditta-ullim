package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackSegmentBookmarksTest {
    @Test
    fun formatsElapsedTimeWithHoursWhenNeeded() {
        assertEquals("0:00", formatBookmarkTime(999L))
        assertEquals("1:05", formatBookmarkTime(65_000L))
        assertEquals("1:01:01", formatBookmarkTime(3_661_000L))
    }

    @Test
    fun negativePositionIsNormalizedToZero() {
        assertEquals(0L, normalizeBookmarkPosition(-23L))
        assertEquals("0:00", formatBookmarkTime(-23L))
    }

    @Test
    fun trackFilterIsIsolatedAndSortedByTime() {
        val later = TrackSegmentBookmark(id = "b", trackId = "one", trackTitle = "Song", positionMs = 20_000L)
        val other = TrackSegmentBookmark(id = "c", trackId = "two", trackTitle = "Other", positionMs = 1_000L)
        val earlier = TrackSegmentBookmark(id = "a", trackId = "one", trackTitle = "Song", positionMs = 5_000L)
        assertEquals(listOf(earlier, later), bookmarksForTrack(listOf(later, other, earlier), "one"))
    }
}
