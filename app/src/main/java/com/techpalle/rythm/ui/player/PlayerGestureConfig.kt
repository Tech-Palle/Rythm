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

    /**
     * Settle spring. No bouncy damping: overshoot around a full-screen player looks like a
     * glitch, and the release velocity is already carried into the spring.
     */
    const val SHEET_SPRING_STIFFNESS = 500f
    const val SHEET_VISIBILITY_THRESHOLD = 0.0005f

    /** Mini content has faded out by this fraction of the expansion. */
    const val MINI_CONTENT_FADE_END = 0.12f

    /** Full-player content starts fading in here and is opaque when fully expanded. */
    const val EXPANDED_CONTENT_FADE_START = 0.35f

    /** Fraction of page width past which a horizontal swipe commits. */
    const val SWIPE_COMMIT_FRACTION = 0.35f

    /** Horizontal fling velocity (dp/s) that commits a swipe regardless of distance. */
    const val SWIPE_FLING_DP_PER_SEC = 500f

    /** Ignore a new swipe within this window after a committed one. */
    const val SWIPE_COOLDOWN_MS = 250L

    /** How long to wait for the player's transition after a committed swipe. */
    const val TRANSITION_TIMEOUT_MS = 1000L
}
