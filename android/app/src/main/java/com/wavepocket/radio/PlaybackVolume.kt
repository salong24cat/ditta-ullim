package com.wavepocket.radio

import kotlin.math.roundToInt

internal const val PLAYBACK_VOLUME_PREFS = "playback_preferences"
internal const val PLAYBACK_VOLUME_KEY = "output_volume"
internal const val DEFAULT_PLAYBACK_VOLUME = 0.35f

internal fun normalizedPlaybackVolume(value: Float?): Float =
    value?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_PLAYBACK_VOLUME

/**
 * Level of one step of the phone's music stream as a 0..1 fraction, so the in-app slider and the
 * hardware volume keys always show the same number.
 */
internal fun streamVolumeFraction(index: Int, maxIndex: Int): Float =
    if (maxIndex <= 0) 0f else (index.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)

/** Nearest step of the phone's music stream for a 0..1 slider value. */
internal fun streamVolumeIndex(value: Float?, maxIndex: Int): Int =
    if (maxIndex <= 0) 0 else (normalizedPlaybackVolume(value) * maxIndex).roundToInt().coerceIn(0, maxIndex)
