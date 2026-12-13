package com.techpalle.rythm.ui.player

/**
 * Shared gesture/spring constants for the player sheet (Feature 8) and
 * swipe-to-change-track (Feature 9). Pure values so the resolvers in
 * [PlayerSheetLogic] stay unit-testable without Android types.
 */
object PlayerGestureConfig {
    /** Fraction of the expand distance past which releasing expands the sheet. */
    const val EXPAND_THRESHOLD_FRACTION = 0.35f

    /** Upward fling velocity (dp/s, positive toward expand) that forces expand. */
    const val EXPAND_FLING_DP_PER_SEC = 400f

    /** Fraction of page width past which a horizontal swipe commits. */
    const val SWIPE_COMMIT_FRACTION = 0.4f

    /** Horizontal fling velocity (dp/s) that commits a swipe regardless of distance. */
    const val SWIPE_FLING_DP_PER_SEC = 500f

    /** Ignore a new swipe within this window after a committed one. */
    const val SWIPE_COOLDOWN_MS = 250L

    /** How long to wait for the player's transition after a committed swipe. */
    const val TRANSITION_TIMEOUT_MS = 1000L
}
