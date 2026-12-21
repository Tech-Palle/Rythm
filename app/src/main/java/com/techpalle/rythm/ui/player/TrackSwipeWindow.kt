package com.techpalle.rythm.ui.player

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import com.techpalle.rythm.playback.QueueEntry
import com.techpalle.rythm.playback.TrackWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Three-page track window (previous | current | next) for horizontal
 * swipe-to-change-track. The window is always derived from player state;
 * a committed swipe only expresses intent (`onSwipeNext`/`onSwipePrevious`)
 * and the pages re-center on the player's new current track. If no
 * transition arrives within [PlayerGestureConfig.TRANSITION_TIMEOUT_MS],
 * the pages snap back to the player's truth. Blocked directions dampen
 * and bounce back. New swipes are ignored while settling or within the
 * cooldown after a commit.
 */
@Composable
fun TrackSwipeWindow(
    window: TrackWindow,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (entry: QueueEntry, isCurrent: Boolean) -> Unit,
) {
    val currentUid = window.current?.uid
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val offset = remember(currentUid) { Animatable(0f) }
    var committing by remember(currentUid) { mutableStateOf(false) }
    var dragIgnored by remember(currentUid) { mutableStateOf(false) }
    var lastCommitElapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(committing) {
        if (committing) {
            delay(PlayerGestureConfig.TRANSITION_TIMEOUT_MS)
            offset.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
            committing = false
        }
    }

    BoxWithConstraints(modifier.clip(RectangleShape)) {
        val pageWidthPx = constraints.maxWidth.toFloat()
        val pageWidthDp = maxWidth
        val velocityTracker = remember(currentUid) { VelocityTracker() }

        fun settleTo(target: Float) {
            scope.launch { offset.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 500f)) }
        }

        // Each page is placed explicitly instead of translating a 3x-wide row.
        // A graphicsLayer is bounded by its layout size, so a translated row
        // clipped the current page away; offset placement has no render layer
        // and only the host (card or artwork box) decides what is visible.
        window.previous?.let { entry ->
            Box(
                Modifier
                    .width(pageWidthDp)
                    .offset {
                        IntOffset((-pageWidthPx + offset.value).roundToInt(), 0)
                    },
            ) {
                content(entry, false)
            }
        }
        window.next?.let { entry ->
            Box(
                Modifier
                    .width(pageWidthDp)
                    .offset {
                        IntOffset((pageWidthPx + offset.value).roundToInt(), 0)
                    },
            ) {
                content(entry, false)
            }
        }
        Box(
            Modifier
                .width(pageWidthDp)
                .offset { IntOffset(offset.value.roundToInt(), 0) },
        ) {
            window.current?.let { content(it, true) }
        }

        // Overlay that owns the drag gesture. matchParentSize() keeps it out of
        // measurement so it cannot drive the window's size: in the mini player
        // this is a weighted Row child, and fillMaxSize() there made the whole
        // card measure a full screen tall.
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(currentUid, window.hasPrevious, window.hasNext) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                            dragIgnored = committing ||
                                SystemClock.uptimeMillis() - lastCommitElapsed <
                                PlayerGestureConfig.SWIPE_COOLDOWN_MS
                        },
                        onDragEnd = {
                            if (dragIgnored || pageWidthPx <= 0f) {
                                settleTo(0f)
                                return@detectHorizontalDragGestures
                            }
                            val velocityDpPerSec =
                                velocityTracker.calculateVelocity().x / density.density
                            val action = resolveSwipe(
                                distanceFraction = offset.value / pageWidthPx,
                                velocityDpPerSec = velocityDpPerSec,
                                hasPrevious = window.hasPrevious,
                                hasNext = window.hasNext,
                            )
                            when (action) {
                                SwipeAction.NEXT -> {
                                    committing = true
                                    lastCommitElapsed = SystemClock.uptimeMillis()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        offset.animateTo(-pageWidthPx, spring(dampingRatio = 0.82f, stiffness = 520f))
                                        onSwipeNext()
                                    }
                                }
                                SwipeAction.PREVIOUS -> {
                                    committing = true
                                    lastCommitElapsed = SystemClock.uptimeMillis()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        offset.animateTo(pageWidthPx, spring(dampingRatio = 0.82f, stiffness = 520f))
                                        onSwipePrevious()
                                    }
                                }
                                SwipeAction.NONE -> settleTo(0f)
                            }
                        },
                        onDragCancel = { settleTo(0f) },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (!dragIgnored) {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val blocked = (dragAmount < 0 && !window.hasNext) ||
                                    (dragAmount > 0 && !window.hasPrevious)
                                val damped = if (blocked) dragAmount * 0.35f else dragAmount
                                val target = (offset.value + damped)
                                    .coerceIn(-pageWidthPx, pageWidthPx)
                                scope.launch { offset.snapTo(target) }
                            }
                        },
                    )
                },
        )
    }
}
