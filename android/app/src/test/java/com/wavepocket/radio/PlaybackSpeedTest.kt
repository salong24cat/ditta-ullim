package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpeedTest {
    @Test
    fun snapsAnyValueToTheNearestSupportedSpeed() {
        assertEquals(1f, normalizedPlaybackSpeed(null), 0f)
        assertEquals(1.25f, normalizedPlaybackSpeed(1.2f), 0f)
        assertEquals(1.5f, normalizedPlaybackSpeed(9f), 0f)
        assertEquals(0.8f, normalizedPlaybackSpeed(0.1f), 0f)
        assertEquals(1f, normalizedPlaybackSpeed(Float.NaN), 0f)
    }

    @Test
    fun cyclesThroughAllFourSpeeds() {
        assertEquals(0.8f, nextPlaybackSpeed(1.5f), 0f)
        assertEquals(1f, nextPlaybackSpeed(0.8f), 0f)
        assertEquals(1.25f, nextPlaybackSpeed(1f), 0f)
        assertEquals(1.5f, nextPlaybackSpeed(1.25f), 0f)
    }

    @Test
    fun formatsCompactSpeedLabels() {
        assertEquals("1×", formatPlaybackSpeed(1f))
        assertEquals("0.8×", formatPlaybackSpeed(0.8f))
        assertEquals("1.25×", formatPlaybackSpeed(1.25f))
        assertEquals("1.5×", formatPlaybackSpeed(1.49f))
    }

    @Test
    fun abRangeNeedsAtLeastOneSecond() {
        assertFalse(AbRepeatRange(10_000L, 10_500L).isValid)
        assertTrue(AbRepeatRange(10_000L, 11_000L).isValid)
        assertEquals(2_000L, AbRepeatRange(3_000L, 5_000L).durationMs)
    }

    @Test
    fun seekTargetJumpsBackOnlyAfterPassingB() {
        val range = AbRepeatRange(10_000L, 25_000L)
        assertEquals(10_000L, abRepeatSeekTarget(25_000L, range) ?: -1L)
        assertEquals(10_000L, abRepeatSeekTarget(60_000L, range) ?: -1L)
        assertNull(abRepeatSeekTarget(24_999L, range))
        assertNull(abRepeatSeekTarget(24_999L, null))
        assertNull(abRepeatSeekTarget(5_000L, AbRepeatRange(10_000L, 10_400L)))
    }

    @Test
    fun anchorPressesAreNormalisedIntoStartAndEnd() {
        val forward = abRepeatFromAnchor(5_000L, 12_000L)
        assertEquals(5_000L, forward?.startMs ?: -1L)
        assertEquals(12_000L, forward?.endMs ?: -1L)
        val backward = abRepeatFromAnchor(12_000L, 5_000L)
        assertEquals(5_000L, backward?.startMs ?: -1L)
        assertEquals(12_000L, backward?.endMs ?: -1L)
        assertNull(abRepeatFromAnchor(5_000L, 5_400L))
    }

    @Test
    fun describesAbRangeAsClockRange() {
        assertEquals("A-B", describeAbRepeat(null))
        assertEquals("01:05–02:10", describeAbRepeat(AbRepeatRange(65_000L, 130_000L)))
    }
}
