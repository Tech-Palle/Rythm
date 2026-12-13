package com.techpalle.rythm.ui.player

/** Intent resolved from a horizontal track swipe. */
enum class SwipeAction {
    NEXT,
    PREVIOUS,
    NONE,
}

/**
 * Decides whether a horizontal drag commits to the next/previous track.
 *
 * [distanceFraction] is the drag distance as a fraction of the page width
 * (negative = swiping left toward next). [velocityDpPerSec] follows the
 * same sign convention. Commits at 40% of the width or at 500 dp/s fling;
 * without a neighbour on that side the swipe bounces back (`NONE`).
 */
fun resolveSwipe(
    distanceFraction: Float,
    velocityDpPerSec: Float,
    hasPrevious: Boolean,
    hasNext: Boolean,
): SwipeAction {
    val commitByDistance =
        kotlin.math.abs(distanceFraction) >= PlayerGestureConfig.SWIPE_COMMIT_FRACTION
    val commitByFling =
        kotlin.math.abs(velocityDpPerSec) >= PlayerGestureConfig.SWIPE_FLING_DP_PER_SEC
    if (!commitByDistance && !commitByFling) return SwipeAction.NONE

    val towardNext = if (commitByDistance) {
        distanceFraction < 0f
    } else {
        velocityDpPerSec < 0f
    }
    return if (towardNext) {
        if (hasNext) SwipeAction.NEXT else SwipeAction.NONE
    } else {
        if (hasPrevious) SwipeAction.PREVIOUS else SwipeAction.NONE
    }
}
