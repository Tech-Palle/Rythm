package com.techpalle.rythm.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.playback.TrackWindow
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.components.PlayerActionButton
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.favouriteTint
import kotlinx.coroutines.launch

/**
 * Full-player page, hosted by `PlayerSheet` at the expanded end of the morph. The page is laid
 * out at full screen size and translated by the host to follow the shared artwork, so the
 * title, progress and controls rise with the card. The artwork slot below the top row is empty:
 * the single shared artwork is drawn by `PlayerSheet` at exactly that position.
 *
 * All layout positions come from [geometry] so the resting page and the geometry's expanded
 * artwork slot always agree, on any screen size, orientation and font scale.
 */
@Composable
fun NowPlayingContent(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: (Long) -> Unit,
    sleepTimerState: SleepTimerState,
    onCollapse: () -> Unit,
    geometry: PlayerGeometry,
) {
    var showUpNext by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    val song = state.currentSong

    if (song == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.unknown_track),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        return
    }

    val density = LocalDensity.current
    val window = remember(state.queue, state.playbackOrder, state.currentIndex, state.repeat) {
        UpNextLogic.resolveTrackWindow(
            queue = state.queue,
            playbackOrder = state.playbackOrder,
            currentIndex = state.currentIndex,
            repeat = state.repeat,
        )
    }
    val coverSize = with(density) { geometry.expandedArtSize.toDp() }
    val statusTop = with(density) { geometry.statusTop.toDp() }
    val bottomInset = with(density) { geometry.bottomInset.toDp() }
    val leftInset = with(density) { geometry.leftInset.toDp() }
    val rightInset = with(density) { geometry.rightInset.toDp() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.removed_from_favourites)
    val undoLabel = stringResource(R.string.undo)

    fun toggleFavouriteWithUndo() {
        val wasFavourite = isFavourite
        onToggleFavourite(song.id)
        if (wasFavourite) {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = removedMessage,
                    actionLabel = undoLabel,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    onToggleFavourite(song.id)
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val artworkColors = rememberPlayerArtworkColors(
        songId = song.id,
        artworkUri = song.artworkUri,
        isDark = isDark,
        colorScheme = MaterialTheme.colorScheme,
    )
    val tint by animateColorAsState(
        targetValue = artworkColors.container,
        animationSpec = com.techpalle.rythm.ui.theme.RythmMotion.artworkTintCrossfade,
        label = "playerTint",
    )
    val accent by animateColorAsState(
        targetValue = artworkColors.accent,
        animationSpec = com.techpalle.rythm.ui.theme.RythmMotion.artworkTintCrossfade,
        label = "playerAccent",
    )
    val baseSurface = MaterialTheme.colorScheme.surface

    val controls: @Composable (Alignment.Horizontal) -> Unit = { horizontalAlignment ->
        PlayerControls(
            state = state,
            positionMs = positionMs,
            onEvent = onEvent,
            isFavourite = isFavourite,
            onToggleFavourite = { toggleFavouriteWithUndo() },
            sleepTimerState = sleepTimerState,
            onOpenUpNext = { showUpNext = true },
            onOpenSleepTimer = { showSleepSheet = true },
            horizontalAlignment = horizontalAlignment,
            accent = accent,
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(baseSurface)
                // Ambient art-forward glow (Stitch-like radial bloom behind artwork).
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tint.copy(alpha = if (isDark) 0.72f else 0.30f),
                            tint.copy(alpha = if (isDark) 0.28f else 0.12f),
                            Color.Transparent,
                        ),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.34f),
                        radius = size.minDimension * 0.95f,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            baseSurface.copy(alpha = 0.10f),
                            baseSurface.copy(alpha = 0.45f),
                        ),
                    ),
                )
            },
    ) {
        if (geometry.isLandscape) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = leftInset,
                        end = rightInset,
                        top = statusTop,
                        bottom = bottomInset,
                    ),
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(top = LANDSCAPE_ART_TOP_MARGIN_DP.dp),
                ) {
                    Spacer(Modifier.width(LANDSCAPE_ART_START_DP.dp))
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .width(coverSize)
                                .fillMaxHeight()
                                .drawBehind {
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                tint.copy(alpha = 0.35f),
                                                Color.Transparent,
                                            ),
                                            radius = size.maxDimension * 0.90f,
                                        ),
                                    )
                                },
                        )
                        ArtworkSwipeArea(
                            modifier = Modifier
                                .width(coverSize)
                                .fillMaxHeight(),
                            window = window,
                            onSwipeNext = { onEvent(PlayerEvent.Next) },
                            onSwipePrevious = { onEvent(PlayerEvent.Previous) },
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 40.dp, end = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        controls(Alignment.Start)
                    }
                }
                CollapseKnob(
                    onClick = onCollapse,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = leftInset + EXPANDED_SIDE_PADDING_DP.dp,
                        end = rightInset + EXPANDED_SIDE_PADDING_DP.dp,
                        top = statusTop,
                        bottom = bottomInset,
                    )
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CollapseKnob(
                    onClick = onCollapse,
                    modifier = Modifier.height(EXPANDED_TOP_BAR_DP.dp),
                )
                Spacer(Modifier.height(20.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(coverSize)
                            .drawBehind {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            tint.copy(alpha = 0.35f),
                                            Color.Transparent,
                                        ),
                                        radius = size.maxDimension * 0.90f,
                                    ),
                                )
                            },
                    )
                    ArtworkSwipeArea(
                        modifier = Modifier.size(coverSize),
                        window = window,
                        onSwipeNext = { onEvent(PlayerEvent.Next) },
                        onSwipePrevious = { onEvent(PlayerEvent.Previous) },
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    controls(Alignment.CenterHorizontally)
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    if (showUpNext) {
        UpNextSheet(
            state = state,
            onEvent = onEvent,
            onDismiss = { showUpNext = false },
        )
    }
    if (showSleepSheet) {
        SleepTimerSheet(
            timerState = sleepTimerState,
            onDismiss = { showSleepSheet = false },
            onStartMinutes = { onEvent(PlayerEvent.StartSleepTimer(it)) },
            onStartEndOfTrack = { onEvent(PlayerEvent.StartSleepEndOfTrack) },
            onCancel = { onEvent(PlayerEvent.CancelSleepTimer) },
        )
    }
}

@Composable
private fun PlayerControls(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenUpNext: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    horizontalAlignment: Alignment.Horizontal,
    accent: Color,
) {
    val song = state.currentSong ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlignment,
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = if (horizontalAlignment == Alignment.Start) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().basicMarquee(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (horizontalAlignment == Alignment.Start) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().basicMarquee(),
        )
        Spacer(Modifier.height(24.dp))

        ProgressSection(
            songId = song.id,
            durationMs = state.durationMs,
            positionMs = positionMs,
            isBuffering = state.isBuffering,
            onSeek = { onEvent(PlayerEvent.SeekTo(it)) },
            accent = accent,
        )

        Spacer(Modifier.height(20.dp))
        TransportRow(
            state = state,
            onEvent = onEvent,
            accent = accent,
        )
        Spacer(Modifier.height(16.dp))
        ActionRow(
            isFavourite = isFavourite,
            onToggleFavourite = onToggleFavourite,
            sleepTimerState = sleepTimerState,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenUpNext = onOpenUpNext,
        )
    }
}

@Composable
private fun TransportRow(
    state: PlayerUiState,
    onEvent: (PlayerEvent) -> Unit,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerActionButton(
            icon = Icons.Filled.Shuffle,
            active = state.shuffle,
            contentDescription = stringResource(R.string.shuffle),
            stateDescription = stringResource(
                if (state.shuffle) R.string.shuffle_on else R.string.shuffle_off,
            ),
            onClick = { onEvent(PlayerEvent.ToggleShuffle) },
        )
        IconButton(onClick = { onEvent(PlayerEvent.Previous) }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                modifier = Modifier.size(30.dp),
            )
        }
        FilledIconButton(
            onClick = { onEvent(PlayerEvent.TogglePlayPause) },
            modifier = Modifier.size(68.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (state.isPlaying) R.string.pause else R.string.play,
                ),
                modifier = Modifier.size(36.dp),
            )
        }
        IconButton(onClick = { onEvent(PlayerEvent.Next) }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                modifier = Modifier.size(30.dp),
            )
        }
        val repeatLabel = when (state.repeat) {
            RepeatMode.OFF -> R.string.repeat_off
            RepeatMode.ALL -> R.string.repeat_all
            RepeatMode.ONE -> R.string.repeat_one
        }
        PlayerActionButton(
            icon = if (state.repeat == RepeatMode.ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            },
            active = state.repeat != RepeatMode.OFF,
            contentDescription = stringResource(repeatLabel),
            stateDescription = stringResource(repeatLabel),
            onClick = { onEvent(PlayerEvent.CycleRepeat) },
        )
    }
}

@Composable
private fun ActionRow(
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenSleepTimer: () -> Unit,
    onOpenUpNext: () -> Unit,
) {
    val showActionLabels = LocalDensity.current.fontScale <= 1.3f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerActionButton(
            icon = Icons.Filled.Bedtime,
            active = sleepTimerState != SleepTimerState.Off,
            contentDescription = stringResource(R.string.sleep_timer),
            stateDescription = stringResource(
                if (sleepTimerState == SleepTimerState.Off) {
                    R.string.sleep_timer_off
                } else {
                    R.string.sleep_timer_on
                },
            ),
            label = if (!showActionLabels) {
                null
            } else {
                when (val timer = sleepTimerState) {
                    is SleepTimerState.Running -> formatDuration(timer.remainingMs)
                    SleepTimerState.EndOfTrack -> stringResource(R.string.sleep_timer_end_of_track)
                    SleepTimerState.Off -> stringResource(R.string.sleep_timer)
                }
            },
            onClick = onOpenSleepTimer,
            modifier = Modifier.weight(1f),
        )
        PlayerActionButton(
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            active = false,
            contentDescription = stringResource(R.string.up_next),
            label = if (showActionLabels) stringResource(R.string.up_next) else null,
            onClick = onOpenUpNext,
            modifier = Modifier.weight(1f),
        )
        PlayerActionButton(
            icon = Icons.Filled.FavoriteBorder,
            activeIcon = Icons.Filled.Favorite,
            active = isFavourite,
            activeTint = favouriteTint(),
            popOnToggle = true,
            contentDescription = stringResource(
                if (isFavourite) R.string.remove_from_favourites else R.string.add_to_favourites,
            ),
            stateDescription = stringResource(
                if (isFavourite) R.string.remove_from_favourites else R.string.add_to_favourites,
            ),
            label = if (showActionLabels) stringResource(R.string.favourite) else null,
            onClick = onToggleFavourite,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CollapseKnob(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun ArtworkSwipeArea(
    modifier: Modifier,
    window: TrackWindow,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier.pointerInput(
            window.current?.uid,
            window.hasPrevious,
            window.hasNext,
        ) {
            val tracker = VelocityTracker()
            var accumulated = 0f
            detectHorizontalDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                    accumulated = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    accumulated += dragAmount
                },
                onDragEnd = {
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val velocityDpPerSec = tracker.calculateVelocity().x / density.density
                    when (
                        resolveSwipe(
                            distanceFraction = accumulated / width,
                            velocityDpPerSec = velocityDpPerSec,
                            hasPrevious = window.hasPrevious,
                            hasNext = window.hasNext,
                        )
                    ) {
                        SwipeAction.NEXT -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwipeNext()
                        }
                        SwipeAction.PREVIOUS -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwipePrevious()
                        }
                        SwipeAction.NONE -> Unit
                    }
                },
                onDragCancel = { accumulated = 0f },
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    timerState: SleepTimerState,
    onDismiss: () -> Unit,
    onStartMinutes: (Long) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
) {
    var customText by rememberSaveable { mutableStateOf("") }
    val customMinutes = customText.toLongOrNull()
    val customValid = customMinutes != null && customMinutes in 1..720

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                stringResource(R.string.sleep_timer),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))
            listOf(5, 10, 15, 30, 45, 60).chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { minutes ->
                        AssistChip(
                            onClick = {
                                onStartMinutes(minutes * 60_000L)
                                onDismiss()
                            },
                            label = { Text(stringResource(R.string.sleep_timer_preset, minutes)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            TextButton(
                onClick = {
                    onStartEndOfTrack()
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.sleep_timer_end_of_track))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.sleep_timer_minutes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (customValid) {
                            onStartMinutes(customMinutes * 60_000L)
                            onDismiss()
                        }
                    },
                    enabled = customValid,
                ) {
                    Text(stringResource(R.string.sleep_timer_set))
                }
            }
            if (timerState != SleepTimerState.Off) {
                Spacer(Modifier.height(16.dp))
                TextButton(
                    onClick = {
                        onCancel()
                        onDismiss()
                    },
                ) {
                    Text(
                        stringResource(R.string.sleep_timer_cancel),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressSection(
    songId: Long,
    durationMs: Long,
    positionMs: State<Long>,
    isBuffering: Boolean,
    onSeek: (Long) -> Unit,
    accent: Color,
) {
    var draggingValue by remember(songId) { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(0L)
    val livePosition = positionMs.value.toFloat().coerceIn(0f, duration.toFloat())
    val shown = draggingValue ?: livePosition

    Slider(
        value = shown.coerceAtMost(duration.toFloat().coerceAtLeast(1f)),
        onValueChange = { draggingValue = it },
        onValueChangeFinished = {
            draggingValue?.let { value ->
                onSeek(value.toLong())
                draggingValue = null
            }
        },
        valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
        enabled = duration > 0,
        modifier = Modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            thumbColor = accent,
            activeTrackColor = accent,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
        ),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (duration > 0) formatDuration(shown.toLong())
                else stringResource(R.string.unknown_duration),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isBuffering) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }
        Text(
            text = if (duration > 0) formatDuration(duration)
            else stringResource(R.string.unknown_duration),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
