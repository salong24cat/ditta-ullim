package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LosslessFilterTest {
    @Test
    fun recognizesExplicitLosslessExtensionsAndMimeTypes() {
        val flac = LocalTrack(id = "flac", uri = "content://media/1", title = "FLAC", fileName = "song.FLAC")
        val wav = LocalTrack(id = "wav", uri = "content://media/2", title = "WAV", mimeType = "audio/wav; codecs=1")
        val aiff = LocalTrack(id = "aiff", uri = "content://media/3/song.aiff", title = "AIFF")
        assertTrue(isKnownLosslessTrack(flac))
        assertTrue(isKnownLosslessTrack(wav))
        assertTrue(isKnownLosslessTrack(aiff))
        assertEquals(listOf("flac", "wav", "aiff"), filterLosslessTracks(listOf(flac, wav, aiff)).map { it.id })
    }

    @Test
    fun unknownOrMissingFormatIsNotGuessedToBeLossless() {
        val unknown = LocalTrack(id = "unknown", uri = "content://provider/item/7", title = "Unknown")
        val mp3 = LocalTrack(id = "mp3", uri = "content://media/audio.mp3", title = "MP3", mimeType = "audio/mpeg")
        assertFalse(isKnownLosslessTrack(unknown))
        assertFalse(isKnownLosslessTrack(mp3))
        assertTrue(filterLosslessTracks(listOf(unknown, mp3)).isEmpty())
    }

    @Test
    fun normalizesExtensionsAndRejectsConflictingFormatMetadata() {
        val upperCaseQuery = LocalTrack(id = "flac", uri = "content://provider/track.FLAC?token=hidden", title = "FLAC")
        val conflictingLossyMime = LocalTrack(id = "mime-conflict", uri = "content://provider/track.flac", title = "Conflict", mimeType = "audio/mpeg")
        val conflictingExtension = LocalTrack(id = "extension-conflict", uri = "content://provider/track.flac", title = "Conflict", fileName = "track.mp3", mimeType = "audio/flac")
        val conflictingLosslessFormats = LocalTrack(id = "family-conflict", uri = "content://provider/track.flac", title = "Conflict", mimeType = "audio/wav")

        assertTrue(isKnownLosslessTrack(upperCaseQuery))
        assertFalse(isKnownLosslessTrack(conflictingLossyMime))
        assertFalse(isKnownLosslessTrack(conflictingExtension))
        assertFalse(isKnownLosslessTrack(conflictingLosslessFormats))
    }

    @Test
    fun losslessFilterIntersectsWithSearchAndTheSelectedCategory() {
        val tracks = listOf(
            LocalTrack(id = "one", uri = "content://one", title = "Evening", artist = "A", fileName = "evening.flac"),
            LocalTrack(id = "two", uri = "content://two", title = "Evening", artist = "B", fileName = "evening.mp3"),
            LocalTrack(id = "three", uri = "content://three", title = "Morning", artist = "A", fileName = "morning.wav")
        )
        val favoritesCategory = tracks.filter { it.id != "three" }
        val afterSearch = filterTracksForSearch(favoritesCategory, "evening")
        assertEquals(listOf("one"), filterLosslessTracks(afterSearch).map { it.id })
        assertEquals(listOf("one", "three"), filterLosslessTracks(tracks).map { it.id })
    }
}
