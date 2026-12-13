package com.techpalle.rythm.playback

import com.techpalle.rythm.domain.RepeatMode

/**
 * Pure queue math for the Up Next sheet. Indices refer to timeline positions
 * (original queue order); [playbackOrder] is the traversal order derived from
 * the timeline's shuffle order (identity when shuffle is off).
 */
/** The three pages around the current track for swipe-to-change-track. */
data class TrackWindow(
    val previous: QueueEntry?,
    val current: QueueEntry?,
    val next: QueueEntry?,
) {
    val hasPrevious: Boolean get() = previous != null
    val hasNext: Boolean get() = next != null
}

object UpNextLogic {

    /**
     * Resolves the 3-page window around [currentIndex] from player state.
     * Previous/next follow the playback order; Repeat ALL wraps at both
     * ends, otherwise the window ends are null (swipe bounces back).
     */
    fun resolveTrackWindow(
        queue: List<QueueEntry>,
        playbackOrder: List<Int>,
        currentIndex: Int,
        repeat: RepeatMode,
    ): TrackWindow {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            return TrackWindow(previous = null, current = queue.getOrNull(currentIndex), next = null)
        }
        val order = normalizedOrder(queue.size, playbackOrder)
        val position = order.indexOf(currentIndex)
        if (position < 0) return TrackWindow(null, queue[currentIndex], null)

        val previous = when {
            position > 0 -> queue[order[position - 1]]
            repeat == RepeatMode.ALL -> queue[order.last()]
            else -> null
        }
        val next = when {
            position < order.size - 1 -> queue[order[position + 1]]
            repeat == RepeatMode.ALL -> queue[order.first()]
            else -> null
        }
        return TrackWindow(previous = previous, current = queue[currentIndex], next = next)
    }

    /**
     * Queue indices that will play after [currentIndex], in real playback
     * order. Repeat ALL wraps around (the whole cycle except the current
     * track); OFF and ONE stop at the end of the order — under ONE, natural
     * completion repeats the current track but manual Next still follows this
     * chain, which is what the sheet must show.
     */
    fun upcomingIndices(
        currentIndex: Int,
        queueSize: Int,
        playbackOrder: List<Int>,
        repeat: RepeatMode,
    ): List<Int> {
        if (queueSize <= 0 || currentIndex !in 0 until queueSize) return emptyList()
        val order = normalizedOrder(queueSize, playbackOrder)
        val position = order.indexOf(currentIndex)
        if (position < 0) return emptyList()
        val rest = order.drop(position + 1)
        return if (repeat == RepeatMode.ALL) rest + order.take(position) else rest
    }

    fun <T> removeAt(list: List<T>, index: Int): List<T> =
        if (index in list.indices) list.filterIndexed { i, _ -> i != index } else list

    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val copy = list.toMutableList()
        val item = copy.removeAt(from)
        copy.add(to, item)
        return copy
    }

    /**
     * Current index after [removedIndex] is removed from a queue that had
     * [queueSizeAfterRemoval] entries left. Null means nothing is left to play.
     */
    fun adjustedCurrentIndex(
        currentIndex: Int,
        removedIndex: Int,
        queueSizeAfterRemoval: Int,
    ): Int? {
        if (queueSizeAfterRemoval <= 0) return null
        return when {
            removedIndex < currentIndex -> currentIndex - 1
            removedIndex == currentIndex -> currentIndex.coerceAtMost(queueSizeAfterRemoval - 1)
            else -> currentIndex
        }
    }

    private fun normalizedOrder(queueSize: Int, playbackOrder: List<Int>): List<Int> {
        val seen = playbackOrder.filter { it in 0 until queueSize }.distinct()
        if (seen.size == queueSize) return seen
        val missing = (0 until queueSize).filter { it !in seen }
        return seen + missing
    }
}
