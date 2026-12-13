package com.techpalle.rythm.ui.player

/** Anchors of the player sheet: floating mini card vs full Now Playing. */
enum class PlayerSheetValue {
    Collapsed,
    Expanded,
}

/**
 * Decides where the player sheet settles on release.
 *
 * [progress] is 0 at collapsed and 1 at expanded. [velocityDpPerSec] is
 * positive when flinging toward expand (upward), negative toward collapse.
 * A strong fling wins over position; otherwise the 35% threshold decides,
 * with the current state breaking an exact tie.
 */
fun resolveSheetTarget(
    progress: Float,
    velocityDpPerSec: Float,
    currentlyExpanded: Boolean,
): PlayerSheetValue {
    if (velocityDpPerSec >= PlayerGestureConfig.EXPAND_FLING_DP_PER_SEC) {
        return PlayerSheetValue.Expanded
    }
    if (velocityDpPerSec <= -PlayerGestureConfig.EXPAND_FLING_DP_PER_SEC) {
        return PlayerSheetValue.Collapsed
    }
    val threshold = PlayerGestureConfig.EXPAND_THRESHOLD_FRACTION
    return when {
        progress > threshold -> PlayerSheetValue.Expanded
        progress < threshold -> PlayerSheetValue.Collapsed
        else -> if (currentlyExpanded) PlayerSheetValue.Expanded else PlayerSheetValue.Collapsed
    }
}
