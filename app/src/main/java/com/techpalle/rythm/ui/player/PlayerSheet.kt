package com.techpalle.rythm.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerState
import kotlinx.coroutines.launch

/** Visible height of the collapsed mini card from the container bottom, in dp. */
private const val MINI_VISIBLE_BOTTOM_DP = MINI_CARD_HEIGHT_DP + MINI_BOTTOM_MARGIN_DP

/**
 * Swipe-up player hosted over the whole app content: collapsed shows the
 * floating mini card, expanded shows the full player. One
 * [AnchoredDraggableState] with two anchors drives both layers; the offset
 * is read only inside `graphicsLayer` blocks so drags never recompose the
 * underlying screens. Settle decisions go through [resolveSheetTarget].
 */
@Composable
fun PlayerSheet(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: (Long) -> Unit,
    sleepTimerState: SleepTimerState = SleepTimerState.Off,
    modifier: Modifier = Modifier,
) {
    if (state.currentSong == null || state.queue.isEmpty()) return

    val density = LocalDensity.current
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    val miniVisiblePx = with(density) { MINI_VISIBLE_BOTTOM_DP.dp.toPx() }
    val expandDistancePx = (containerHeightPx - miniVisiblePx).coerceAtLeast(0f)

    var expandedSaved by rememberSaveable { mutableStateOf(false) }
    val sheetState = remember(density) {
        AnchoredDraggableState<PlayerSheetValue>(
            initialValue = PlayerSheetValue.Collapsed,
            positionalThreshold = { totalDistance ->
                totalDistance * PlayerGestureConfig.EXPAND_THRESHOLD_FRACTION
            },
            velocityThreshold = {
                with(density) { PlayerGestureConfig.EXPAND_FLING_DP_PER_SEC.dp.toPx() }
            },
            snapAnimationSpec = tween<Float>(durationMillis = 300),
            decayAnimationSpec = exponentialDecay<Float>(),
        )
    }

    LaunchedEffect(expandDistancePx) {
        if (expandDistancePx > 0f) {
            sheetState.updateAnchors(
                DraggableAnchors {
                    PlayerSheetValue.Collapsed at 0f
                    PlayerSheetValue.Expanded at -expandDistancePx
                },
            )
        }
    }

    var restored by remember { mutableStateOf(false) }
    LaunchedEffect(expandDistancePx) {
        if (!restored && expandDistancePx > 0f) {
            restored = true
            if (expandedSaved) sheetState.snapTo(PlayerSheetValue.Expanded)
        }
    }
    LaunchedEffect(sheetState.currentValue, restored) {
        // Do not overwrite the restored flag before the snap above runs:
        // a fresh AnchoredDraggableState starts Collapsed on recreation.
        if (restored) {
            expandedSaved = sheetState.currentValue == PlayerSheetValue.Expanded
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> dragging = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> dragging = false
            }
        }
    }

    val scope = rememberCoroutineScope()
    val flingBehavior = remember(sheetState, expandDistancePx, density) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val progress = if (expandDistancePx > 0f) {
                    (-sheetState.offset / expandDistancePx).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val target = resolveSheetTarget(
                    progress = progress,
                    // Initial velocity is px/s along the offset axis (positive
                    // = downward/collapse); flip and convert to dp/s.
                    velocityDpPerSec = -initialVelocity / density.density,
                    currentlyExpanded = sheetState.currentValue == PlayerSheetValue.Expanded,
                )
                sheetState.animateTo(target)
                return 0f
            }
        }
    }

    val expandProgress: () -> Float = {
        if (expandDistancePx > 0f) {
            (-sheetState.offset / expandDistancePx).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    val settledExpanded = sheetState.currentValue == PlayerSheetValue.Expanded
    val showExpanded = settledExpanded || dragging || sheetState.isAnimationRunning
    val showMini = !settledExpanded || dragging || sheetState.isAnimationRunning

    BackHandler(enabled = settledExpanded) {
        scope.launch { sheetState.animateTo(PlayerSheetValue.Collapsed) }
    }

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat() },
    ) {
        if (showExpanded) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        translationY = expandDistancePx + sheetState.offset
                        alpha = expandProgress()
                    }
                    // The sheet is drawn above the nav host, so it must paint
                    // its own opaque canvas or the library shows through.
                    .background(MaterialTheme.colorScheme.background),
            ) {
                NowPlayingContent(
                    state = state,
                    positionMs = positionMs,
                    onEvent = onEvent,
                    isFavourite = isFavourite,
                    onToggleFavourite = onToggleFavourite,
                    sleepTimerState = sleepTimerState,
                    onCollapse = {
                        scope.launch { sheetState.animateTo(PlayerSheetValue.Collapsed) }
                    },
                    expandProgress = expandProgress,
                )
                // Top handle strip: the expanded sheet drags down from here,
                // not from the seek bar or controls.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(32.dp)
                        .then(
                            if (expandDistancePx > 0f) {
                                Modifier.anchoredDraggable(
                                    state = sheetState,
                                    orientation = Orientation.Vertical,
                                    interactionSource = interactionSource,
                                    flingBehavior = flingBehavior,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            ),
                    )
                }
            }
        }

        if (showMini) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = sheetState.offset
                        alpha = 1f - expandProgress()
                    }
                    .then(
                        if (expandDistancePx > 0f) {
                            Modifier.anchoredDraggable(
                                state = sheetState,
                                orientation = Orientation.Vertical,
                                interactionSource = interactionSource,
                                flingBehavior = flingBehavior,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(bottom = MINI_BOTTOM_MARGIN_DP.dp),
            ) {
                MiniPlayer(
                    state = state,
                    positionMs = positionMs,
                    onEvent = onEvent,
                    onOpen = {
                        scope.launch { sheetState.animateTo(PlayerSheetValue.Expanded) }
                    },
                )
            }
        }
    }
}
