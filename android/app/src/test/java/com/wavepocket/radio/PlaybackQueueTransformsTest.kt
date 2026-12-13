package com.wavepocket.radio

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackQueueTransformsTest {
    @Test
    fun addNextInsertsInRequestedOrderImmediatelyAfterCurrent() {
        assertEquals(
            listOf("a", "x", "y", "b", "c"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c"), 0, listOf("x", "y"))
        )
    }

    @Test
    fun addNextMovesQueuedItemsInsteadOfDuplicatingAndDeduplicatesRequest() {
        assertEquals(
            listOf("a", "c", "b", "x", "d"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c", "d"), 0, listOf("c", "b", "c", "x"))
        )
    }

    @Test
    fun addNextHandlesCurrentItemAmongMovedItemsAndInvalidCurrentIndex() {
        assertEquals(
            listOf("a", "b", "c", "d"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c", "d"), 1, listOf("b", "c"))
        )
        assertEquals(
            listOf("x", "a", "b"),
            PlaybackQueueTransforms.addNext(listOf("a", "b"), -1, listOf("x"))
        )
    }

    @Test
    fun addNextNeverMovesCurrentItemAndKeepsAlreadyNextItemInPlace() {
        assertEquals(
            listOf("a", "b", "d", "c", "e"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c", "d", "e"), 1, listOf("b", "d"))
        )
        assertEquals(
            listOf("a", "b", "c", "d"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c", "d"), 1, listOf("c"))
        )
    }

    @Test
    fun addNextMovesQueuedItemsFromBothSidesOfCurrentWithoutMovingCurrent() {
        assertEquals(
            listOf("b", "c", "a", "e", "d"),
            PlaybackQueueTransforms.addNext(listOf("a", "b", "c", "d", "e"), 2, listOf("a", "e"))
        )
    }

    @Test
    fun addNextEmptyRequestReturnsUnchangedQueueCopy() {
        assertEquals(listOf("a", "b"), PlaybackQueueTransforms.addNext(listOf("a", "b"), 0, emptyList()))
    }

    @Test
    fun reorderUsesFinalDestinationIndexForBothDirections() {
        val queue = listOf("a", "b", "c", "d")
        assertEquals(listOf("c", "a", "b", "d"), PlaybackQueueTransforms.reorder(queue, 2, 0))
        assertEquals(listOf("a", "c", "d", "b"), PlaybackQueueTransforms.reorder(queue, 1, 3))
    }

    @Test
    fun reorderLeavesQueueUnchangedForInvalidOrSameIndices() {
        val queue = listOf("a", "b")
        assertEquals(queue, PlaybackQueueTransforms.reorder(queue, -1, 0))
        assertEquals(queue, PlaybackQueueTransforms.reorder(queue, 0, 2))
        assertEquals(queue, PlaybackQueueTransforms.reorder(queue, 1, 1))
    }
}
