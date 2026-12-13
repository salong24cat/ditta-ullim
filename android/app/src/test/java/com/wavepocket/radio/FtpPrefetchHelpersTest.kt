package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtpPrefetchHelpersTest {
    @Test fun remotePathsCannotEscapeRootAndNormalizeDuplicates() {
        assertEquals("/music/live", normalizeRemotePath("/music/./albums/../live/"))
        assertEquals("/", normalizeRemotePath("../../"))
    }

    @Test fun onlySupportedAudioExtensionsAreAcceptedAndNamesAreSafe() {
        assertEquals("mp3", audioExtension("TRACK.MP3"))
        assertNull(audioExtension("readme.txt"))
        assertEquals("my_song.mp3", safeAudioFilename("../my:song.mp3"))
        assertNull(safeAudioFilename("../../secret.txt"))
        assertNull(safeAudioFilename(".mp3"))
        assertTrue(safeAudioFilename("한글 노래.flac")!!.endsWith(".flac"))
    }

    @Test fun cancellationIsObservedByTransferLoopHelper() {
        var thrown = false
        try { checkPrefetchCancellation { true } } catch (_: java.io.IOException) { thrown = true }
        assertTrue(thrown)
        assertFalse(runCatching { checkPrefetchCancellation { false } }.isFailure)
    }

    @Test fun limitsAreConservativeAndExplicit() {
        assertEquals(100, FTP_PREFETCH_MAX_FILES)
        assertEquals(2_000, FTP_PREFETCH_MAX_DIRECTORIES)
        assertEquals(1024L * 1024L * 1024L, FTP_PREFETCH_MAX_BYTES)
        assertEquals(256L * 1024L * 1024L, FTP_PREFETCH_MAX_FILE_BYTES)
    }
}
