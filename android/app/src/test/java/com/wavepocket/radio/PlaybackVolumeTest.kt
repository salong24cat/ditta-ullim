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

    @Test
    fun convertsNormalizedSliderToDeviceVolumeAcrossFullRange() {
        assertEquals(2, deviceVolumeFromNormalized(0f, 2, 18))
        assertEquals(10, deviceVolumeFromNormalized(0.5f, 0, 20))
        assertEquals(20, deviceVolumeFromNormalized(1f, 0, 20))
    }

    @Test
    fun convertsDeviceVolumeBackAndHonoursMute() {
        assertEquals(0.1875f, normalizedVolumeFromDevice(5, 2, 18)!!, 0f)
        assertEquals(0f, normalizedVolumeFromDevice(10, 0, 20, muted = true)!!, 0f)
        assertEquals(1f, normalizedVolumeFromDevice(30, 0, 20)!!, 0f)
    }

    @Test
    fun invalidDeviceRangeIsNotPresentedAsAWorkingVolumeControl() {
        assertEquals(null, deviceVolumeFromNormalized(0.5f, 4, 4))
        assertEquals(null, normalizedVolumeFromDevice(4, 4, 4))
    }

    @Test
    fun streamMusicConversionsUseSystemSteps() {
        assertEquals(5, systemMusicVolumeFromNormalized(0.35f, maxVolume = 15))
        assertEquals(0.33333334f, normalizedSystemMusicVolume(currentVolume = 5, maxVolume = 15)!!, 0.000001f)
        assertEquals(null, normalizedSystemMusicVolume(currentVolume = 0, maxVolume = 0))
    }
}
