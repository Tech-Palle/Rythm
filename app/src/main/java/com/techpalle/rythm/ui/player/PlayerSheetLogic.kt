package com.techpalle.rythm.ui.player

/** Anchors of the player sheet: floating mini card vs full Now Playing. */
enum class PlayerSheetValue {
    Collapsed,
    Expanded,
}

/**
 * Alpha of the mini-bar text/controls at [progress]. It leaves early so it never stretches
 * across the growing sheet; the artwork does the visual work during the first part of the drag.
 */
fun miniContentAlpha(progress: Float): Float =
    (1f - progress.coerceIn(0f, 1f) / PlayerGestureConfig.MINI_CONTENT_FADE_END)
        .coerceIn(0f, 1f)

/** Alpha of the full-player page: it rises in after the card is already visibly growing. */
fun expandedContentAlpha(progress: Float): Float {
    val start = PlayerGestureConfig.EXPANDED_CONTENT_FADE_START
    return ((progress.coerceIn(0f, 1f) - start) / (1f - start)).coerceIn(0f, 1f)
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
