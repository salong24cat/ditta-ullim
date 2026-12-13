package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryBrowseTreeTest {
    private val musicId = "music"
    private val prefix = "library-track:"

    @Test fun fileDirectoriesBecomeOpaqueBrowsableNodes() {
        val tracks = listOf(
            LocalTrack(id = "a", uri = "file:///storage/emulated/0/Music/Jazz/a.mp3", title = "A"),
            LocalTrack(id = "b", uri = "file:///storage/emulated/0/Music/Jazz/b.mp3", title = "B")
        )
        val folders = LibraryBrowseTree.children(tracks, musicId, musicId, prefix)
        assertEquals(1, folders.size)
        assertTrue(folders.single().isFolder)
        assertEquals("Jazz", folders.single().title)
        assertFalse(folders.single().id.contains("storage"))
        assertFalse(folders.single().id.contains("Music"))
        val files = LibraryBrowseTree.children(tracks, folders.single().id, musicId, prefix)
        assertEquals(listOf("library-track:a", "library-track:b"), files.map { it.id })
        assertEquals("Jazz", LibraryBrowseTree.nodeTitle(tracks, folders.single().id))
    }

    @Test fun contentUrisUseAlbumWithoutLeakingOpaqueUriSegments() {
        val tracks = listOf(
            LocalTrack(id = "1", uri = "content://provider/private/secret-path/1", title = "one", album = "Album X"),
            LocalTrack(id = "2", uri = "content://provider/private/secret-path/2", title = "two", album = "Album X")
        )
        val album = LibraryBrowseTree.children(tracks, musicId, musicId, prefix).single()
        assertEquals("Album X", album.title)
        assertFalse(album.id.contains("secret"))
        assertEquals(2, LibraryBrowseTree.children(tracks, album.id, musicId, prefix).size)
    }

    @Test fun idsAreStableAndTracksWithoutAlbumRemainAddressable() {
        val track = LocalTrack(id = "stable-id", uri = "https://example.test/music.mp3", title = "Song")
        val first = LibraryBrowseTree.children(listOf(track), musicId, musicId, prefix).single()
        val second = LibraryBrowseTree.children(listOf(track), musicId, musicId, prefix).single()
        assertEquals(first.id, second.id)
        assertEquals("library-track:stable-id", LibraryBrowseTree.children(listOf(track), first.id, musicId, prefix).single().id)
    }
}
