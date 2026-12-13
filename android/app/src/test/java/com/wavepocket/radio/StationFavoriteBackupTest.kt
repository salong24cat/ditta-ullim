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

    @Test fun stationMetadataIsPreservedInBackupRoundTrip() {
        val station = Station(id = "station-meta", name = "Jazz", url = "https://radio.example/live", permissionConfirmed = true,
            genre = "Jazz", country = "KR", thumbnailUri = "https://images.example/radio.jpg")
        val backup = AppBackup(AppData(stations = listOf(station)), null, emptyMap(), 0L)
        val restored = requireNotNull(parseBackupJson(buildBackupJson(backup))).data.stations.single()
        assertTrue(restored.permissionConfirmed)
        org.junit.Assert.assertEquals("Jazz", restored.genre)
        org.junit.Assert.assertEquals("KR", restored.country)
        org.junit.Assert.assertEquals("https://images.example/radio.jpg", restored.thumbnailUri)
    }

    @Test fun olderStationBackupsDefaultMetadataToEmptyWithoutGrantingPlaybackPermission() {
        val raw = """{"app":"$BACKUP_APP_MARKER","schemaVersion":1,"data":{"stations":[{"id":"old","name":"Old","url":"https://example.test/"}]}}"""
        val restored = requireNotNull(parseBackupJson(raw)).data.stations.single()
        assertFalse(restored.permissionConfirmed)
        org.junit.Assert.assertEquals("", restored.genre)
        org.junit.Assert.assertEquals("", restored.country)
        org.junit.Assert.assertEquals("", restored.thumbnailUri)
    }
}
