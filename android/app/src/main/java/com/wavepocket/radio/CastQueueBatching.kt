package com.wavepocket.radio

/** Keep each Cast queue message small enough to stay well below CastClient's payload limit. */
internal const val CAST_QUEUE_BATCH_SIZE = 10
internal const val CAST_QUEUE_SETTLE_DELAY_MS = 5_000L

/** Only large transfers to a remote Cast player need the incremental queue-load path. */
internal fun requiresChunkedCastQueueLoad(isRemoteCastPlayer: Boolean, itemCount: Int): Boolean =
    isRemoteCastPlayer && itemCount > CAST_QUEUE_BATCH_SIZE

/** An ordered queue insertion; the initial Cast load contains the selected item and nearby tracks. */
internal data class CastQueueInsertionBatch(
    val insertIndex: Int,
    val itemIndices: List<Int>
)

/**
 * Plans small insertions that reconstruct the original queue around [currentIndex].
 * Callers first load a contiguous window starting at the selected item, then apply these insertions.
 */
internal fun castQueueInsertionPlan(
    itemCount: Int,
    currentIndex: Int,
    batchSize: Int = CAST_QUEUE_BATCH_SIZE,
    initialCount: Int = 1
): List<CastQueueInsertionBatch> {
    require(batchSize > 0) { "batchSize must be positive" }
    require(initialCount in 1..batchSize) { "initialCount must be between 1 and batchSize" }
    if (itemCount <= 1) return emptyList()

    val activeIndex = currentIndex.coerceIn(0, itemCount - 1)
    val initialWindowEnd = activeIndex + minOf(initialCount, itemCount - activeIndex)
    val batches = mutableListOf<CastQueueInsertionBatch>()

    // Append tracks after the initial playable window in ascending order.
    var nextIndex = initialWindowEnd
    var insertionIndex = initialWindowEnd - activeIndex
    while (nextIndex < itemCount) {
        val endIndex = nextIndex + minOf(batchSize, itemCount - nextIndex)
        val indices = (nextIndex until endIndex).toList()
        batches += CastQueueInsertionBatch(insertionIndex, indices)
        insertionIndex += indices.size
        nextIndex = endIndex
    }

    // Prepend earlier tracks in reverse chunk order so their final order is preserved.
    var prefixEnd = activeIndex
    while (prefixEnd > 0) {
        val prefixStart = (prefixEnd - batchSize).coerceAtLeast(0)
        batches += CastQueueInsertionBatch(0, (prefixStart until prefixEnd).toList())
        prefixEnd = prefixStart
    }

    return batches
}
