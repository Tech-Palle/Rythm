package com.techpalle.rythm.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.QueueEntry
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.components.EqualizerIndicator
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.CinemaTokens
import kotlin.math.roundToInt

private val ROW_HEIGHT = 64.dp
private val ROW_CORNER = 16.dp

/**
 * Up Next sheet: "Playing from …" header, the current track, then upcoming
 * rows in real playback order. Tap jumps, swipe removes, drag reorders
 * (shuffle off only — handled by hiding the handles and gating the moves).
 *
 * Restyled to the Cinema light sheet palette; behaviour is unchanged.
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
    val upcoming = UpNextLogic.upcomingIndices(
        currentIndex = state.currentIndex,
        queueSize = queue.size,
        playbackOrder = state.playbackOrder,
        repeat = state.repeat,
    ).mapNotNull { queueIndex -> queue.getOrNull(queueIndex)?.let { queueIndex to it } }
    val canDrag = !state.shuffle
    val sheetShape = RoundedCornerShape(
        topStart = CinemaTokens.RadiusSheet,
        topEnd = CinemaTokens.RadiusSheet,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = sheetShape,
        containerColor = CinemaTokens.SheetWhite,
        contentColor = CinemaTokens.SheetText,
        dragHandle = null,
        sheetMaxWidth = 448.dp,
    ) {
        Column(Modifier.fillMaxWidth().sheetOutline()) {
            Box(
                Modifier.padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = 24.dp,
                ),
            ) {
                SheetHeader(
                    title = stringResource(R.string.up_next),
                    onClose = onDismiss,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.playing_from, sourceLabel(state.queueSource)),
                style = CinemaTokens.QueueSubtitle,
                color = CinemaTokens.SheetMuted,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (currentEntry != null) {
                    item(key = "now-${currentEntry.uid}") {
                        Column {
                            SectionLabel(stringResource(R.string.now_playing))
                            QueueRow(
                                entry = currentEntry,
                                isCurrent = true,
                                isPlaying = state.isPlaying,
                                showHandle = false,
                                onClick = {},
                            )
                        }
                    }
                }
                if (upcoming.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.nothing_up_next),
                            style = CinemaTokens.QueueSubtitle,
                            color = CinemaTokens.SheetMuted,
                            modifier = Modifier.padding(8.dp),
                        )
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
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title,
        style = CinemaTokens.DockLabel,
        color = CinemaTokens.SheetMuted,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 6.dp),
    )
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
        mutableFloatStateOf(with(density) { ROW_HEIGHT.toPx() })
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
            .clip(RoundedCornerShape(ROW_CORNER)),
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            backgroundContent = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(CinemaTokens.Coral.copy(alpha = 0.18f)),
                )
            },
        ) {
            QueueRow(
                entry = entry,
                isCurrent = false,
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
    isCurrent: Boolean,
    isPlaying: Boolean = false,
    showHandle: Boolean,
    dragOffsetY: Float = 0f,
    isDragging: Boolean = false,
    onClick: () -> Unit,
    dragModifier: Modifier = Modifier,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .offset { IntOffset(0, dragOffsetY.roundToInt()) }
            .then(if (isDragging) Modifier.zIndex(1f) else Modifier)
            .clip(RoundedCornerShape(ROW_CORNER))
            .background(CinemaTokens.SheetBackground)
            .border(1.dp, CinemaTokens.SheetBorder, RoundedCornerShape(ROW_CORNER))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaTokens.SheetSurface),
                contentAlignment = Alignment.Center,
            ) {
                EqualizerIndicator(isPlaying = isPlaying)
            }
        } else if (entry.artworkUri != null) {
            AsyncImage(
                model = entry.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaTokens.SheetSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = CinemaTokens.SheetMuted,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = CinemaTokens.QueueTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = CinemaTokens.SheetText,
            )
            Text(
                text = entry.artist,
                style = CinemaTokens.QueueSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = CinemaTokens.SheetMuted,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatDuration(entry.durationMs),
            style = CinemaTokens.QueueDuration,
            color = CinemaTokens.SheetMuted,
        )
        if (showHandle) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = dragModifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = stringResource(R.string.reorder),
                    tint = CinemaTokens.SheetMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun sourceLabel(source: QueueSource): String = stringResource(
    when (source) {
        QueueSource.LIBRARY -> R.string.queue_source_library
        QueueSource.PLAYLIST -> R.string.queue_source_playlist
        QueueSource.ALBUM -> R.string.queue_source_album
        QueueSource.ARTIST -> R.string.queue_source_artist
        QueueSource.GENRE -> R.string.queue_source_genre
        QueueSource.FAVOURITES -> R.string.queue_source_favourites
        QueueSource.SEARCH -> R.string.queue_source_search
    },
)
