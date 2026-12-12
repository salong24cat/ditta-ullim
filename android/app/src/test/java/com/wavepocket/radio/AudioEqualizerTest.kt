package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEqualizerTest {
    @Test
    fun gainsArePaddedClampedAndSanitised() {
        val gains = normalizeEqualizerGains(listOf(20f, -40f, Float.NaN, 3f))
        assertEquals(EQUALIZER_BAND_COUNT, gains.size)
        assertEquals(EQUALIZER_MAX_GAIN_DB, gains[0], 0f)
        assertEquals(EQUALIZER_MIN_GAIN_DB, gains[1], 0f)
        assertEquals(0f, gains[2], 0f)
        assertEquals(3f, gains[3], 0f)
        assertEquals(0f, gains[9], 0f)
    }

    @Test
    fun presetsProvideTenBandCurves() {
        EqualizerPreset.values().forEach { preset ->
            assertEquals(EQUALIZER_BAND_COUNT, equalizerPresetGains(preset).size)
        }
        assertEquals(0f, equalizerPresetGains(EqualizerPreset.FLAT).max(), 0f)
        assertTrue(equalizerPresetGains(EqualizerPreset.BASS).first() > 0f)
        assertTrue(equalizerPresetGains(EqualizerPreset.VOCAL)[5] > 0f)
    }

    @Test
    fun interpolationFollowsTheNearestBandCentres() {
        val flat = equalizerPresetGains(EqualizerPreset.FLAT)
        assertEquals(0f, equalizerGainAtFrequency(flat, 31f), 0f)
        assertEquals(0f, equalizerGainAtFrequency(flat, 16_000f), 0f)

        val bass = equalizerPresetGains(EqualizerPreset.BASS)
        assertEquals(8f, equalizerGainAtFrequency(bass, 10f), 0f)
        assertEquals(8f, equalizerGainAtFrequency(bass, 31f), 0f)
        assertEquals(-3.5f, equalizerGainAtFrequency(bass, 22_000f), 0f)

        val single = listOf(0f, 10f) + List(8) { 0f }
        val middle = equalizerGainAtFrequency(single, 44f)
        assertTrue(middle > 0f && middle < 10f)
    }

    @Test
    fun mapsTenBandsOntoTheDeviceBands() {
        val centres = floatArrayOf(60f, 230f, 910f, 3_600f, 14_000f)
        val mapped = mapEqualizerGainsToBands(equalizerPresetGains(EqualizerPreset.JAZZ), centres)
        assertEquals(5, mapped.size)
        assertEquals(equalizerGainAtFrequency(equalizerPresetGains(EqualizerPreset.JAZZ), 910f), mapped[2], 0f)
    }

    @Test
    fun bandLabelsUseCompactFrequencies() {
        assertEquals("31", equalizerBandLabel(0))
        assertEquals("250", equalizerBandLabel(3))
        assertEquals("1k", equalizerBandLabel(5))
        assertEquals("16k", equalizerBandLabel(9))
        assertEquals("", equalizerBandLabel(11))
    }

    @Test
    fun gainIntensityIsNormalised() {
        assertEquals(0f, equalizerGainIntensity(0f), 0f)
        assertEquals(0.5f, equalizerGainIntensity(6f), 0f)
        assertEquals(1f, equalizerGainIntensity(30f), 0f)
        assertFalse(equalizerGainIntensity(-3f) > 0.3f)
    }
}
