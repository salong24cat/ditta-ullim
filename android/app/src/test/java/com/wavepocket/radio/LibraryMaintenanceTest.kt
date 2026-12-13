package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryMaintenanceTest {
    @Test fun duplicateDetectionGroupsSameSourceButNotSameMetadata() {
        val a = track("file:///music/song.mp3", title = "Same")
        val b = track("file:///music/./song.mp3", title = "Different")
        val c = track("https://radio.example/song.mp3", title = "Same")
        val d = track("https://radio.example/song.mp3", title = "Another title")

        val groups = LibraryMaintenance.findDuplicateTracks(listOf(a, b, c, d))

        assertEquals(2, groups.size)
        assertEquals(setOf(a.id, b.id), groups.single { it.tracks.any { t -> t.id == a.id } }.tracks.map { it.id }.toSet())
        assertEquals(setOf(c.id, d.id), groups.single { it.tracks.any { t -> t.id == c.id } }.tracks.map { it.id }.toSet())
    }

    @Test fun emptyAndUnsupportedUrisAreNotDuplicates() {
        assertTrue(LibraryMaintenance.findDuplicateTracks(listOf(track(""), track(""), track("asset:foo"))).isEmpty())
    }

    @Test fun cleanupRemovesOnlySelectedLibraryEntriesAndPlaylistReferences() {
        val first = track("file:///music/a.mp3")
        val second = track("file:///music/b.mp3")
        val playlist = Playlist(name = "Mix", trackIds = listOf(first.id, second.id, first.id))
        val original = AppData(tracks = listOf(first, second), playlists = listOf(playlist))

        val result = LibraryMaintenance.removeLibraryEntries(original, setOf(first.id))

        assertEquals(listOf(second), result.tracks)
        assertEquals(listOf(second.id), result.playlists.single().trackIds)
        assertEquals(original.stations, result.stations)
        assertSame(original, LibraryMaintenance.removeLibraryEntries(original, emptySet()))
    }

    @Test fun knownRemoteSchemesAreIntentionallyNotProbed() {
        listOf("https://example.com/a.mp3", "ftp://server/a.mp3", "ftps://server/a.mp3", "rtsp://server/live")
            .forEach { raw ->
                assertEquals(TrackUriHealth.NETWORK_UNCHECKED, LibraryMaintenance.schemeHealth(raw.substringBefore(':')))
            }
    }

    private fun track(uri: String, title: String = "Track") = LocalTrack(uri = uri, title = title)
}
