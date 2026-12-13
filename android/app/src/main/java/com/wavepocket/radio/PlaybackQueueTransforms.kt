package com.wavepocket.radio

/** Pure transforms for the ordered track-ID queue; callers remain responsible for applying it to a player. */
object PlaybackQueueTransforms {
    /**
     * Moves requested IDs to play immediately after [currentIndex], preserving their request order.
     * IDs already in [queue] are moved rather than duplicated. The current item is never moved,
     * even if it appears in [requestedIds]. Repeated IDs in [requestedIds] are considered once.
     * Invalid current indices are treated as an empty queue (insertion at the start).
     */
    fun addNext(
        queue: List<String>,
        currentIndex: Int,
        requestedIds: List<String>
    ): List<String> {
        val currentId = queue.getOrNull(currentIndex)
        val movingIds = requestedIds.distinct().filterNot { it == currentId }
        if (movingIds.isEmpty()) return queue.toList()

        val movingSet = movingIds.toHashSet()
        val remaining = queue.filterNot { it in movingSet }
        val insertionIndex = if (currentIndex in queue.indices) {
            queue.take(currentIndex + 1).count { it !in movingSet }
        } else {
            0
        }
        return remaining.toMutableList().apply { addAll(insertionIndex, movingIds) }
    }

    /**
     * Reorders one item from [fromIndex] to [toIndex], where [toIndex] is its final index
     * after the move. Invalid indices and same-position moves return an unchanged copy.
     */
    fun reorder(queue: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) {
            return queue.toList()
        }
        return queue.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
    }
}
