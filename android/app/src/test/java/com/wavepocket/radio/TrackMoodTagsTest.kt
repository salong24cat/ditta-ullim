package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMoodTagsTest {
    @Test
    fun normalizeMoodTag_trimsAndCollapsesWhitespace() {
        assertEquals("late night", normalizeMoodTag("  late   night \n"))
    }

    @Test
    fun moodTracks_matchesCaseInsensitivelyAndKeepsFirstTrackOccurrence() {
        val rows = listOf(
            TrackMoodTag("a", "A", "Chill"),
            TrackMoodTag("b", "B", "CHILL"),
            TrackMoodTag("a", "A updated", " chill "),
            TrackMoodTag("c", "C", "Focus")
        )
        assertEquals(listOf("a", "b"), moodTracks(rows, " chill ").map { it.trackId })
        assertTrue(moodTracks(rows, " ").isEmpty())
    }

    @Test
    fun storeRejectsBlankAssignmentsAndDoesNotDuplicateEquivalentTag() {
        val store = InMemoryMoodTagStore()
        assertFalse(store.add("song", "Title", "  "))
        assertTrue(store.add("song", "Title", "Calm"))
        assertTrue(store.add("song", "Updated title", " calm "))
        assertEquals(listOf("calm"), store.tagsForTrack("song").map(String::lowercase))
        assertEquals(1, store.all().size)
    }

    @Test
    fun removingOneTrackTagLeavesOtherTracksAndTagsIntact() {
        val store = InMemoryMoodTagStore()
        store.add("a", "A", "Calm")
        store.add("a", "A", "Focus")
        store.add("b", "B", "Calm")
        store.remove("a", "CALM")
        assertEquals(listOf("Focus"), store.tagsForTrack("a"))
        assertEquals(listOf("b"), store.tracksForTag("calm").map { it.trackId })
    }

    /** Exercises the same pure collection behavior without Android Context/Robolectric. */
    private class InMemoryMoodTagStore {
        private val rows = mutableListOf<TrackMoodTag>()
        fun all() = rows.toList()
        fun add(trackId: String, title: String, tag: String): Boolean {
            val clean = normalizeMoodTag(tag)
            if (trackId.isBlank() || clean.isBlank()) return false
            val key = clean.lowercase()
            val index = rows.indexOfFirst { it.trackId == trackId && it.tag.lowercase() == key }
            val row = TrackMoodTag(trackId, title, clean)
            if (index >= 0) rows[index] = row else rows.add(row)
            return true
        }
        fun tagsForTrack(trackId: String) = rows.filter { it.trackId == trackId }.map { it.tag }.distinctBy { it.lowercase() }
        fun tracksForTag(tag: String) = moodTracks(rows, tag)
        fun remove(trackId: String, tag: String) {
            rows.removeAll { it.trackId == trackId && it.tag.equals(tag.trim(), ignoreCase = true) }
        }
    }
}
