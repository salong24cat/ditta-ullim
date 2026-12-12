package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    private val tracks = listOf(
        LocalTrack(id = "one", uri = "content://audio/one", title = "밤의 산책", artist = "가수 A", fileName = "night-walk.flac"),
        LocalTrack(id = "two", uri = "content://audio/two", title = "Morning", artist = "가수 B", fileName = "morning.mp3")
    )

    @Test
    fun trackSearchMatchesTitleArtistAndFileNameWithoutCaseSensitivity() {
        assertEquals("one", filterTracksForSearch(tracks, "밤의").single().id)
        assertEquals("one", filterTracksForSearch(tracks, "가수 a").single().id)
        assertEquals("one", filterTracksForSearch(tracks, "WALK.FLAC").single().id)
        assertEquals("two", filterTracksForSearch(tracks, "MORNING.MP3").single().id)
    }

    @Test
    fun blankSearchKeepsAllTracksAndUnknownQueryReturnsNoTracks() {
        assertEquals(tracks, filterTracksForSearch(tracks, "  "))
        assertTrue(filterTracksForSearch(tracks, "missing").isEmpty())
    }

    @Test
    fun stationSearchMatchesNameOnlyAndIgnoresCase() {
        val stations = listOf(
            Station(id = "jazz", name = "Seoul Jazz", url = "https://radio.example/jazz"),
            Station(id = "news", name = "도시 뉴스", url = "https://radio.example/news")
        )
        assertEquals("jazz", filterStationsForSearch(stations, "SEOUL").single().id)
        assertEquals("news", filterStationsForSearch(stations, "도시").single().id)
        assertTrue(filterStationsForSearch(stations, "not found").isEmpty())
    }

    @Test
    fun favoriteToggleChangesOnlyTheTargetTrackAndCanBeReversed() {
        val once = toggleTrackFavorite(tracks, "one")
        assertTrue(once.first().isFavorite)
        assertFalse(once.last().isFavorite)
        assertEquals(tracks, toggleTrackFavorite(once, "one"))
        assertEquals(tracks, toggleTrackFavorite(tracks, "missing"))
    }
}
