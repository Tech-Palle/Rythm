package com.techpalle.rythm.ui.navigation

import kotlin.math.abs
import kotlin.math.roundToInt

/** Returns nearest tab index [0, lastIndex] for a pill position in tab-index units. */
fun nearestTabIndex(position: Float, lastIndex: Int): Int {
    return position.roundToInt().coerceIn(0, lastIndex)
}

/**
 * Projects a release position by velocity (px/sec) into tab-index units, then snaps to nearest.
 * [velocityPxPerSec] is positive when moving toward higher indices (right).
 * [tabWidthPx] is the width of one tab in pixels.
 */
fun settleTabIndex(
    position: Float,
    velocityPxPerSec: Float,
    tabWidthPx: Float,
    lastIndex: Int,
): Int {
    if (tabWidthPx <= 0f) return nearestTabIndex(position, lastIndex)
    // Project ~200ms worth of velocity to feel like a fling.
    val projected = position + (velocityPxPerSec / tabWidthPx) * 0.2f
    return nearestTabIndex(projected, lastIndex)
}

/** Stretch factor [1f, maxStretch] based on travel distance in tab units. */
fun pillStretchFactor(distanceTabs: Float, maxStretch: Float = 1.25f): Float {
    val t = abs(distanceTabs).coerceIn(0f, 2f) / 2f
    return 1f + (maxStretch - 1f) * t
}

/** Squash factor [minSquash, 1f] paired with stretch. */
fun pillSquashFactor(distanceTabs: Float, minSquash: Float = 0.92f): Float {
    val t = abs(distanceTabs).coerceIn(0f, 2f) / 2f
    return 1f - (1f - minSquash) * t
}
