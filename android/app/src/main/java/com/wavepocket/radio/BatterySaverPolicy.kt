package com.wavepocket.radio

/** User-controlled preferences for reducing nonessential visual work.
 *
 * This is a policy input only: it does not control audio decoding, playback quality,
 * or user-requested audio features (for example, equalizer or ambient audio effects).
 */
data class BatterySaverSettings(
    val enabled: Boolean = false,
    val reduceBlur: Boolean = true,
    val reduceFilmGrain: Boolean = true,
    /** Maximum waveform refresh rate to use while enabled and in the background. */
    val backgroundWaveformRefreshCapHz: Int = 5,
) {
    init {
        require(backgroundWaveformRefreshCapHz > 0) {
            "backgroundWaveformRefreshCapHz must be positive"
        }
    }
}

/** Visual-work policy output. [waveformRefreshHz] is always a positive rate. */
data class BatterySaverVisualPolicy(
    val reduceBlur: Boolean,
    val reduceFilmGrain: Boolean,
    val waveformRefreshHz: Int,
    val captureWaveform: Boolean = true,
)

/**
 * Deterministically decides whether nonessential visual work should be reduced.
 * Audio behavior is intentionally outside this policy and is never changed here.
 */
object BatterySaverPolicy {
    fun evaluate(
        settings: BatterySaverSettings,
        isAppForeground: Boolean,
        requestedWaveformRefreshHz: Int,
    ): BatterySaverVisualPolicy {
        require(requestedWaveformRefreshHz > 0) {
            "requestedWaveformRefreshHz must be positive"
        }

        if (!settings.enabled) {
            return BatterySaverVisualPolicy(
                reduceBlur = false,
                reduceFilmGrain = false,
                waveformRefreshHz = requestedWaveformRefreshHz,
            )
        }

        return BatterySaverVisualPolicy(
            reduceBlur = settings.reduceBlur,
            reduceFilmGrain = settings.reduceFilmGrain,
            waveformRefreshHz = if (isAppForeground) {
                requestedWaveformRefreshHz
            } else {
                minOf(requestedWaveformRefreshHz, settings.backgroundWaveformRefreshCapHz)
            },
            captureWaveform = isAppForeground,
        )
    }
}
