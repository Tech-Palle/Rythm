package com.techpalle.rythm.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Motion tokens for the full Now Playing screen (and related player polish).
 * Explicit specs chosen over MaterialTheme.motionScheme because non-experimental
 * availability in the pinned Material3 BOM was not verified in this session.
 * All specs are interruptible: springs retarget; tweens are cancellable.
 */
object RythmMotion {
    // Play/pause
    val playPauseIconFade = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    fun playPausePulse() = spring<Float>(stiffness = 700f, dampingRatio = 0.72f)

    // Mini-to-full morph (release settle; drag follows finger 1:1).
    const val MORPH_SETTLE_STIFFNESS = 420f
    const val MORPH_SETTLE_DAMPING = 0.92f
    const val MORPH_VISIBILITY_THRESHOLD = 0.001f
    fun morphSettle() = spring<Float>(
        stiffness = MORPH_SETTLE_STIFFNESS,
        dampingRatio = MORPH_SETTLE_DAMPING,
        visibilityThreshold = MORPH_VISIBILITY_THRESHOLD,
    )

    // Track change
    val trackSwipeCommit = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val trackButtonHint = tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing)
    val trackButtonHintOffset: Dp = 8.dp

    // Seek
    fun seekThumbEnlarge() = spring<Float>(stiffness = 900f, dampingRatio = 0.80f)
    fun seekThumbRelease() = spring<Float>(stiffness = 700f, dampingRatio = 0.78f)
    const val SEEK_THUMB_PRESSED_SCALE = 1.12f

    // Artwork/background tint crossfade (track change).
    val artworkTintCrossfade = tween<Color>(durationMillis = 500, easing = LinearOutSlowInEasing)

    // Button press feedback
    fun buttonPressDown() = spring<Float>(stiffness = 1200f, dampingRatio = 0.82f)
    fun buttonPressUp() = spring<Float>(stiffness = 900f, dampingRatio = 0.75f)
    const val BUTTON_PRESSED_SCALE = 0.94f

    // Up Next queue reordering: neighbours slide out of the way, the dropped
    // row settles the last sub-row distance under the finger, and the lifted
    // row scales/elevates slightly while it is held.
    val queueReorderShift = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val queueReorderSettle = tween<Float>(durationMillis = 160, easing = FastOutSlowInEasing)
    val queueReorderLift = tween<Float>(durationMillis = 120, easing = FastOutSlowInEasing)
    const val QUEUE_REORDER_LIFT_SCALE = 1.02f
    val queueReorderElevation: Dp = 8.dp

    // Library scroll collapse: header, tab strip, mini player and navigation
    // pill shrink together and settle with the same interruptible spring.
    fun libraryCollapse() = spring<Float>(stiffness = 520f, dampingRatio = 0.90f)
    fun libraryTabSelection() = spring<Float>(stiffness = 700f, dampingRatio = 0.78f)

    // Shared easing (exposed for consistency)
    val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
