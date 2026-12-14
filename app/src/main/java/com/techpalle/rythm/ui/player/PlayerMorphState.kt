package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The continuous expand/collapse progress of the player (0 = floating mini card, 1 = full
 * Now Playing). A drag writes [progress] directly so every frame of the gesture is reflected;
 * on release the target comes from [resolveSheetTarget] and settles on a spring carrying the
 * release velocity.
 *
 * This is deliberately not an [androidx.compose.foundation.gestures.AnchoredDraggableState]:
 * only one distance is involved and the full-player page needs the raw 0..1 progress to place
 * its artwork and content, not an anchor offset.
 */
@Stable
class PlayerMorphState(private val scope: CoroutineScope) {

    var progress by mutableFloatStateOf(0f)
        private set

    /** Last settled/animated target; used for Back handling and state saving. */
    var expandedTarget by mutableStateOf(false)
        private set

    /** Upward distance in pixels of a full expansion, set by the host from its geometry. */
    var travelPx: Float = 1f

    private var animation: Job? = null

    val draggableState: DraggableState = DraggableState { deltaPx -> drag(deltaPx) }

    /** Applies one drag delta in pixels (negative = finger moving up). */
    fun drag(deltaPx: Float) {
        animation?.cancel()
        progress = (progress - deltaPx / travelPx).coerceIn(0f, 1f)
    }

    /**
     * Settles after a release. [velocityPx] is the vertical velocity in px/s (negative = up),
     * as delivered by `draggable`; [density] converts it to dp/s for [resolveSheetTarget].
     */
    fun settle(velocityPx: Float, density: Float) {
        val target = resolveSheetTarget(
            progress = progress,
            velocityDpPerSec = -velocityPx / density,
            currentlyExpanded = expandedTarget,
        )
        animateTo(
            target = if (target == PlayerSheetValue.Expanded) 1f else 0f,
            initialVelocity = -velocityPx / travelPx,
        )
    }

    fun expand() = animateTo(1f)

    fun collapse() = animateTo(0f)

    /** Jumps to a state without animating (used when restoring after recreation). */
    fun snapTo(expanded: Boolean) {
        animation?.cancel()
        expandedTarget = expanded
        progress = if (expanded) 1f else 0f
    }

    private fun animateTo(target: Float, initialVelocity: Float = 0f) {
        expandedTarget = target >= 1f
        animation?.cancel()
        animation = scope.launch {
            animate(
                initialValue = progress,
                targetValue = target,
                initialVelocity = initialVelocity,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = PlayerGestureConfig.SHEET_SPRING_STIFFNESS,
                    visibilityThreshold = PlayerGestureConfig.SHEET_VISIBILITY_THRESHOLD,
                ),
            ) { value, _ ->
                progress = value.coerceIn(0f, 1f)
            }
            progress = target
        }
    }
}
