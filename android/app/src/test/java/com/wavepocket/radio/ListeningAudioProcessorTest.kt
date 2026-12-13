package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningAudioProcessorTest {
    @Test fun balanceMovesOnlyTowardSelectedSide() {
        assertEquals(1f to 1f, stereoBalanceGains(0f))
        assertEquals(1f to 0f, stereoBalanceGains(-1f))
        assertEquals(0f to 1f, stereoBalanceGains(1f))
        assertEquals(1f to 0.5f, stereoBalanceGains(-0.5f))
        assertEquals(0.5f to 1f, stereoBalanceGains(0.5f))
    }

    @Test fun monoUsesTheAverageOfLeftAndRight() {
        assertEquals(0, monoMix(12_000, -12_000))
        assertEquals(500, monoMix(1_000, 0))
        assertEquals(-2_000, monoMix(-3_000, -1_000))
    }

    @Test fun normalizationTargetsAreBoundedAndBypassedWhenDisabled() {
        assertEquals(2f, normalizedGainTarget(0.02f, true))
        assertEquals(1f, normalizedGainTarget(0.16f, true))
        assertEquals(0.5f, normalizedGainTarget(0.50f, true))
        assertEquals(1f, normalizedGainTarget(0.02f, false))
        assertEquals(1f, normalizedGainTarget(Float.NaN, true))
    }
}
