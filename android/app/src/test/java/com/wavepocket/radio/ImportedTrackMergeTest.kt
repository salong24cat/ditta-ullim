package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportedTrackMergeTest {
    @Test
    fun sameTitleAndFilenameDoNotMergeDifferentTrackIdsOrUris() {
        val first = LocalTrack(id = "telegram-message-1", uri = "content://media/1", title = "Same title", fileName = "same.mp3")
        val second = LocalTrack(id = "telegram-message-2", uri = "content://media/2", title = "Same title", fileName = "same.mp3")

        val result = upsertImportedTrack(listOf(first), second)

        assertEquals(listOf(first, second), result.tracks)
        assertEquals(second, result.storedTrack)
    }

    @Test
    fun sameStableIdUpdatesTrackAndKeepsFavorite() {
        val existing = LocalTrack(id = "telegram-message-7", uri = "content://media/old", title = "Old", isFavorite = true)
        val updated = LocalTrack(id = "telegram-message-7", uri = "content://media/new", title = "New")

        val result = upsertImportedTrack(listOf(existing), updated)

        assertEquals(1, result.tracks.size)
        assertEquals(updated.copy(isFavorite = true), result.storedTrack)
        assertEquals(result.storedTrack, result.tracks.single())
    }

    @Test
    fun sameUriKeepsPlaylistIdentityAndFavorite() {
        val existing = LocalTrack(id = "playlist-track-id", uri = "content://media/shared", title = "Old", isFavorite = true)
        val incoming = LocalTrack(id = "new-import-id", uri = "content://media/shared", title = "Updated")

        val result = upsertImportedTrack(listOf(existing), incoming)

        assertEquals(1, result.tracks.size)
        assertEquals("playlist-track-id", result.storedTrack.id)
        assertTrue(result.storedTrack.isFavorite)
        assertEquals("Updated", result.storedTrack.title)
    }

    @Test
    fun blankUrisDoNotMakeUnrelatedTracksDuplicates() {
        val existing = LocalTrack(id = "first", uri = "", title = "A")
        val incoming = LocalTrack(id = "second", uri = "", title = "A")

        val result = upsertImportedTrack(listOf(existing), incoming)

        assertEquals(2, result.tracks.size)
        assertFalse(result.tracks[1].isFavorite)
    }
}
