package com.wavepocket.radio

import java.util.Locale

internal val PLAYBACK_SPEED_OPTIONS: List<Float> = listOf(0.8f, 1.0f, 1.25f, 1.5f)
internal const val PLAYBACK_TOOL_PREFS = "playback_tools"
internal const val PLAYBACK_SPEED_KEY = "playback_speed"
internal const val MIN_AB_REPEAT_MS = 1_000L

/** Snaps any stored value to the closest of the four supported speeds. */
internal fun normalizedPlaybackSpeed(value: Float?): Float {
    val speed = value?.takeIf { it.isFinite() } ?: 1f
    return PLAYBACK_SPEED_OPTIONS.minByOrNull { kotlin.math.abs(it - speed) } ?: 1f
}

internal fun nextPlaybackSpeed(current: Float): Float {
    val index = PLAYBACK_SPEED_OPTIONS.indexOf(normalizedPlaybackSpeed(current))
    return PLAYBACK_SPEED_OPTIONS[(index + 1) % PLAYBACK_SPEED_OPTIONS.size]
}

internal fun formatPlaybackSpeed(speed: Float): String {
    val formatted = String.format(Locale.US, "%.2f", normalizedPlaybackSpeed(speed))
    val trimmed = when {
        formatted.endsWith("0") -> formatted.dropLast(1)
        else -> formatted
    }
    return when {
        trimmed.endsWith(".0") -> trimmed.dropLast(2) + "×"
        else -> trimmed + "×"
    }
}

/** A-B repeat range inside the current media item. */
internal data class AbRepeatRange(val startMs: Long, val endMs: Long) {
    val isValid: Boolean get() = endMs - startMs >= MIN_AB_REPEAT_MS
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/** Where the player should jump when it runs past B, or null while outside the loop. */
internal fun abRepeatSeekTarget(positionMs: Long, range: AbRepeatRange?): Long? {
    if (range == null || !range.isValid) return null
    return if (positionMs >= range.endMs) range.startMs else null
}

internal fun abRepeatFromAnchor(anchorMs: Long, positionMs: Long): AbRepeatRange? {
    val start = minOf(anchorMs, positionMs).coerceAtLeast(0L)
    val end = maxOf(anchorMs, positionMs).coerceAtLeast(0L)
    val range = AbRepeatRange(start, end)
    return if (range.isValid) range else null
}

internal fun formatAbRepeatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L).toInt()
    return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}

internal fun describeAbRepeat(range: AbRepeatRange?): String {
    if (range == null) return "A-B"
    return formatAbRepeatTime(range.startMs) + "–" + formatAbRepeatTime(range.endMs)
}
