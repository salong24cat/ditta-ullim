package com.wavepocket.radio

internal fun schedulesForRestoration(schedules: List<ScheduledPlay>, nowMillis: Long): List<ScheduledPlay> =
    schedules.filter { it.atMillis > nowMillis }
