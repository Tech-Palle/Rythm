package com.techpalle.rythm.ui.player

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import com.techpalle.rythm.playback.QueueEntry
import com.techpalle.rythm.playback.TrackWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            offset.animateTo(0f, tween(durationMillis = 180))
            committing = false
        }
    }

    BoxWithConstraints(modifier.clip(RectangleShape)) {
        val pageWidthPx = constraints.maxWidth.toFloat()
        val pageWidthDp = maxWidth
        val velocityTracker = remember(currentUid) { VelocityTracker() }

        fun settleTo(target: Float) {
            scope.launch { offset.animateTo(target, tween(durationMillis = 180)) }
        }

        Box(
            Modifier
                .fillMaxSize()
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
                                        offset.animateTo(-pageWidthPx, tween(durationMillis = 180))
                                        onSwipeNext()
                                    }
                                }
                                SwipeAction.PREVIOUS -> {
                                    committing = true
                                    lastCommitElapsed = SystemClock.uptimeMillis()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        offset.animateTo(pageWidthPx, tween(durationMillis = 180))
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
        ) {
            Row(
                Modifier.graphicsLayer {
                    translationX = -pageWidthPx + offset.value
                },
            ) {
                Box(Modifier.width(pageWidthDp)) {
                    window.previous?.let { content(it, false) }
                }
                Box(Modifier.width(pageWidthDp)) {
                    window.current?.let { content(it, true) }
                }
                Box(Modifier.width(pageWidthDp)) {
                    window.next?.let { content(it, false) }
                }
            }
        }
    }
}
