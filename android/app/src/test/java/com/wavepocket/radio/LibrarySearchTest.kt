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
    fun initialSearchMatchesTrackTitleArtistAlbumAndFileNameInOriginalOrder() {
        val items = listOf(
            LocalTrack(id = "title", uri = "content://x/1", title = "살랑", artist = ""),
            LocalTrack(id = "artist", uri = "content://x/2", title = "Track", artist = "소리"),
            LocalTrack(id = "album", uri = "content://x/3", title = "Track", artist = "", album = "새 롬"),
            LocalTrack(id = "file", uri = "content://x/4", title = "", artist = "", fileName = "수리.flac"),
            LocalTrack(id = "other", uri = "content://x/5", title = "Morning", artist = "")
        )
        assertEquals(listOf("title", "artist", "album", "file"), filterTracksForSearch(items, "ㅅㄹ").map { it.id })
        assertEquals(listOf("title", "artist", "album", "file"), filterTracksForSearch(items, "ᄉ ᄅ").map { it.id })
    }

    @Test
    fun initialSearchWorksForStationsAndKeepsCombinedFilters() {
        val stations = listOf(
            Station(id = "kr", name = "살랑 라디오", url = "https://a", genre = "Jazz", country = "KR"),
            Station(id = "us", name = "소리 방송", url = "https://b", genre = "Jazz", country = "US"),
            Station(id = "other", name = "서울 뉴스", url = "https://c", genre = "News", country = "KR")
        )
        assertEquals(listOf("kr", "us"), filterStationsForSearch(stations, "ㅅㄹ").map { it.id })
        assertEquals(listOf("kr"), filterStations(stations, "ㅅㄹ", "jazz", "kr").map { it.id })
    }

    @Test
    fun normalAndMixedSearchKeepLiteralSemanticsAndOrder() {
        val stations = listOf(
            Station(id = "one", name = "Jazz 123", url = "https://a"),
            Station(id = "two", name = "jazz 123 live", url = "https://b"),
            Station(id = "three", name = "살랑 A", url = "https://c")
        )
        assertEquals(listOf("one", "two"), filterStationsForSearch(stations, "JAZZ 123").map { it.id })
        assertEquals(listOf("three"), filterStationsForSearch(stations, "살랑").map { it.id })
        assertTrue(filterStationsForSearch(stations, "ㅅa").isEmpty())
        assertTrue(filterStationsForSearch(stations, "ㄳ").isEmpty())
    }

    @Test
    fun initialSearchDistinguishesDoubleConsonantsAndHandlesNoMatch() {
        val stations = listOf(
            Station(id = "double", name = "까치", url = "https://a"),
            Station(id = "single", name = "가치", url = "https://b")
        )
        assertEquals(listOf("double"), filterStationsForSearch(stations, "ㄲㅊ").map { it.id })
        assertEquals(listOf("single"), filterStationsForSearch(stations, "ㄱㅊ").map { it.id })
        assertTrue(filterStationsForSearch(stations, "ㅁㅎ").isEmpty())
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
    fun stationGenreCountryFiltersCombineWithSearchAndIgnoreCase() {
        val stations = listOf(
            Station(id = "a", name = "Jazz One", url = "https://a", genre = "Jazz", country = "US"),
            Station(id = "b", name = "Jazz Two", url = "https://b", genre = "Jazz", country = "KR"),
            Station(id = "c", name = "Pop", url = "https://c", genre = "Pop", country = "US")
        )
        assertEquals("b", filterStations(stations, query = "jazz", genre = "JAZZ", country = "kr").single().id)
        assertEquals(listOf("a", "b"), filterStations(stations, genre = "Jazz").map { it.id })
        assertEquals(stations, filterStations(stations))
    }

    @Test
    fun stationThumbnailReferenceAllowsOnlyHttpsWithoutEmbeddedCredentials() {
        assertTrue(isSafeStationThumbnailReference(""))
        assertTrue(isSafeStationThumbnailReference(" https://images.example/radio.jpg "))
        assertFalse(isSafeStationThumbnailReference("http://images.example/radio.jpg"))
        assertFalse(isSafeStationThumbnailReference("content://provider/image/1"))
        assertFalse(isSafeStationThumbnailReference("https://user:pass@images.example/image.jpg"))
        assertFalse(isSafeStationThumbnailReference("not a url"))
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
