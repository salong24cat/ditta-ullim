package com.wavepocket.radio

import java.time.LocalDate

internal fun playStreakForDisplay(lastPlaybackDay: String?, savedDays: Int, today: LocalDate): Int {
    val lastDay = lastPlaybackDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return 0
    return if (lastDay == today || lastDay == today.minusDays(1)) savedDays.coerceAtLeast(0) else 0
}

internal fun nextPlayStreak(lastPlaybackDay: String?, savedDays: Int, today: LocalDate): Int {
    val lastDay = lastPlaybackDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    return when {
        lastDay == today -> savedDays.coerceAtLeast(0)
        lastDay == today.minusDays(1) -> savedDays.coerceAtLeast(0) + 1
        else -> 1
    }
}
