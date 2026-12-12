package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleRecoveryTest {
    @Test
    fun restoresOnlySchedulesStillInTheFuture() {
        val schedules = listOf(
            ScheduledPlay(stationId = "a", stationName = "지난 예약", atMillis = 99_999L),
            ScheduledPlay(stationId = "b", stationName = "지금", atMillis = 100_000L),
            ScheduledPlay(stationId = "c", stationName = "다음 예약", atMillis = 100_001L)
        )

        assertEquals(listOf("다음 예약"), schedulesForRestoration(schedules, 100_000L).map { it.stationName })
    }
}
