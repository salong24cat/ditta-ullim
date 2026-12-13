package com.wavepocket.radio

import kotlin.math.roundToInt

internal const val PLAYBACK_VOLUME_PREFS = "playback_preferences"
internal const val PLAYBACK_VOLUME_KEY = "output_volume"
internal const val DEFAULT_PLAYBACK_VOLUME = 0.35f

internal fun normalizedPlaybackVolume(value: Float?): Float =
    value?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_PLAYBACK_VOLUME

internal fun normalizedVolumeFromDevice(deviceVolume: Int, minVolume: Int, maxVolume: Int, muted: Boolean = false): Float? {
    if (maxVolume <= minVolume) return null
    if (muted) return 0f
    return ((deviceVolume - minVolume).toFloat() / (maxVolume - minVolume)).coerceIn(0f, 1f)
}

internal fun deviceVolumeFromNormalized(volume: Float, minVolume: Int, maxVolume: Int): Int? {
    if (maxVolume <= minVolume) return null
    val fraction = normalizedPlaybackVolume(volume)
    return minVolume + (fraction * (maxVolume - minVolume)).roundToInt()
}

internal fun normalizedSystemMusicVolume(currentVolume: Int, maxVolume: Int): Float? =
    normalizedVolumeFromDevice(currentVolume, minVolume = 0, maxVolume = maxVolume)

internal fun systemMusicVolumeFromNormalized(volume: Float, maxVolume: Int): Int? =
    deviceVolumeFromNormalized(volume, minVolume = 0, maxVolume = maxVolume)
