package com.wavepocket.radio

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FtpCacheCleanupTest {
    @Test
    fun removesExpiredAudioAndAbandonedPartialFilesButKeepsRecentFiles() {
        val directory = Files.createTempDirectory("wavepocket-ftp-cache").toFile()
        try {
            val now = System.currentTimeMillis()
            val expiredAudio = createFile(directory, "old.mp3", now - FTP_AUDIO_CACHE_MAX_AGE_MS - 1_000)
            val abandonedPartial = createFile(directory, "stale.part", now - FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS - 1_000)
            val recentAudio = createFile(directory, "recent.flac", now - 60_000)
            val recentPartial = createFile(directory, "active.part", now - 60_000)

            assertEquals(2, pruneFtpAudioCache(directory, now))
            assertFalse(expiredAudio.exists())
            assertFalse(abandonedPartial.exists())
            assertTrue(recentAudio.exists())
            assertTrue(recentPartial.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun sizeLimitEvictsOldestEligibleAudioAndPreservesFreshPlaybackFiles() {
        val directory = Files.createTempDirectory("wavepocket-ftp-cache-size").toFile()
        try {
            val now = System.currentTimeMillis()
            val oldest = createFile(directory, "oldest.mp3", now - 3 * FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS, 7)
            val nextOldest = createFile(directory, "next.mp3", now - 2 * FTP_AUDIO_CACHE_PARTIAL_MAX_AGE_MS, 7)
            val fresh = createFile(directory, "fresh.mp3", now - 60_000, 5)

            assertEquals(2, pruneFtpAudioCache(directory, now, maxCacheBytes = 10))
            assertFalse(oldest.exists())
            assertFalse(nextOldest.exists())
            assertTrue(fresh.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun createFile(directory: File, name: String, modifiedAt: Long, size: Int = 1): File =
        File(directory, name).apply {
            writeBytes(ByteArray(size))
            check(setLastModified(modifiedAt))
        }
}
