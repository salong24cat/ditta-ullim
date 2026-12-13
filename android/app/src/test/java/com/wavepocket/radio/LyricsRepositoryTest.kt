package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRepositoryTest {
    @Test
    fun expandsMultipleTimestampsOnOneLineWithSharedLyricText() {
        val lines = parseSyncedLyrics("[00:01.25][00:02:50]안녕, 다시 만나")
        assertEquals(listOf(1_250L, 2_500L), lines.map { it.timeMs })
        assertEquals(listOf("안녕, 다시 만나", "안녕, 다시 만나"), lines.map { it.text })
    }

    @Test
    fun acceptsThreeDigitFractionsAndSortsOutOfOrderLines() {
        val lines = parseSyncedLyrics("[01:03.345]늦은 줄\n[00:09.90]먼저")
        assertEquals(listOf(9_900L, 63_345L), lines.map { it.timeMs })
        assertEquals(listOf("먼저", "늦은 줄"), lines.map { it.text })
    }

    @Test
    fun ignoresMetadataAndMalformedLinesAndFindsActiveLine() {
        val lines = parseSyncedLyrics("[ar:가수]\n깨진 가사\n[00:01.00]하나\n[00:05]둘")
        assertEquals(2, lines.size)
        assertEquals(-1, activeLyricLineIndex(lines, 0L))
        assertEquals(0, activeLyricLineIndex(lines, 3_000L))
        assertEquals(1, activeLyricLineIndex(lines, 5_000L))
        assertTrue(parseSyncedLyrics(null).isEmpty())
    }
}
