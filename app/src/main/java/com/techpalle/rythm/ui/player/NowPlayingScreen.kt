package com.techpalle.rythm.ui.player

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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.playback.PlayerUiState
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
    onCollapse: () -> Unit = {},
    expandProgress: () -> Float = { 1f },
) {
    var showUpNext by rememberSaveable { mutableStateOf(false) }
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

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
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
            IconButton(onClick = { showUpNext = true }) {
                Icon(
                    imageVector = Icons.Filled.QueueMusic,
                    contentDescription = stringResource(R.string.up_next),
                )
            }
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
                onClick = { toggleFavouriteWithUndo() },
            )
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
