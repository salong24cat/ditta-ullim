package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class BatterySaverPolicyTest {
    @Test
    fun disabledPolicyLeavesAllRequestedVisualWorkUnchanged() {
        val result = BatterySaverPolicy.evaluate(
            settings = BatterySaverSettings(enabled = false),
            isAppForeground = false,
            requestedWaveformRefreshHz = 30,
        )

        assertEquals(
            BatterySaverVisualPolicy(
                reduceBlur = false,
                reduceFilmGrain = false,
                waveformRefreshHz = 30,
            ),
            result,
        )
    }

    @Test
    fun enabledForegroundReducesConfiguredEffectsButKeepsWaveformRate() {
        val result = BatterySaverPolicy.evaluate(
            settings = BatterySaverSettings(enabled = true),
            isAppForeground = true,
            requestedWaveformRefreshHz = 30,
        )

        assertEquals(
            BatterySaverVisualPolicy(
                reduceBlur = true,
                reduceFilmGrain = true,
                waveformRefreshHz = 30,
            ),
            result,
        )
    }

    @Test
    fun enabledBackgroundCapsWaveformRate() {
        val result = BatterySaverPolicy.evaluate(
            settings = BatterySaverSettings(
                enabled = true,
                backgroundWaveformRefreshCapHz = 5,
            ),
            isAppForeground = false,
            requestedWaveformRefreshHz = 30,
        )

        assertEquals(
            BatterySaverVisualPolicy(
                reduceBlur = true,
                reduceFilmGrain = true,
                waveformRefreshHz = 5,
                captureWaveform = false,
            ),
            result,
        )
    }

    @Test
    fun enabledBackgroundDoesNotIncreaseAnAlreadyLowerWaveformRate() {
        val result = BatterySaverPolicy.evaluate(
            settings = BatterySaverSettings(enabled = true, backgroundWaveformRefreshCapHz = 5),
            isAppForeground = false,
            requestedWaveformRefreshHz = 2,
        )

        assertEquals(2, result.waveformRefreshHz)
    }

    @Test
    fun enabledSettingsCanKeepIndividualVisualEffectsUnchanged() {
        val result = BatterySaverPolicy.evaluate(
            settings = BatterySaverSettings(
                enabled = true,
                reduceBlur = false,
                reduceFilmGrain = true,
            ),
            isAppForeground = true,
            requestedWaveformRefreshHz = 24,
        )

        assertEquals(false, result.reduceBlur)
        assertEquals(true, result.reduceFilmGrain)
        assertEquals(24, result.waveformRefreshHz)
    }
}
