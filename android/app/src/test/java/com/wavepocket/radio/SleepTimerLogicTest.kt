package com.wavepocket.radio

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerLogicTest {
    @Test
    fun timerDeadlineAndRemainingTimeRoundUpToWholeSeconds() {
        assertEquals(3_600_000L, sleepTimerDeadline(100_000L, 60) - 100_000L)
        assertEquals(60L, sleepTimerRemainingSeconds(160_000L, 100_001L))
        assertEquals(0L, sleepTimerRemainingSeconds(100_000L, 100_000L))
        assertEquals(0L, sleepTimerRemainingSeconds(0L, 10L))
    }

    @Test
    fun repeatModeCyclesOffOneAllOff() {
        assertEquals(Player.REPEAT_MODE_ONE, nextRepeatMode(Player.REPEAT_MODE_OFF))
        assertEquals(Player.REPEAT_MODE_ALL, nextRepeatMode(Player.REPEAT_MODE_ONE))
        assertEquals(Player.REPEAT_MODE_OFF, nextRepeatMode(Player.REPEAT_MODE_ALL))
    }
}
