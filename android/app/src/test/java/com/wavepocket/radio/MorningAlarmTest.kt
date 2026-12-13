package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorningAlarmTest {
    @Test fun legacyAlarmDefaultsRemainSane() {
        val legacy = MorningAlarm(atMillis = 50_000L, source = MorningAlarmSource.RADIO, sourceId = "station", sourceName = "News")
        assertEquals(30, legacy.fadeInSeconds)
        assertTrue(legacy.enabled)
        assertEquals(MorningAlarmSource.RADIO, legacy.source)
    }

    @Test fun restorationDropsExpiredDisabledAndMalformedAlarmsOnly() {
        val good = MorningAlarm(id = "ok", atMillis = 101L, source = MorningAlarmSource.PLAYLIST,
            sourceId = "playlist", sourceName = "Morning", fadeInSeconds = 60)
        val expired = good.copy(id = "old", atMillis = 99L)
        val disabled = good.copy(id = "disabled", enabled = false)
        val malformed = good.copy(id = "bad", fadeInSeconds = 121)
        assertEquals(listOf(good), restorableMorningAlarms(listOf(good, expired, disabled, malformed), 100L))
        assertFalse(validMorningAlarm(expired, 100L))
    }

    @Test fun occurrenceMovesToTomorrowWhenTimeHasPassed() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 2, 8, 0, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expected = java.util.Calendar.getInstance().apply {
            timeInMillis = now; add(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 7)
            set(java.util.Calendar.MINUTE, 30); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, nextMorningAlarmOccurrence(7, 30, now))
    }
}
