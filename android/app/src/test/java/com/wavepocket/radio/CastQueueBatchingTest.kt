package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CastQueueBatchingTest {
    @Test
    fun insertionsReconstructTheWholeQueueAroundTheSelectedTrack() {
        val itemCount = 37
        val selectedIndex = 18
        val batchSize = 7
        val initialCount = 7
        val batches = castQueueInsertionPlan(itemCount, selectedIndex, batchSize, initialCount)
        val reconstructed = (selectedIndex until selectedIndex + initialCount).toMutableList()

        batches.forEach { batch ->
            assertTrue(batch.itemIndices.size in 1..batchSize)
            assertTrue(batch.insertIndex in 0..reconstructed.size)
            reconstructed.addAll(batch.insertIndex, batch.itemIndices)
        }

        assertEquals((0 until itemCount).toList(), reconstructed)
        assertEquals(selectedIndex, reconstructed.indexOf(selectedIndex))
    }

    @Test
    fun edgeSelectionsAndSingleItemQueuesNeedNoSpecialLargeRequest() {
        assertTrue(castQueueInsertionPlan(0, 0).isEmpty())
        assertTrue(castQueueInsertionPlan(1, 0).isEmpty())
        assertEquals((0..24).toList(), reconstructStartingAt(0, 25))
        assertEquals((0..24).toList(), reconstructStartingAt(24, 25))
    }

    @Test
    fun onlyLargeRemoteCastTransfersUseTheChunkedQueuePath() {
        assertTrue(requiresChunkedCastQueueLoad(isRemoteCastPlayer = true, itemCount = CAST_QUEUE_BATCH_SIZE + 1))
        assertEquals(false, requiresChunkedCastQueueLoad(isRemoteCastPlayer = true, itemCount = CAST_QUEUE_BATCH_SIZE))
        assertEquals(false, requiresChunkedCastQueueLoad(isRemoteCastPlayer = false, itemCount = CAST_QUEUE_BATCH_SIZE + 1))
    }

    @Test
    fun castQueueBatchesPreserveOrderForEverySelectionInMediumQueues() {
        for (itemCount in 2..40) {
            for (selectedIndex in 0 until itemCount) {
                assertEquals((0 until itemCount).toList(), reconstructStartingAt(selectedIndex, itemCount))
            }
        }
    }

    @Test
    fun largeQueueWindowsPreserveAllItemsForDifferentStartingPositions() {
        val total = 1_003
        val batchSize = 10
        for (selected in listOf(0, 1, 9, 10, 501, 992, 1_001, 1_002)) {
            for (initialCount in listOf(1, 5, 10)) {
                val end = selected + minOf(initialCount, total - selected)
                val queue = (selected until end).toMutableList()
                val plan = castQueueInsertionPlan(total, selected, batchSize, initialCount)
                plan.forEach { batch ->
                    assertTrue(batch.itemIndices.size in 1..batchSize)
                    assertTrue(batch.insertIndex in 0..queue.size)
                    queue.addAll(batch.insertIndex, batch.itemIndices)
                }
                assertEquals((0 until total).toList(), queue)
                assertEquals(selected, queue.indexOf(selected))
            }
        }
    }

    private fun reconstructStartingAt(selectedIndex: Int, itemCount: Int): List<Int> {
        val queue = mutableListOf(selectedIndex)
        castQueueInsertionPlan(itemCount, selectedIndex).forEach { batch ->
            queue.addAll(batch.insertIndex, batch.itemIndices)
        }
        return queue
    }
}
