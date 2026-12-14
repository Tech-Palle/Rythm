package com.techpalle.rythm.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.components.PlayerActionButton
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.favouriteTint
import kotlinx.coroutines.launch

/**
 * Full-player content, hosted by `PlayerSheet` when expanded (previously a
 * standalone scaffolded route). [expandProgress] (0 collapsed → 1 expanded)
 * is read only inside `graphicsLayer` blocks for the artwork/title motion.
 */
@Composable
fun NowPlayingContent(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean = false,
    onToggleFavourite: (Long) -> Unit = {},
    sleepTimerState: SleepTimerState = SleepTimerState.Off,
    onCollapse: () -> Unit = {},
    expandProgress: () -> Float = { 1f },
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

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Clears the 32dp drag-handle strip that PlayerSheet overlays on
            // top of this content; without it the strip swallows taps on the
            // collapse chevron in the header row.
            .padding(top = 32.dp)
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.collapse_player),
                )
            }
            Text(
                text = stringResource(R.string.now_playing),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.weight(1f))

        val trackWindow = remember(state.queue, state.playbackOrder, state.currentIndex, state.repeat) {
            UpNextLogic.resolveTrackWindow(
                queue = state.queue,
                playbackOrder = state.playbackOrder,
                currentIndex = state.currentIndex,
                repeat = state.repeat,
            )
        }
        Box(
            Modifier.graphicsLayer {
                val progress = expandProgress().coerceIn(0f, 1f)
                scaleX = 0.9f + 0.1f * progress
                scaleY = 0.9f + 0.1f * progress
                translationY = (1f - progress) * 90.dp.toPx()
            },
        ) {
            TrackSwipeWindow(
                window = trackWindow,
                onSwipeNext = { onEvent(PlayerEvent.Next) },
                onSwipePrevious = { onEvent(PlayerEvent.Previous) },
                modifier = Modifier.size(240.dp),
            ) { entry, isCurrent ->
                AsyncImage(
                    model = entry.artworkUri,
                    contentDescription = if (isCurrent) stringResource(R.string.album_art) else null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.large),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                val progress = expandProgress().coerceIn(0f, 1f)
                translationY = (1f - progress) * 48.dp.toPx()
            },
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        ProgressSection(
            songId = song.id,
            durationMs = state.durationMs,
            positionMs = positionMs,
            isBuffering = state.isBuffering,
            onSeek = { onEvent(PlayerEvent.SeekTo(it)) },
        )

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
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
            IconButton(onClick = { onEvent(PlayerEvent.Previous) }) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.previous),
                )
            }
            IconButton(onClick = { onEvent(PlayerEvent.TogglePlayPause) }) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.pause else R.string.play,
                    ),
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = { onEvent(PlayerEvent.Next) }) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.next),
                )
            }
            val repeatLabel = when (state.repeat) {
                RepeatMode.OFF -> R.string.repeat_off
                RepeatMode.ALL -> R.string.repeat_all
                RepeatMode.ONE -> R.string.repeat_one
            }
            PlayerActionButton(
                icon = Icons.Filled.Repeat,
                activeIcon = Icons.Filled.RepeatOne,
                active = state.repeat != RepeatMode.OFF,
                contentDescription = stringResource(repeatLabel),
                stateDescription = stringResource(repeatLabel),
                onClick = { onEvent(PlayerEvent.CycleRepeat) },
            )
        }

        Spacer(Modifier.height(8.dp))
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
                        SleepTimerState.EndOfTrack ->
                            stringResource(R.string.sleep_timer_end_of_track_short)
                        SleepTimerState.Off -> stringResource(R.string.sleep_timer)
                    }
                },
                onClick = { showSleepSheet = true },
                modifier = Modifier.weight(1f),
            )
            PlayerActionButton(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                active = showUpNext,
                contentDescription = stringResource(R.string.up_next),
                label = if (showActionLabels) stringResource(R.string.up_next) else null,
                onClick = { showUpNext = true },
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
                onClick = { toggleFavouriteWithUndo() },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.weight(1f))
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
                            onStartMinutes(customMinutes!! * 60_000L)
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

/**
 * Seekable progress: follows the live position flow, but while dragging it
 * shows the preview position instead and only seeks on release. Duration 0
 * disables the slider and shows "--:--". Drag state resets per track.
 */
@Composable
private fun ProgressSection(
    songId: Long,
    durationMs: Long,
    positionMs: State<Long>,
    isBuffering: Boolean,
    onSeek: (Long) -> Unit,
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
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (duration > 0) formatDuration(shown.toLong())
                else stringResource(R.string.unknown_duration),
            )
            if (isBuffering) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }
        Text(
            if (duration > 0) formatDuration(duration)
            else stringResource(R.string.unknown_duration),
        )
    }
}
