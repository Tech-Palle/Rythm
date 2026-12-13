package com.techpalle.rythm.domain

import com.techpalle.rythm.domain.model.Song
import kotlin.random.Random

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
    ;

    /**
     * Media3 `Player` constants (REPEAT_MODE_OFF=0, ONE=1, ALL=2), mirrored
     * here so the mapping is unit-testable without Media3 on the classpath.
     */
    fun toPlayerRepeatModeValue(): Int = when (this) {
        OFF -> 0
        ALL -> 2
        ONE -> 1
    }
}

/**
 * Pure queue rules shared by the UI and the player. Kept free of Media3 so it
 * can be unit-tested with plain lists.
 */
object QueueLogic {

    /** Repeat button cycle: OFF -> ALL -> ONE -> OFF. */
    fun nextRepeatMode(mode: RepeatMode): RepeatMode = when (mode) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
    }

    /** Builds a playback order with the chosen song first. */
    fun buildQueue(
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        random: Random = Random.Default,
    ): List<Song> {
        if (songs.isEmpty()) return emptyList()
        val start = startIndex.coerceIn(songs.indices)
        if (!shuffle || songs.size == 1) return songs

        val head = songs[start]
        val rest = songs.filterIndexed { index, _ -> index != start }.toMutableList()
        rest.shuffle(random)
        return listOf(head) + rest
    }

    /** Returns null when playback should stop (repeat off, at the end). */
    fun nextIndex(current: Int, size: Int, repeat: RepeatMode): Int? {
        if (size <= 0) return null
        if (repeat == RepeatMode.ONE) return current.coerceIn(0, size - 1)
        val next = current + 1
        if (next < size) return next
        return if (repeat == RepeatMode.ALL) 0 else null
    }

    fun previousIndex(current: Int, size: Int, repeat: RepeatMode): Int? {
        if (size <= 0) return null
        if (repeat == RepeatMode.ONE) return current.coerceIn(0, size - 1)
        if (current > 0) return current - 1
        return if (repeat == RepeatMode.ALL) size - 1 else 0
    }
}
