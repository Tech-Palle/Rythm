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

enum class TabNavAction {
    /** No-op: target is already the selected tab. */
    NONE,
    /** Navigate to a non-start tab using popUpTo(start)+saveState+restoreState. */
    NAVIGATE,
    /** Return to the start destination via popBackStack (start tab is never "restored" by navigate). */
    POP_TO_START,
}

data class TabNavDecision(val action: TabNavAction, val route: String?)

/**
 * Pure decision for tab selection (tap or drag-release).
 *
 * Root cause guarded here: the start destination (Library) must be reached via
 * popBackStack(startRoute, false), not navigate(startRoute) with restoreState=true.
 * Navigating to the start destination with restoreState=true fails because the start
 * destination's state was never saved (it was never popped), which made the Library tab
 * unreachable after leaving it.
 */
fun resolveTabNavigation(
    targetIndex: Int,
    currentIndex: Int,
    routes: List<String>,
    startRoute: String,
): TabNavDecision {
    if (targetIndex !in routes.indices) return TabNavDecision(TabNavAction.NONE, null)
    if (targetIndex == currentIndex) return TabNavDecision(TabNavAction.NONE, null)
    val route = routes[targetIndex]
    return if (route == startRoute) {
        TabNavDecision(TabNavAction.POP_TO_START, route)
    } else {
        TabNavDecision(TabNavAction.NAVIGATE, route)
    }
}

/** Route-agnostic overload for type-safe navigation routes. */
fun <T : Any> resolveTabNavigation(
    targetIndex: Int,
    currentIndex: Int,
    routes: List<T>,
    startRoute: T,
): TabNavAction {
    if (targetIndex !in routes.indices) return TabNavAction.NONE
    if (targetIndex == currentIndex) return TabNavAction.NONE
    val route = routes[targetIndex]
    return if (route == startRoute) TabNavAction.POP_TO_START else TabNavAction.NAVIGATE
}

/** Clamps a pill rect to inner bounds. All units are px. */
data class PillRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

fun clampPillRect(
    centerX: Float,
    centerY: Float,
    width: Float,
    height: Float,
    innerLeft: Float,
    innerTop: Float,
    innerRight: Float,
    innerBottom: Float,
): PillRect {
    val maxW = (innerRight - innerLeft).coerceAtLeast(0f)
    val maxH = (innerBottom - innerTop).coerceAtLeast(0f)
    val w = width.coerceIn(0f, maxW)
    val h = height.coerceIn(0f, maxH)
    val halfW = w / 2f
    val halfH = h / 2f
    val cx = centerX.coerceIn(innerLeft + halfW, innerRight - halfW)
    val cy = centerY.coerceIn(innerTop + halfH, innerBottom - halfH)
    return PillRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
}
