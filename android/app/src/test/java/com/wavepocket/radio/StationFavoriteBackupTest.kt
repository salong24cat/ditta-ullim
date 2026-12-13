package com.wavepocket.radio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationFavoriteBackupTest {
    @Test fun favoriteIsPreservedInBackupRoundTrip() {
        val station = Station(id = "station-1", name = "Test radio", url = "https://example.test/live", permissionConfirmed = true, isFavorite = true)
        val raw = buildBackupJson(AppBackup(data = AppData(stations = listOf(station)), equalizer = null, settings = emptyMap(), exportedAtMs = 0L))
        val restored = requireNotNull(parseBackupJson(raw)).data.stations.single()
        assertTrue(restored.isFavorite)
        assertTrue(restored.permissionConfirmed)
    }

    @Test fun olderBackupsDefaultFavoriteToFalse() {
        val raw = """{"app":"$BACKUP_APP_MARKER","schemaVersion":1,"data":{"stations":[{"id":"old","name":"Old","url":"https://example.test/"}]}}"""
        assertFalse(requireNotNull(parseBackupJson(raw)).data.stations.single().isFavorite)
    }
}
