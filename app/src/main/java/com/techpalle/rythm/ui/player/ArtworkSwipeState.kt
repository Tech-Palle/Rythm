package com.techpalle.rythm.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One shared horizontal swipe offset for the Now Playing artwork.
 *
 * The artwork is drawn once by PlayerSheet, while the drag gesture lives in
 * the page content, so both sides read and write this holder. Reads that happen
 * every frame (translation) are done in the draw phase; only [active] and
 * [dragging] (drag start/end) are read in composition.
 */
class ArtworkSwipeState {
    /** Signed finger offset in px (negative = toward next). */
    var offsetPx by mutableFloatStateOf(0f)

    /** Normalised signed progress (-1..1) of the finger/settle slide, relative to artwork width. */
    var dragProgress by mutableFloatStateOf(0f)

    /** True from drag start until the settle animation finishes. */
    var active by mutableStateOf(false)

    /** True only while the finger is down (used by Vinyl to keep spinning during a slow drag). */
    var dragging by mutableStateOf(false)

    /** True once a swipe committed and we are waiting for the track change. */
    var committed by mutableStateOf(false)

    /** Direction of the most recent committed swipe: -1 = next, +1 = previous, 0 = none. */
    var committedDirection by mutableIntStateOf(0)

    fun reset() {
        offsetPx = 0f
        dragProgress = 0f
        active = false
        dragging = false
        committed = false
        committedDirection = 0
    }
}
