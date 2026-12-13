package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySupportTest {
    @Test
    fun addsSelectedTracksOnlyOncePerPlaylistAndAllowsOtherPlaylists() {
        val first = Playlist(id = "first", name = "아침", trackIds = listOf("existing", "same"))
        val second = Playlist(id = "second", name = "저녁", trackIds = listOf("other"))
        val untouched = Playlist(id = "third", name = "집중", trackIds = emptyList())

        val result = addTracksToPlaylists(
            playlists = listOf(first, second, untouched),
            trackIds = listOf("same", "new", "new", "", "other"),
            playlistIds = setOf("first", "second")
        )

        assertEquals(listOf("existing", "same", "new", "other"), result[0].trackIds)
        assertEquals(listOf("other", "same", "new"), result[1].trackIds)
        assertEquals(untouched, result[2])
    }

    @Test
    fun groupsTracksByAlbumAndArtistWithoutCaseSensitiveDuplicates() {
        val tracks = listOf(
            LocalTrack(id = "2", uri = "file:///2", title = "Track B", artist = "Example", album = "ALBUM"),
            LocalTrack(id = "1", uri = "file:///1", title = "Track A", artist = "example", album = "Album"),
            LocalTrack(id = "3", uri = "file:///3", title = "Solo", artist = "Solo Artist")
        )

        val albums = groupTracksByAlbum(tracks)

        assertEquals(2, albums.size)
        val sharedAlbum = albums.first { it.title.equals("album", ignoreCase = true) }
        assertEquals(2, sharedAlbum.tracks.size)
        assertEquals(listOf("Track A", "Track B"), sharedAlbum.tracks.map { it.title })
        assertEquals("Solo", albums.first { it.title == "Solo" }.tracks.single().title)
    }

    @Test
    fun missingArtistUsesStableFallbackLabel() {
        val album = groupTracksByAlbum(
            listOf(LocalTrack(id = "1", uri = "file:///1", title = "Track", artist = " ", album = "Record"))
        ).single()
        assertEquals("알 수 없는 아티스트", album.artist)
        assertTrue(album.key.contains("record"))
    }
}
