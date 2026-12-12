package com.wavepocket.radio

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayStreakTest {
    private val today = LocalDate.parse("2026-12-12")

    @Test
    fun startsAtOneForFirstListeningDay() {
        assertEquals(1, nextPlayStreak(null, 0, today))
    }

    @Test
    fun incrementsAfterListeningOnConsecutiveDays() {
        assertEquals(5, nextPlayStreak("2026-12-11", 4, today))
    }

    @Test
    fun doesNotIncrementTwiceOnTheSameDay() {
        assertEquals(4, nextPlayStreak("2026-12-12", 4, today))
    }

    @Test
    fun resetsAfterMissingADayAndHidesExpiredDisplayStreak() {
        assertEquals(1, nextPlayStreak("2026-12-10", 9, today))
        assertEquals(0, playStreakForDisplay("2026-12-10", 9, today))
    }

    @Test
    fun showsCurrentOrYesterdayStreakUntilItExpires() {
        assertEquals(3, playStreakForDisplay("2026-12-11", 3, today))
        assertEquals(3, playStreakForDisplay("2026-12-12", 3, today))
    }
}
