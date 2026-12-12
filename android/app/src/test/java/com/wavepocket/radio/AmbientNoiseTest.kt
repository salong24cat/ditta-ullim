package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientNoiseTest {
    @Test
    fun gainCurveIsSilentAtZeroAndFullAtOne() {
        assertEquals(0f, ambientGain(0f), 0f)
        assertEquals(1f, ambientGain(1f), 0f)
        assertEquals(0.5f, ambientGain(0.5f), 0.0001f)
        assertEquals(1f, ambientGain(4f), 0f)
        assertEquals(0f, ambientGain(-2f), 0f)
    }

    @Test
    fun gainCurveRisesMonotonically() {
        var previous = ambientGain(0f)
        var value = 0.05f
        while (value <= 1f) {
            val current = ambientGain(value)
            assertTrue(current >= previous)
            previous = current
            value += 0.05f
        }
    }

    @Test
    fun threeLayersHaveKoreanLabels() {
        assertEquals(3, AmbientLayer.values().size)
        assertEquals("빗소리", AmbientLayer.RAIN.label)
        assertEquals("파도", AmbientLayer.WAVES.label)
        assertEquals("장작불", AmbientLayer.FIRE.label)
    }
}
