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
    fun streamStepIsShownAsTheSameFractionThePhoneUses() {
        assertEquals(0f, streamVolumeFraction(0, 15), 0f)
        assertEquals(1f, streamVolumeFraction(15, 15), 0f)
        assertEquals(0.5f, streamVolumeFraction(5, 10), 0f)
    }

    @Test
    fun sliderValueLandsOnTheNearestStreamStep() {
        assertEquals(8, streamVolumeIndex(0.5f, 15))
        assertEquals(15, streamVolumeIndex(1.4f, 15))
        assertEquals(0, streamVolumeIndex(-0.2f, 15))
        assertEquals(4, streamVolumeIndex(0.4f, 10))
    }

    @Test
    fun outputWithoutStreamStepsStaysSilent() {
        assertEquals(0f, streamVolumeFraction(3, 0), 0f)
        assertEquals(0, streamVolumeIndex(0.6f, 0))
    }
}
