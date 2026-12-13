package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackQueueTest {
    private val tracks = listOf(
        LocalTrack(id = "first", uri = "content://audio/first", title = "First"),
        LocalTrack(id = "middle", uri = "content://audio/middle", title = "Middle"),
        LocalTrack(id = "last", uri = "content://audio/last", title = "Last")
    )

    @Test
    fun startsAtSelectedTrackWithinTheQueue() {
        assertEquals(1, playlistStartIndex(tracks, "middle"))
    }

    @Test
    fun fallsBackToFirstTrackForUnknownOrMissingSelection() {
        assertEquals(0, playlistStartIndex(tracks, "missing"))
        assertEquals(0, playlistStartIndex(tracks, null))
        assertEquals(0, playlistStartIndex(emptyList(), "missing"))
    }
}
