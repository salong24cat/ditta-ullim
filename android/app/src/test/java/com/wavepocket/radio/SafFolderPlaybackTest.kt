package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafFolderPlaybackTest {
    @Test fun audioExtensionsAndMimeTypesAreRecognizedCaseInsensitively() {
        assertTrue(isSafAudioEntry("SONG.FLAC", "application/octet-stream"))
        assertTrue(isSafAudioEntry("track", "AuDiO/MPEG"))
        assertTrue(isSafAudioEntry("recording.wav", ""))
        assertFalse(isSafAudioEntry("cover.jpg", "image/jpeg"))
        assertFalse(isSafAudioEntry("notes.txt", "text/plain"))
    }

    @Test fun directoriesAreListedBeforeAlphabetizedAudioFiles() {
        val input = listOf(
            SafFolderEntry("z", "zeta.mp3", false),
            SafFolderEntry("d2", "Beta", true),
            SafFolderEntry("a", "alpha.flac", false),
            SafFolderEntry("d1", "alpha", true)
        )
        assertEquals(listOf("d1", "d2", "a", "z"), orderSafFolderEntries(input).map { it.documentId })
    }

    @Test fun orderingIsStableForEqualNames() {
        val input = listOf(SafFolderEntry("b", "same", true), SafFolderEntry("a", "same", true))
        assertEquals(listOf("a", "b"), orderSafFolderEntries(input).map { it.documentId })
    }
}
