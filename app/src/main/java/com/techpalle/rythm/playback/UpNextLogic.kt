package com.techpalle.rythm.playback

import com.techpalle.rythm.domain.RepeatMode

/**
 * Pure queue math for the Up Next sheet. Indices refer to timeline positions
 * (original queue order); [playbackOrder] is the traversal order derived from
 * the timeline's shuffle order (identity when shuffle is off).
 */
object UpNextLogic {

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
