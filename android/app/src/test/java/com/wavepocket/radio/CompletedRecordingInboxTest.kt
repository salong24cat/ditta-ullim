package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class CompletedRecordingInboxTest {
    @Test fun mergeAddsPendingTracksWithoutReplacingCurrentActivityState() {
        val existing = LocalTrack(id = "old", uri = "file:///old.mp3", title = "Old")
        val pending = LocalTrack(id = "new", uri = "file:///new.mp3", title = "New")
        val data = AppData(tracks = listOf(existing), fadeSeconds = 7)

        val merged = mergeCompletedRecordingTracks(data, listOf(pending))

        assertEquals(listOf(existing, pending), merged.tracks)
        assertEquals(7, merged.fadeSeconds)
    }

    @Test fun mergeIsIdempotentByUriAndDoesNotReaddAlreadyPresentTrack() {
        val existing = LocalTrack(id = "stored", uri = "file:///same.mp3", title = "Stored")
        val staleInbox = LocalTrack(id = "queued", uri = "file:///same.mp3", title = "Queued")
        val data = AppData(tracks = listOf(existing))

        assertEquals(data, mergeCompletedRecordingTracks(data, listOf(staleInbox)))
        assertEquals(data, mergeCompletedRecordingTracks(data, listOf(staleInbox, staleInbox)))
    }

    @Test fun repeatedPendingUriIsAddedOnlyOnce() {
        val pending = LocalTrack(id = "new", uri = "file:///new.mp3", title = "New")
        assertEquals(listOf(pending), mergeCompletedRecordingTracks(AppData(), listOf(pending, pending)).tracks)
    }
}
