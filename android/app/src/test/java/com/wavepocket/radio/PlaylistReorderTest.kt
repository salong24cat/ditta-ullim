package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistReorderTest {
    @Test
    fun movesForwardAndPreservesOtherPlaylists() {
        val first = Playlist(id = "target", name = "Favorites", trackIds = listOf("a", "b", "c", "d"))
        val other = Playlist(id = "other", name = "Other", trackIds = listOf("x", "y"))

        val result = reorderPlaylistSafely(listOf(first, other), "target", first.trackIds, 0, 2)

        assertEquals(listOf("b", "c", "a", "d"), result?.first()?.trackIds)
        assertEquals(other, result?.get(1))
        assertEquals(listOf("a", "b", "c", "d"), first.trackIds)
    }

    @Test
    fun movesBackwardAndPreservesAllPlaylistFields() {
        val target = Playlist(id = "target", name = "Named playlist", trackIds = listOf("a", "b", "c"))
        val input = listOf(Playlist(id = "other", name = "Keep", trackIds = listOf("z")), target)

        val result = reorderPlaylistSafely(input, "target", target.trackIds, 2, 0)

        assertEquals(listOf("c", "a", "b"), result?.get(1)?.trackIds)
        assertEquals(target.copy(trackIds = listOf("c", "a", "b")), result?.get(1))
        assertEquals(input[0], result?.get(0))
        assertEquals(listOf("a", "b", "c"), target.trackIds)
    }

    @Test
    fun retainsDuplicateAndMissingTrackIds() {
        val target = Playlist(id = "target", name = "Mixed", trackIds = listOf("dup", "missing", "dup"))

        val result = reorderPlaylistSafely(listOf(target), "target", target.trackIds, 0, 1)

        assertEquals(listOf("missing", "dup", "dup"), result?.single()?.trackIds)
    }

    @Test
    fun staleSnapshotReturnsNull() {
        val target = Playlist(id = "target", name = "Current", trackIds = listOf("new"))
        assertNull(reorderPlaylistSafely(listOf(target), "target", listOf("old"), 0, 0))
    }

    @Test
    fun invalidRangesAndSameIndexReturnNull() {
        val target = Playlist(id = "target", name = "List", trackIds = listOf("a", "b"))
        val ids = target.trackIds

        assertNull(reorderPlaylistSafely(listOf(target), "target", ids, -1, 0))
        assertNull(reorderPlaylistSafely(listOf(target), "target", ids, 0, 2))
        assertNull(reorderPlaylistSafely(listOf(target), "target", ids, 2, 0))
        assertNull(reorderPlaylistSafely(listOf(target), "target", ids, 0, 0))
    }

    @Test
    fun missingOrAmbiguousPlaylistIdReturnsNull() {
        val target = Playlist(id = "target", name = "List", trackIds = listOf("a", "b"))
        val duplicate = Playlist(id = "target", name = "Duplicate", trackIds = listOf("x", "y"))

        assertNull(reorderPlaylistSafely(listOf(target), "unknown", target.trackIds, 0, 1))
        assertNull(reorderPlaylistSafely(listOf(target, duplicate), "target", target.trackIds, 0, 1))
    }
}
