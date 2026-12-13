package com.wavepocket.radio

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure recurring-recording configuration and time calculation.
 *
 * A nonexistent local time during a daylight-saving gap is shifted forward by the
 * length of the gap. During an overlap, the earlier occurrence (the earlier offset
 * in java.time's valid-offset list) is selected. Duration is elapsed time.
 */
data class RecurringRecording(
    val stationId: String,
    val stationName: String,
    val daysOfWeek: Set<Int>,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int,
    val stopAfterCompletion: Boolean
) {
    init {
        require(stationId.isNotBlank()) { "stationId must not be blank" }
        require(stationName.isNotBlank()) { "stationName must not be blank" }
        require(daysOfWeek.isNotEmpty()) { "At least one day of week must be selected" }
        require(daysOfWeek.all { it in Calendar.SUNDAY..Calendar.SATURDAY }) {
            "Days must use java.util.Calendar day-of-week constants"
        }
        require(startHour in 0..23) { "startHour must be between 0 and 23" }
        require(startMinute in 0..59) { "startMinute must be between 0 and 59" }
        require(durationMinutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES) {
            "durationMinutes must be between $MIN_DURATION_MINUTES and $MAX_DURATION_MINUTES"
        }
    }

    /** Returns the next selected local start strictly later than [afterMillis]. */
    fun nextOccurrence(afterMillis: Long, timezone: TimeZone): Long {
        val zone = timezone.toZoneId()
        val after = Instant.ofEpochMilli(afterMillis)
        val localToday = after.atZone(zone).toLocalDate()

        // A selected weekday occurs within the next seven local dates. Looking at
        // eight dates also safely covers a shifted gap time crossing midnight.
        for (offset in 0..7) {
            val date = localToday.plusDays(offset.toLong())
            if (date.dayOfWeek.valueToCalendarDay() !in daysOfWeek) continue

            val requested = LocalDateTime.of(date, LocalTime.of(startHour, startMinute))
            val occurrence = resolveLocalDateTime(requested, zone).toInstant()
            if (occurrence.isAfter(after)) return occurrence.toEpochMilli()
        }
        error("Unable to find next recurrence")
    }

    /** Adds the configured elapsed recording duration to a start timestamp. */
    fun endTime(startMillis: Long): Long =
        Math.addExact(startMillis, durationMinutes.toLong() * MILLIS_PER_MINUTE)

    private fun resolveLocalDateTime(local: LocalDateTime, zone: ZoneId): java.time.ZonedDateTime {
        val rules = zone.rules
        val offsets = rules.getValidOffsets(local)
        return when {
            offsets.size == 1 -> local.atOffset(offsets[0]).atZoneSameInstant(zone)
            offsets.size >= 2 -> local.atOffset(offsets[0]).atZoneSameInstant(zone)
            else -> {
                val transition = rules.getTransition(local)
                    ?: throw IllegalStateException("Missing timezone transition for local time $local")
                val shifted = local.plusSeconds(transition.duration.seconds)
                shifted.atOffset(transition.offsetAfter).atZoneSameInstant(zone)
            }
        }
    }

    private fun java.time.DayOfWeek.valueToCalendarDay(): Int = when (this) {
        java.time.DayOfWeek.SUNDAY -> Calendar.SUNDAY
        java.time.DayOfWeek.MONDAY -> Calendar.MONDAY
        java.time.DayOfWeek.TUESDAY -> Calendar.TUESDAY
        java.time.DayOfWeek.WEDNESDAY -> Calendar.WEDNESDAY
        java.time.DayOfWeek.THURSDAY -> Calendar.THURSDAY
        java.time.DayOfWeek.FRIDAY -> Calendar.FRIDAY
        java.time.DayOfWeek.SATURDAY -> Calendar.SATURDAY
    }

    companion object {
        const val MIN_DURATION_MINUTES = 1
        // Android 15 limits dataSync foreground services to six hours per 24-hour window.
        const val MAX_DURATION_MINUTES = 6 * 60
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
