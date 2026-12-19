package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportPreviewTest {
    @Test
    fun exactFilenameAndKnownSizeMatchIsOnlyMarkedAsSuspect() {
        val entry = classifyImportPreview(
            candidates = listOf(candidate("incoming", " Song.MP3 ", 1_024L)),
            existingFiles = listOf(ExistingImportFile("song.mp3", 1_024L))
        ).single()

        assertTrue(entry.isDuplicateSuspect)
        assertFalse(entry.initiallySelected)
        assertEquals("Song.MP3", entry.displayName)
        assertEquals(1_024L, entry.sizeBytes)
    }

    @Test
    fun duplicateWithinBatchKeepsFirstSelectedAndFlagsLaterEntry() {
        val entries = classifyImportPreview(
            candidates = listOf(
                candidate("first", "same.flac", 4096L),
                candidate("second", "SAME.FLAC", 4096L)
            ),
            existingFiles = emptyList()
        )

        assertFalse(entries[0].isDuplicateSuspect)
        assertTrue(entries[0].initiallySelected)
        assertTrue(entries[1].isDuplicateSuspect)
        assertFalse(entries[1].initiallySelected)
    }

    @Test
    fun unknownSizeIsNotZeroAndCannotMatchOrBePreemptivelyExcluded() {
        val entry = classifyImportPreview(
            candidates = listOf(candidate("unknown", "song.mp3", null)),
            existingFiles = listOf(ExistingImportFile("song.mp3", 0L))
        ).single()

        assertEquals(null, entry.sizeBytes)
        assertFalse(entry.isZeroByte)
        assertFalse(entry.isDuplicateSuspect)
        assertTrue(entry.initiallySelected)
    }

    @Test
    fun zeroByteAndUnreadableTracksAreNotSelectedByDefault() {
        val empty = classifyImportPreview(
            candidates = listOf(ImportPreviewCandidate("empty", "empty.mp3", 0L, null)),
            existingFiles = emptyList()
        ).single()
        val unreadable = classifyImportPreview(
            candidates = listOf(ImportPreviewCandidate("bad", "bad.mp3", 12L, null)),
            existingFiles = emptyList()
        ).single()

        assertTrue(empty.isZeroByte)
        assertFalse(empty.initiallySelected)
        assertFalse(unreadable.isZeroByte)
        assertFalse(unreadable.initiallySelected)
    }

    @Test
    fun sizeFormattingUsesReadableUnits() {
        assertEquals("0 B", formatImportSize(0L))
        assertEquals("1.0 KB", formatImportSize(1_024L))
        assertEquals("1.0 MB", formatImportSize(1_048_576L))
        assertEquals("1.00 GB", formatImportSize(1_073_741_824L))
    }

    private fun candidate(key: String, name: String, size: Long?) = ImportPreviewCandidate(
        key = key,
        displayName = name,
        sizeBytes = size,
        track = LocalTrack(id = key, uri = "content://music/$key", title = name, fileName = name)
    )
}
