package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackVolumeTest {
    @Test
    fun missingPreferenceUsesThirtyFivePercent() {
        assertEquals(0.35f, normalizedPlaybackVolume(null), 0f)
    }

    @Test
    fun savedVolumeIsPreservedAndClamped() {
        assertEquals(0.62f, normalizedPlaybackVolume(0.62f), 0f)
        assertEquals(0f, normalizedPlaybackVolume(-0.1f), 0f)
        assertEquals(1f, normalizedPlaybackVolume(1.4f), 0f)
        assertEquals(0.35f, normalizedPlaybackVolume(Float.NaN), 0f)
    }
}
