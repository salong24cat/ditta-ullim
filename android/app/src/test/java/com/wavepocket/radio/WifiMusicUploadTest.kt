package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiMusicUploadTest {
    @Test fun stripsPathTraversalAndKeepsSupportedAudioLeaf() {
        assertEquals("song.mp3", WifiMusicUploadServer.safeAudioFilename("../../song.mp3"))
        assertEquals("my_song.flac", WifiMusicUploadServer.safeAudioFilename("C:\\music\\my:song.flac"))
        assertNull(WifiMusicUploadServer.safeAudioFilename("../../secret.txt"))
        assertNull(WifiMusicUploadServer.safeAudioFilename(".mp3"))
        assertNull(WifiMusicUploadServer.safeAudioFilename("   "))
    }

    @Test fun filenameSanitizationRejectsControlAndUnsupportedExtensions() {
        assertEquals("live_.mp3", WifiMusicUploadServer.safeAudioFilename("live\u0000.mp3"))
        assertNull(WifiMusicUploadServer.safeAudioFilename("track.exe"))
        assertEquals("hidden.mp3", WifiMusicUploadServer.safeAudioFilename(".hidden.mp3"))
    }
    @Test fun contentTypesAreSelectedFromSanitizedAudioExtension() {
        assertEquals("audio/mpeg", WifiMusicUploadServer.contentTypeFor("track.MP3"))
        assertEquals("audio/flac", WifiMusicUploadServer.contentTypeFor("track.flac"))
        assertEquals("audio/ogg", WifiMusicUploadServer.contentTypeFor("track.opus"))
        assertEquals("application/octet-stream", WifiMusicUploadServer.contentTypeFor("track.bin"))
    }

    @Test fun storageGuardKeepsSafetyMarginAndAccountsForConcurrentReservations() {
        val cushion = WifiMusicUploadServer.MIN_FREE_SPACE_BYTES
        assertTrue(WifiMusicUploadServer.hasStorageCapacity(cushion + 10L, 0L, 10L))
        assertFalse(WifiMusicUploadServer.hasStorageCapacity(cushion + 9L, 0L, 10L))
        assertFalse(WifiMusicUploadServer.hasStorageCapacity(cushion + 20L, 11L, 10L))
        assertTrue(WifiMusicUploadServer.hasStorageCapacity(cushion + 21L, 11L, 10L))
    }

    @Test fun storageGuardRejectsInvalidOrOverflowProneValues() {
        assertFalse(WifiMusicUploadServer.hasStorageCapacity(Long.MAX_VALUE, Long.MAX_VALUE, 1L))
        assertFalse(WifiMusicUploadServer.hasStorageCapacity(1L, 0L, -1L))
        assertFalse(WifiMusicUploadServer.hasStorageCapacity(-1L, 0L, 1L))
    }
}
