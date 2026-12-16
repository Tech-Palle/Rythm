package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.QueueEntry
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.components.EqualizerIndicator
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlin.math.roundToInt

private val UpNextHorizontal = 20.dp
private val UpNextTop = 20.dp
private val UpNextBottom = 16.dp
private val UpNextGap = 8.dp
private val UpNextRowHeight = 60.dp
private val UpNextRowCorner = 12.dp
private val UpNextArt = 44.dp
private val UpNextHandle = 48.dp
private val UpNextHeaderButton = 48.dp
private val UpNextPlayButton = 48.dp
private val UpNextCardPadding = 8.dp
private val UpNextCardCorner = 12.dp
private val UpNextArtCorner = 6.dp
private val UpNextSheetCorner = 24.dp
private val UpNextListMaxHeight = 440.dp

/**
 * Up Next sheet: header with back/offline-queue badge/shuffle, a Now Playing
 * card with play/pause and quality metadata, then upcoming rows in real
 * playback order. Tap jumps, swipe removes, drag reorders (shuffle off only).
 *
 * The design's dark palette is used; the existing sheet behaviours are kept.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpNextSheet(
    state: PlayerUiState,
    onEvent: (PlayerEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val queue = state.queue
    val currentEntry = queue.getOrNull(state.currentIndex)
    val currentSong = state.currentSong
    val upcoming = UpNextLogic.upcomingIndices(
        currentIndex = state.currentIndex,
        queueSize = queue.size,
        playbackOrder = state.playbackOrder,
        repeat = state.repeat,
    ).mapNotNull { queueIndex -> queue.getOrNull(queueIndex)?.let { queueIndex to it } }
    val canDrag = !state.shuffle
    val sheetShape = RoundedCornerShape(
        topStart = UpNextSheetCorner,
        topEnd = UpNextSheetCorner,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = sheetShape,
        containerColor = CinemaTokens.UpNextBackground,
        contentColor = CinemaTokens.UpNextText,
        dragHandle = null,
        sheetMaxWidth = 448.dp,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = UpNextHorizontal,
                    end = UpNextHorizontal,
                    top = UpNextTop,
                    bottom = UpNextBottom,
                ),
        ) {
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 10.dp, height = 1.dp)
                        .clip(CircleShape)
                        .background(CinemaTokens.UpNextBorder.copy(alpha = 0.6f)),
                )
            }
            Spacer(Modifier.height(4.dp))
            UpNextHeader(
                onDismiss = onDismiss,
                shuffle = state.shuffle,
                onToggleShuffle = { onEvent(PlayerEvent.ToggleShuffle) },
            )
            Spacer(Modifier.height(12.dp))
            NowPlayingCard(
                currentSong = currentSong,
                currentEntry = currentEntry,
                isPlaying = state.isPlaying,
                onTogglePlayPause = { onEvent(PlayerEvent.TogglePlayPause) },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.up_next),
                style = CinemaTokens.UpNextHeading,
                color = CinemaTokens.UpNextText,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = UpNextListMaxHeight),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(UpNextGap),
            ) {
                if (upcoming.isEmpty()) {
                    item(key = "empty") {
                        EmptyUpNext(hasQueue = queue.isNotEmpty())
                    }
                } else {
                    itemsIndexed(
                        upcoming,
                        key = { _, pair -> pair.second.uid },
                    ) { position, (queueIndex, entry) ->
                        DismissibleQueueRow(
                            entry = entry,
                            canDrag = canDrag,
                            onClick = { onEvent(PlayerEvent.JumpToQueue(queueIndex)) },
                            onRemove = { onEvent(PlayerEvent.RemoveQueueItem(queueIndex)) },
                            onMove = { steps ->
                                val targetPosition = (position + steps).coerceIn(upcoming.indices)
                                if (targetPosition != position) {
                                    onEvent(
                                        PlayerEvent.MoveQueueItem(
                                            from = queueIndex,
                                            to = upcoming[targetPosition].first,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = null,
                    tint = CinemaTokens.UpNextGrabber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (canDrag) {
                        stringResource(R.string.up_next_drag_tip)
                    } else {
                        stringResource(R.string.up_next_drag_tip_shuffled)
                    },
                    style = CinemaTokens.UpNextTip,
                    color = CinemaTokens.UpNextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UpNextHeader(
    onDismiss: () -> Unit,
    shuffle: Boolean,
    onToggleShuffle: () -> Unit,
) {
    val fontScale = LocalConfiguration.current.fontScale
    if (fontScale < 1.3f) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UpNextIconButton(
                icon = Icons.Filled.KeyboardArrowDown,
                label = stringResource(R.string.up_next_back),
                onClick = onDismiss,
            )
            Spacer(Modifier.weight(1f))
            UpNextBadge(Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            UpNextIconButton(
                icon = Icons.Filled.Shuffle,
                label = stringResource(R.string.up_next_shuffle),
                onClick = onToggleShuffle,
                active = shuffle,
                stateDescription = if (shuffle) {
                    stringResource(R.string.shuffle_on)
                } else {
                    stringResource(R.string.shuffle_off)
                },
            )
        }
    } else {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UpNextIconButton(
                        icon = Icons.Filled.KeyboardArrowDown,
                        label = stringResource(R.string.up_next_back),
                        onClick = onDismiss,
                    )
                    Spacer(Modifier.weight(1f))
                    UpNextIconButton(
                        icon = Icons.Filled.Shuffle,
                        label = stringResource(R.string.up_next_shuffle),
                        onClick = onToggleShuffle,
                        active = shuffle,
                        stateDescription = if (shuffle) {
                            stringResource(R.string.shuffle_on)
                        } else {
                            stringResource(R.string.shuffle_off)
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
                UpNextBadge(Modifier.fillMaxWidth())
            }
        }
}

@Composable
private fun UpNextBadge(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(9999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(CinemaTokens.UpNextHeaderFill)
            .border(1.dp, CinemaTokens.UpNextHeaderBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.up_next_badge),
            style = CinemaTokens.UpNextSubtitle,
            color = CinemaTokens.UpNextText.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun UpNextIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    stateDescription: String? = null,
) {
    val background = if (active) {
        CinemaTokens.UpNextSurfaceHigh
    } else {
        CinemaTokens.UpNextHeaderFill
    }
    val tint = if (active) CinemaTokens.UpNextCoral else CinemaTokens.UpNextText

    Box(
        modifier = Modifier
            .size(UpNextHeaderButton)
                        .clip(CircleShape)
            .background(background)
            .border(1.dp, CinemaTokens.UpNextHeaderBorder, CircleShape)
            .semantics {
                if (stateDescription != null) {
                    this.stateDescription = stateDescription
                }
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun NowPlayingCard(
    currentSong: Song?,
    currentEntry: QueueEntry?,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
) {
    val title = if (currentSong == null && currentEntry == null) {
            stringResource(R.string.unknown_track)
        } else {
            currentSong?.title?.takeIf { it.isNotBlank() }
                ?: currentEntry?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.unknown_track)
        }
        val albumOrArtist = if (currentSong == null && currentEntry == null) {
            stringResource(R.string.up_next_idle_subtitle)
        } else {
            currentSong?.album?.takeIf { it.isNotBlank() }
                ?: currentSong?.artist?.takeIf { it.isNotBlank() }
                ?: currentEntry?.artist?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.unknown_artist)
        }
        val duration = if (currentSong == null && currentEntry == null) {
            0L
        } else {
            currentSong?.durationMs ?: currentEntry?.durationMs ?: 0L
        }
        val durationText = if (duration > 0) formatDuration(duration) else ""
        val quality = if (currentSong == null && currentEntry == null) {
            null
        } else {
            qualityLabel(currentSong)
        }
    val subtitle = buildString {
        append(albumOrArtist)
        if (durationText.isNotEmpty()) {
            append(" · ").append(durationText)
        }
        if (quality != null) {
            append(" · ").append(quality)
        }
    }

    Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.now_playing),
                    style = CinemaTokens.UpNextLabel,
                    color = CinemaTokens.UpNextCoral,
                )
                Spacer(Modifier.width(4.dp))
                EqualizerIndicator(
                    isPlaying = isPlaying,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
            Modifier
                .fillMaxWidth()
                .padding(UpNextCardPadding)
                .clip(RoundedCornerShape(UpNextCardCorner))
                .background(CinemaTokens.UpNextSurfaceHigh)
                .border(
                    1.dp,
                    CinemaTokens.UpNextBorder,
                    RoundedCornerShape(UpNextCardCorner),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(UpNextArtCorner))
                    .background(CinemaTokens.UpNextSurface),
            ) {
                val artwork = currentSong?.artworkUri
                if (artwork != null) {
                    AsyncImage(
                        model = artwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    EqualizerIndicator(
                        isPlaying = isPlaying,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = CinemaTokens.UpNextTitle,
                    color = CinemaTokens.UpNextText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = CinemaTokens.UpNextSubtitle,
                    color = CinemaTokens.UpNextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
                        if (currentSong != null || currentEntry != null) {
                            Spacer(Modifier.width(8.dp))
                            PlayPauseButton(
                                isPlaying = isPlaying,
                                onClick = onTogglePlayPause,
                            )
                        }
        }
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val animations = rememberAnimationsEnabled()
        val scale by animateFloatAsState(
            targetValue = if (pressed && animations) 0.95f else 1f,
            animationSpec = tween(durationMillis = 100),
            label = "upNextPlayScale",
        )

    Box(
        Modifier
            .size(UpNextPlayButton)
                        .scale(scale)
            .clip(CircleShape)
            .background(CinemaTokens.UpNextPlayFill)
            .border(2.dp, CinemaTokens.UpNextPlayRing, CircleShape)
            .clickable(
                            interactionSource = interactionSource,
                            onClick = onClick,
                        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) {
                stringResource(R.string.up_next_pause_track)
            } else {
                stringResource(R.string.up_next_play_track)
            },
            tint = Color.White,
            modifier = Modifier.size(32.dp),
        )
    }
}

private fun qualityLabel(song: Song?): String? {
    val bitrate = song?.bitrateKbps ?: 0
    if (bitrate <= 0) return null
    val mime = song?.mimeType.orEmpty()
    val format = when {
        mime.contains("flac", ignoreCase = true) -> "FLAC"
        mime.contains("ogg", ignoreCase = true) -> "OGG"
        mime.contains("wav", ignoreCase = true) -> "WAV"
        mime.contains("aac", ignoreCase = true) -> "AAC"
        mime.contains("mp3", ignoreCase = true) -> "MP3"
        else -> null
    }
    return if (format != null) "$format $bitrate kbps" else "$bitrate kbps"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DismissibleQueueRow(
    entry: QueueEntry,
    canDrag: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMove: (steps: Int) -> Unit,
) {
    var dragOffsetY by remember(entry.uid) { mutableFloatStateOf(0f) }
    var dragging by remember(entry.uid) { mutableStateOf(false) }
    val density = LocalDensity.current
    var rowHeightPx by remember(entry.uid) {
        mutableFloatStateOf(with(density) { UpNextRowHeight.toPx() })
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )

    val dragModifier = if (canDrag) {
        Modifier.pointerInput(entry.uid) {
            detectVerticalDragGestures(
                onDragStart = { dragging = true },
                onDragEnd = {
                    dragging = false
                    val steps = (dragOffsetY / rowHeightPx).roundToInt()
                    dragOffsetY = 0f
                    if (steps != 0) onMove(steps)
                },
                onDragCancel = {
                    dragging = false
                    dragOffsetY = 0f
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    dragOffsetY += dragAmount
                },
            )
        }
    } else {
        Modifier
    }

    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { rowHeightPx = it.height.toFloat() }
            .clip(RoundedCornerShape(UpNextRowCorner)),
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            backgroundContent = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(CinemaTokens.UpNextDestructive),
                )
            },
        ) {
            QueueRow(
                entry = entry,
                showHandle = canDrag,
                dragOffsetY = dragOffsetY,
                isDragging = dragging,
                onClick = onClick,
                dragModifier = dragModifier,
            )
        }
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    showHandle: Boolean,
    dragOffsetY: Float,
    isDragging: Boolean,
    onClick: () -> Unit,
    dragModifier: Modifier,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = UpNextRowHeight)
            .offset { IntOffset(0, dragOffsetY.roundToInt()) }
            .then(if (isDragging) Modifier.zIndex(1f) else Modifier)
            .clip(RoundedCornerShape(UpNextRowCorner))
            .background(CinemaTokens.UpNextRowSurface)
            .border(1.dp, CinemaTokens.UpNextBorder, RoundedCornerShape(UpNextRowCorner))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(UpNextArt)
                .clip(RoundedCornerShape(UpNextArtCorner))
                .background(CinemaTokens.UpNextSurface),
        ) {
            if (entry.artworkUri != null) {
                AsyncImage(
                    model = entry.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = CinemaTokens.UpNextMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.Center),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = CinemaTokens.UpNextQueueTitle,
                color = CinemaTokens.UpNextText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(entry.artist.ifBlank { stringResource(R.string.unknown_artist) })
                    append(" · ")
                    append(formatDuration(entry.durationMs))
                },
                style = CinemaTokens.UpNextQueueSubtitle,
                color = CinemaTokens.UpNextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (showHandle) {
            Box(
                Modifier
                    .size(UpNextHandle)
                                        .clip(RoundedCornerShape(8.dp))
                    .then(dragModifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = stringResource(R.string.reorder_row, entry.title),
                    tint = CinemaTokens.UpNextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyUpNext(hasQueue: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(UpNextCardCorner))
                .background(CinemaTokens.UpNextSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = CinemaTokens.UpNextMuted,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.nothing_up_next),
            style = CinemaTokens.UpNextQueueTitle,
            color = CinemaTokens.UpNextText,
        )
        if (hasQueue) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.up_next_empty_body),
                style = CinemaTokens.UpNextQueueSubtitle,
                color = CinemaTokens.UpNextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
