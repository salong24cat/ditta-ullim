package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduledPlaybackFadeTest {
    @Test
    fun fadeStartsSilentAndEndsAtFullVolume() {
        assertEquals(0f, scheduledAlarmFadeVolume(0, 32), 0f)
        assertEquals(1f, scheduledAlarmFadeVolume(32, 32), 0f)
    }

    @Test
    fun fadeProgressIsMonotonicAndClamped() {
        val values = (0..32).map { scheduledAlarmFadeVolume(it, 32) }
        assertTrue(values.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(0f, scheduledAlarmFadeVolume(-10, 32), 0f)
        assertEquals(1f, scheduledAlarmFadeVolume(50, 32), 0f)
        assertEquals(1f, scheduledAlarmFadeVolume(1, 0), 0f)
    }

    @Test
    fun fadeSettingSurvivesBackupAndOldBackupsRemainImmediate() {
        val schedule = ScheduledPlay(stationId = "one", stationName = "Radio", atMillis = 123L, fadeInSeconds = 30)
        val backup = AppBackup(data = AppData(schedules = listOf(schedule)), equalizer = null, settings = emptyMap(), exportedAtMs = 0L)
        assertEquals(30, requireNotNull(parseBackupJson(buildBackupJson(backup))).data.schedules.single().fadeInSeconds)
        val legacy = """{"app":"$BACKUP_APP_MARKER","schemaVersion":1,"data":{"schedules":[{"stationId":"one","stationName":"Radio","atMillis":123}]}}"""
        assertEquals(0, requireNotNull(parseBackupJson(legacy)).data.schedules.single().fadeInSeconds)
    }

    @Test
    fun transitionFadeTwelveSecondsSurvivesBackup() {
        val backup = AppBackup(data = AppData(fadeSeconds = 12), equalizer = null, settings = emptyMap(), exportedAtMs = 0L)
        assertEquals(12, requireNotNull(parseBackupJson(buildBackupJson(backup))).data.fadeSeconds)
    }
}
