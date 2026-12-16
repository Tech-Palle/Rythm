package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlin.math.abs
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
private val UpNextAutoScrollEdge = 56.dp
private val UpNextAutoScrollMaxSpeed = 720.dp
private val UpNextGrabberWidth = 32.dp
private val UpNextGrabberHeight = 4.dp
private val UpNextHeaderGap = 8.dp
private val UpNextBadgePadding = 12.dp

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
                        .size(width = UpNextGrabberWidth, height = UpNextGrabberHeight)
                        .clip(CircleShape)
                        .background(CinemaTokens.UpNextGrabber),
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
            val listState = rememberLazyListState()
            val density = LocalDensity.current
            val reorder = remember(listState) {
                UpNextReorderController(
                    listState = listState,
                    defaultStridePx = with(density) { (UpNextRowHeight + UpNextGap).toPx() },
                )
            }
            // Refresh the controller's view of the current queue on every
            // composition; the gesture coroutine keeps the same instance.
            reorder.itemCount = upcoming.size
            reorder.onMove = { fromPosition, toPosition ->
                val source = upcoming.getOrNull(fromPosition)?.first
                val destination = upcoming.getOrNull(toPosition)?.first
                if (source != null && destination != null && source != destination) {
                    onEvent(PlayerEvent.MoveQueueItem(from = source, to = destination))
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = UpNextListMaxHeight)
                    .onGloballyPositioned { coordinates ->
                        reorder.listTopPx = coordinates.positionInRoot().y
                        reorder.listHeightPx = coordinates.size.height.toFloat()
                    },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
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
                                position = position,
                                reorder = reorder,
                                canDrag = canDrag,
                                onClick = { onEvent(PlayerEvent.JumpToQueue(queueIndex)) },
                                onRemove = { onEvent(PlayerEvent.RemoveQueueItem(queueIndex)) },
                            )
                        }
                    }
                }
            }
            UpNextAutoScroll(reorder = reorder, listState = listState)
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
            Spacer(Modifier.width(UpNextHeaderGap))
            // The badge owns the whole middle area: weighted spacers on both
            // sides used to squeeze it until the label was ellipsized early.
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                UpNextBadge()
            }
            Spacer(Modifier.width(UpNextHeaderGap))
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = UpNextBadgePadding,
                vertical = 4.dp,
            ),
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
                .clip(RoundedCornerShape(UpNextCardCorner))
                .background(CinemaTokens.UpNextSurfaceHigh)
                // Inner padding: the fill and rounded corners stay outside the
                // content instead of the content touching the card edges.
                .padding(UpNextCardPadding),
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
    position: Int,
    reorder: UpNextReorderController,
    canDrag: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val uid = entry.uid
    val dragActive = reorder.draggingUid != null
    val isDragging = reorder.draggingUid == uid
    val settling = reorder.settleUid == uid
    val animations = rememberAnimationsEnabled()
    val density = LocalDensity.current
    val stridePx = reorder.stridePx

    // Rows between the lifted row and the drop target slide out of the way.
    // On drop, dragActive flips false in the same composition as the queue
    // update, so every shift resets instantly to zero while the rows take
    // their new layout slots — no double-move and no snap-back.
    val shiftTarget = if (!dragActive || isDragging) {
        0f
    } else {
        UpNextReorderLogic.neighbourShiftPx(
            position = position,
            from = reorder.from,
            target = reorder.target,
            stridePx = stridePx,
        )
    }
    val shift by animateFloatAsState(
        targetValue = shiftTarget,
        animationSpec = if (dragActive && animations) {
            RythmMotion.queueReorderShift
        } else {
            snap()
        },
        label = "upNextQueueShift",
    )

    // The lifted row keeps its last sub-row offset while the queue update is
    // applied, then settles under the finger instead of jumping. Seeding the
    // Animatable from the drop offset avoids a one-frame jump to zero first.
    val settleOffset = remember(settling) {
        Animatable(if (settling) reorder.settleFromPx else 0f)
    }
    LaunchedEffect(settling) {
        if (settling) {
            settleOffset.animateTo(
                targetValue = 0f,
                animationSpec = if (animations) RythmMotion.queueReorderSettle else snap(),
            )
            reorder.clearSettle(uid)
        }
    }

    val lift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = if (animations) RythmMotion.queueReorderLift else snap(),
        label = "upNextQueueLift",
    )
    val translation = when {
        isDragging -> reorder.dragOffsetPx
        settling -> settleOffset.value
        else -> 0f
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

    // Translate the whole row so reordering never exposes what is behind it.
    Box(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, (translation + shift).roundToInt()) }
            .then(if (isDragging) Modifier.zIndex(2f) else Modifier),
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            // No coral swipe surface: it showed as orange corners around the
            // rounded rows even at rest. Swipe-to-remove still works.
            backgroundContent = {},
        ) {
            QueueRow(
                entry = entry,
                showHandle = canDrag,
                lift = lift,
                isDragging = isDragging,
                onClick = onClick,
                reorder = reorder,
                position = position,
                elevationPx = with(density) { RythmMotion.queueReorderElevation.toPx() },
            )
        }
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    showHandle: Boolean,
    lift: Float,
    isDragging: Boolean,
    onClick: () -> Unit,
    reorder: UpNextReorderController,
    position: Int,
    elevationPx: Float,
) {
    val shape = RoundedCornerShape(UpNextRowCorner)
    val rowBackground = if (isDragging) CinemaTokens.UpNextSurfaceHigh else CinemaTokens.UpNextRowSurface
    Row(
        Modifier
            .fillMaxWidth()
            // Fixed height keeps every row identical; the title may use two
            // lines and the artist/duration one, and longer text ellipsizes.
            .height(UpNextRowHeight)
            .graphicsLayer {
                shadowElevation = lift * elevationPx
                this.shape = shape
                clip = false
            }
            .scale(1f + (RythmMotion.QUEUE_REORDER_LIFT_SCALE - 1f) * lift)
            .clip(shape)
            .background(rowBackground)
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
                // Single line: artist · duration, truncated when the artist
                // name is long, so every row stays three lines at most.
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (showHandle) {
            val handleRootY = remember { RootYHolder() }
            Box(
                Modifier
                    .size(UpNextHandle)
                    .clip(RoundedCornerShape(8.dp))
                    .onGloballyPositioned { coordinates ->
                        handleRootY.y = coordinates.positionInRoot().y
                    }
                    .pointerInput(position) {
                        detectQueueReorderDrag(reorder, entry.uid, position, handleRootY)
                    },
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

/** Plain holder written by layout and read by the gesture coroutine. */
private class RootYHolder {
    var y = 0f
}

/**
 * One drag state shared by the list and every row. The lifted row, the rows
 * displaced around it and the final drop all read the same [target], so a
 * movement cannot be committed to a different position than the one shown.
 */
private class UpNextReorderController(
    private val listState: LazyListState,
    private val defaultStridePx: Float,
) {
    var itemCount by mutableIntStateOf(0)
    var onMove: (fromPosition: Int, toPosition: Int) -> Unit = { _, _ -> }

    var draggingUid by mutableStateOf<String?>(null)
        private set
    var from by mutableIntStateOf(0)
        private set
    var target by mutableIntStateOf(0)
        private set
    var dragOffsetPx by mutableFloatStateOf(0f)
        private set
    var settleUid by mutableStateOf<String?>(null)
        private set
    var settleFromPx by mutableFloatStateOf(0f)
        private set
    var stridePx by mutableFloatStateOf(defaultStridePx)
        private set

    // Root-coordinate viewport bounds. Plain fields: written from layout,
    // read only by the gesture/auto-scroll coroutines.
    var listTopPx = 0f
    var listHeightPx = 0f

    private var pointerY = 0f
    private var startContentY = 0f

    /**
     * Measures row + gap from the list's current layout. Called only from the
     * gesture/auto-scroll coroutines: LazyListState.layoutInfo must not be read
     * in composition (it changes on every scroll).
     */
    private fun measureStridePx(): Float {
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.size >= 2) {
            val distance = (visible[1].offset - visible[0].offset).toFloat()
            if (distance > 0f) return distance
        }
        return defaultStridePx
    }

    private fun contentScrollPx(): Float =
        listState.firstVisibleItemIndex * stridePx +
            listState.firstVisibleItemScrollOffset

    fun start(uid: String, position: Int, pointerYRoot: Float) {
        settleUid = null
        stridePx = measureStridePx()
        draggingUid = uid
        from = position.coerceIn(0, maxOf(0, itemCount - 1))
        target = from
        pointerY = pointerYRoot
        startContentY = pointerYRoot - listTopPx + contentScrollPx()
        dragOffsetPx = 0f
    }

    fun update(pointerYRoot: Float) {
        if (draggingUid == null) return
        pointerY = pointerYRoot
        refresh()
    }

    /** Recomputes finger offset and target, including after an auto-scroll step. */
    fun refresh() {
        if (draggingUid == null) return
        stridePx = measureStridePx()
        val travel = (pointerY - listTopPx + contentScrollPx()) - startContentY
        target = UpNextReorderLogic.targetPosition(from, travel, stridePx, itemCount)
        dragOffsetPx = UpNextReorderLogic.clampedTravel(travel, from, stridePx, itemCount)
    }

    fun finish() {
        val uid = draggingUid ?: return
        val destination = target
        settleFromPx = UpNextReorderLogic.settleOffsetPx(
            travelPx = dragOffsetPx,
            stridePx = stridePx,
            from = from,
            target = destination,
        )
        draggingUid = null
        settleUid = uid
        if (destination != from) onMove(from, destination)
    }

    fun cancel() {
        val uid = draggingUid ?: return
        draggingUid = null
        settleUid = uid
        settleFromPx = dragOffsetPx
    }

    fun clearSettle(uid: String) {
        if (settleUid == uid) settleUid = null
    }

    fun isDragging(uid: String): Boolean = draggingUid == uid

    fun autoScrollDelta(dtSeconds: Float, edgePx: Float, maxSpeedPx: Float): Float {
        if (draggingUid == null || listHeightPx <= 0f || edgePx <= 0f) return 0f
        val y = pointerY - listTopPx
        val speed = when {
            y < edgePx && listState.canScrollBackward ->
                -(1f - (y / edgePx).coerceIn(0f, 1f)) * maxSpeedPx
            y > listHeightPx - edgePx && listState.canScrollForward ->
                ((y - (listHeightPx - edgePx)) / edgePx).coerceIn(0f, 1f) * maxSpeedPx
            else -> 0f
        }
        return speed * dtSeconds
    }
}

/**
 * Vertical drag starts on the handle only. Below touch slop nothing is
 * consumed, so tapping still jumps to the track and horizontal swipes still
 * reach SwipeToDismissBox. Once vertical slop is crossed, every change is
 * consumed so no other detector competes for the gesture.
 */
private suspend fun PointerInputScope.detectQueueReorderDrag(
    reorder: UpNextReorderController,
    uid: String,
    position: Int,
    handleRootY: RootYHolder,
) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startX = down.position.x
        val startY = down.position.y
        var vertical = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = change.position.x - startX
                val dy = change.position.y - startY
                if (abs(dx) >= touchSlop || abs(dy) >= touchSlop) {
                    vertical = abs(dy) > abs(dx)
                    break
                }
            }
            if (!vertical) return@awaitEachGesture
            reorder.start(uid, position, handleRootY.y + startY)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                reorder.update(handleRootY.y + change.position.y)
                if (!change.pressed) break
            }
            reorder.finish()
        } finally {
            if (reorder.isDragging(uid)) reorder.cancel()
        }
    }
}

/** Frame-driven auto-scroll while a row is held near a list boundary. */
@Composable
private fun UpNextAutoScroll(
    reorder: UpNextReorderController,
    listState: LazyListState,
) {
    val dragging = reorder.draggingUid != null
    val density = LocalDensity.current
    LaunchedEffect(reorder, dragging) {
        if (!dragging) return@LaunchedEffect
        val edgePx = with(density) { UpNextAutoScrollEdge.toPx() }
        val maxSpeedPx = with(density) { UpNextAutoScrollMaxSpeed.toPx() }
        var lastFrame = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrame != 0L) {
                    val dt = (frameTimeNanos - lastFrame) / 1_000_000_000f
                    val delta = reorder.autoScrollDelta(dt, edgePx, maxSpeedPx)
                    if (delta != 0f) {
                        listState.dispatchRawDelta(delta)
                        reorder.refresh()
                    }
                }
                lastFrame = frameTimeNanos
            }
        }
    }
}
