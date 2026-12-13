package com.wavepocket.radio

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RecurringRecordingTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun sameDayFutureIsSelectedButSameDayPastMovesToNextWeek() {
        val recording = recording(days = setOf(Calendar.MONDAY), hour = 10, minute = 30)
        val monday = Instant.parse("2024-01-08T08:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2024-01-08T10:30:00Z").toEpochMilli(), recording.nextOccurrence(monday, utc))

        val afterStart = Instant.parse("2024-01-08T10:30:00Z").toEpochMilli()
        assertEquals(Instant.parse("2024-01-15T10:30:00Z").toEpochMilli(), recording.nextOccurrence(afterStart, utc))
    }

    @Test
    fun rollsToNearestSelectedDayAcrossWeekBoundary() {
        val recording = recording(days = setOf(Calendar.MONDAY), hour = 6, minute = 15)
        val sunday = Instant.parse("2024-01-14T23:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2024-01-15T06:15:00Z").toEpochMilli(), recording.nextOccurrence(sunday, utc))
    }

    @Test
    fun endTimeAddsElapsedConfiguredDuration() {
        val recording = recording(duration = 95)
        assertEquals(5_705_000L, recording.endTime(5_000L))
    }

    @Test
    fun rejectsInvalidDaysTimesDurationAndBlankStation() {
        assertThrows(IllegalArgumentException::class.java) { recording(days = emptySet()) }
        assertThrows(IllegalArgumentException::class.java) { recording(days = setOf(0)) }
        assertThrows(IllegalArgumentException::class.java) { recording(hour = 24) }
        assertThrows(IllegalArgumentException::class.java) { recording(minute = 60) }
        assertThrows(IllegalArgumentException::class.java) { recording(duration = 0) }
        assertThrows(IllegalArgumentException::class.java) { recording(duration = 1_441) }
        assertThrows(IllegalArgumentException::class.java) { recording(stationId = " ") }
    }

    @Test
    fun daylightSavingGapShiftsForwardByGapLength() {
        val zone = TimeZone.getTimeZone("America/New_York")
        val recording = recording(days = setOf(Calendar.SUNDAY), hour = 2, minute = 30)
        val beforeGapOccurrence = Instant.parse("2024-03-10T05:00:00Z").toEpochMilli()
        val actual = Instant.ofEpochMilli(recording.nextOccurrence(beforeGapOccurrence, zone))
        assertEquals(Instant.parse("2024-03-10T07:30:00Z"), actual)
        assertEquals(LocalDateTime.parse("2024-03-10T03:30:00"), actual.atZone(zone.toZoneId()).toLocalDateTime())
    }

    @Test
    fun daylightSavingOverlapChoosesEarlierOccurrence() {
        val zone = TimeZone.getTimeZone("America/New_York")
        val recording = recording(days = setOf(Calendar.SUNDAY), hour = 1, minute = 30)
        val beforeOverlap = Instant.parse("2024-11-03T04:00:00Z").toEpochMilli()
        val actual = recording.nextOccurrence(beforeOverlap, zone)
        assertEquals(Instant.parse("2024-11-03T05:30:00Z").toEpochMilli(), actual)

        // Once that first repeated wall-clock time has passed, the next recurrence is next week.
        assertEquals(
            Instant.parse("2024-11-10T06:30:00Z").toEpochMilli(),
            recording.nextOccurrence(Instant.parse("2024-11-03T05:30:00Z").toEpochMilli(), zone)
        )
    }

    private fun recording(
        days: Set<Int> = setOf(Calendar.MONDAY),
        hour: Int = 10,
        minute: Int = 0,
        duration: Int = 60,
        stationId: String = "station-1"
    ) = RecurringRecording(
        stationId = stationId,
        stationName = "Test Station",
        daysOfWeek = days,
        startHour = hour,
        startMinute = minute,
        durationMinutes = duration,
        stopAfterCompletion = true
    )
}
