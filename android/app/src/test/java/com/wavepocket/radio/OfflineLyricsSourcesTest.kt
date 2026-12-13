package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream

class OfflineLyricsSourcesTest {
    @Test
    fun derivesSiblingNameFromFilenameAndPath() {
        assertEquals("Song.lrc", lrcSiblingName("/music/Song.flac"))
        assertEquals("Track name.lrc", lrcSiblingName("Track name.mp3"))
        assertEquals("recording.lrc", lrcSiblingName("recording"))
        assertNull(lrcSiblingName("  "))
        assertNull(lrcSiblingName(".mp3"))
    }

    @Test
    fun readsUtf8WithinLimitAndRejectsOversizedInput() {
        val lrc = "[00:01.25]안녕\n".toByteArray(Charsets.UTF_8)
        assertEquals("[00:01.25]안녕", readBoundedUtf8(ByteArrayInputStream(lrc), lrc.size))
        assertNull(readBoundedUtf8(ByteArrayInputStream(lrc), lrc.size - 1))
        assertNull(readBoundedUtf8(ByteArrayInputStream(byteArrayOf()), 0))
    }

    @Test
    fun retainedLrcTextRemainsReadableByExistingSyncedParser() {
        val text = "[00:02.50]두 번째\n[00:01.00]첫 번째"
        val result = LyricsResult(
            plainLyrics = parseSyncedLyrics(text).joinToString("\n") { it.text },
            syncedLyrics = text,
            source = "Local LRC"
        )
        assertEquals(listOf(1_000L, 2_500L), parseSyncedLyrics(result.syncedLyrics).map { it.timeMs })
        assertEquals("첫 번째\n두 번째", result.plainLyrics)
    }
}
