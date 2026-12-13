package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramBatchImportQueueTest {
    @Test fun queueRoundTripsAllRequiredTelegramIdentifiersAndMetadata() {
        val expected = listOf(
            TelegramAudioItem(1234L, 98, "track.flac", "Track", "Artist", 1700000000, "audio/flac"),
            TelegramAudioItem(5678L, 7, "voice.m4a", "Voice", "", 1700000001, "audio/mp4")
        )
        assertEquals(expected, TelegramBatchImportQueue.decode(TelegramBatchImportQueue.encode(expected)))
    }

    @Test fun malformedOrMissingQueueIsSafeToRestore() {
        assertTrue(TelegramBatchImportQueue.decode(null).isEmpty())
        assertTrue(TelegramBatchImportQueue.decode("not-json").isEmpty())
        assertTrue(TelegramBatchImportQueue.decode("[]").isEmpty())
    }

    @Test fun appendingAndRetryingBatchesDoesNotDuplicateMessages() {
        val first = TelegramAudioItem(1L, 10, "a.mp3", "A", "", 0, "audio/mpeg")
        val second = TelegramAudioItem(2L, 20, "b.mp3", "B", "", 0, "audio/mpeg")
        assertEquals(listOf(first, second), TelegramBatchImportQueue.merge(listOf(first), listOf(first, second)))
    }

    @Test fun completedCheckpointIsBasedOnStableMessageIdsNotQueuePosition() {
        val items = listOf(
            TelegramAudioItem(11L, 1, "a.mp3", "A", "", 0, "audio/mpeg"),
            TelegramAudioItem(22L, 2, "b.mp3", "B", "", 0, "audio/mpeg"),
            TelegramAudioItem(33L, 3, "c.mp3", "C", "", 0, "audio/mpeg")
        )
        assertEquals(2, TelegramBatchImportQueue.completedCount(items, setOf(11L, 33L)))
    }
}
