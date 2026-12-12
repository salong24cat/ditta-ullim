package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDataSnapshotRecoveryTest {
    private fun decode(snapshot: String): AppData? = when (snapshot) {
        "valid-primary" -> AppData(stations = listOf(Station(name = "현재", url = "https://radio.example/live")))
        "valid-backup" -> AppData(stations = listOf(Station(name = "백업", url = "https://radio.example/archive")))
        else -> null
    }

    @Test
    fun validPrimaryWinsAndDoesNotRequestRestore() {
        val result = resolveAppDataSnapshot("valid-primary", "valid-backup", ::decode)

        assertEquals("현재", result.data.stations.single().name)
        assertNull(result.snapshotToRestore)
        assertNull(result.corruptSnapshotToPreserve)
        assertFalse(result.restoredFromBackup)
    }

    @Test
    fun corruptPrimaryRestoresValidBackupAndPreservesOriginal() {
        val result = resolveAppDataSnapshot("broken-json", "valid-backup", ::decode)

        assertEquals("백업", result.data.stations.single().name)
        assertEquals("valid-backup", result.snapshotToRestore)
        assertEquals("broken-json", result.corruptSnapshotToPreserve)
        assertTrue(result.restoredFromBackup)
    }

    @Test
    fun corruptPrimaryWithoutBackupIsReturnedForPreservationInsteadOfSilentlyDiscarded() {
        val result = resolveAppDataSnapshot("broken-json", null, ::decode)

        assertTrue(result.data.stations.isEmpty())
        assertEquals("broken-json", result.corruptSnapshotToPreserve)
        assertNull(result.snapshotToRestore)
    }
}
