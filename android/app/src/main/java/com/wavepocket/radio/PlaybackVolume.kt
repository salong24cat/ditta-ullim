package com.wavepocket.radio

internal const val PLAYBACK_VOLUME_PREFS = "playback_preferences"
internal const val PLAYBACK_VOLUME_KEY = "output_volume"
internal const val DEFAULT_PLAYBACK_VOLUME = 0.35f

internal fun normalizedPlaybackVolume(value: Float?): Float =
    value?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_PLAYBACK_VOLUME
