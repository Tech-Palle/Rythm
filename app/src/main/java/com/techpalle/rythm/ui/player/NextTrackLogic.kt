package com.techpalle.rythm.ui.player

import com.techpalle.rythm.domain.RepeatMode

/**
 * Pure next-track resolver for the dock label. Returns the index in [playbackOrder], or null when
 * there is no next track to show.
 */
fun nextTrackIndex(
    playbackOrder: List<Int>,
    currentIndex: Int,
    repeat: RepeatMode,
    size: Int,
): Int? {
    if (size <= 0 || playbackOrder.isEmpty() || currentIndex !in playbackOrder.indices) return null
    val next = currentIndex + 1
    if (next < playbackOrder.size) return playbackOrder[next]
    return if (repeat == RepeatMode.ALL && size > 1) playbackOrder.firstOrNull() else null
}
