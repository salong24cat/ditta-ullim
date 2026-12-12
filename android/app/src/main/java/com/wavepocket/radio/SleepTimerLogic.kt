package com.wavepocket.radio

import androidx.media3.common.Player

internal const val SLEEP_TIMER_DEADLINE_KEY = "sleep_timer_deadline_ms"

internal fun sleepTimerDeadline(nowMillis: Long, durationMinutes: Int): Long =
    nowMillis + durationMinutes.coerceAtLeast(1).toLong() * 60_000L

internal fun sleepTimerRemainingSeconds(deadlineMillis: Long, nowMillis: Long): Long {
    if (deadlineMillis <= 0L) return 0L
    val remainingMillis = (deadlineMillis - nowMillis).coerceAtLeast(0L)
    return (remainingMillis + 999L) / 1_000L
}

internal fun nextRepeatMode(currentMode: Int): Int = when (currentMode) {
    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
    Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
    else -> Player.REPEAT_MODE_OFF
}
