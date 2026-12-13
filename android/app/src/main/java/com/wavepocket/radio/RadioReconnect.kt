package com.wavepocket.radio

/** 1, 2, 4, 8, 16, 32, then at most 60 seconds. */
internal fun radioReconnectDelayMs(attempt: Int): Long =
    (1_000L shl attempt.coerceIn(0, 6)).coerceAtMost(60_000L)
