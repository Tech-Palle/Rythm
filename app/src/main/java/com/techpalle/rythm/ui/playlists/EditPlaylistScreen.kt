package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

private val EditPlaylistRowHeight = 64.dp

@Composable
fun EditPlaylistScreen(
    playlist: Playlist,
    songs: List<PlaylistSong>,
    songById: (Long) -> Song?,
    onSave: (name: String, description: String, artworkUri: String?, items: List<PlaylistSong>) -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var description by remember(playlist.id) { mutableStateOf(playlist.description) }
    var artworkUri by remember(playlist.id) { mutableStateOf(playlist.artworkUri) }
    var items by remember(playlist.id) { mutableStateOf<List<PlaylistSong>>(emptyList()) }
    var originalItems by remember(playlist.id) { mutableStateOf<List<PlaylistSong>>(emptyList()) }
    var initialized by remember(playlist.id) { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val defaultStridePx = with(androidx.compose.ui.platform.LocalDensity.current) {
        (EditPlaylistRowHeight + 20.dp).toPx()
    }
    val reorder = remember(listState, defaultStridePx) {
        EditReorderState(listState, defaultStridePx)
    }
    reorder.itemCount = items.size
    reorder.onMove = { from, to ->
        if (from != to) items = PlaylistEditLogic.move(items, from, to)
    }
    EditReorderAutoScroll(
        reorder = reorder,
        listState = listState,
        edgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() },
        maxSpeedPx = with(androidx.compose.ui.platform.LocalDensity.current) { 480.dp.toPx() },
    )

    LaunchedEffect(playlist.id, songs) {
        if (!initialized && (songs.isNotEmpty() || playlist.songCount == 0)) {
            name = playlist.name
            description = playlist.description
            artworkUri = playlist.artworkUri
            items = songs
            originalItems = songs
            initialized = true
        }
    }

    val artworkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { artworkUri = it.toString() }
    }

    val canSave = initialized && PlaylistEditLogic.canSave(
        originalName = playlist.name,
        originalDescription = playlist.description,
        originalArtworkUri = playlist.artworkUri,
        originalItemIds = originalItems.map { it.itemId },
        name = name,
        description = description,
        artworkUri = artworkUri,
        items = items,
    )

    Column(
        modifier
            .fillMaxSize()
            .background(screenPalette().background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(screenPalette().surface)
                    .border(1.dp, screenPalette().glassBorder, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cancel_edit),
                    tint = screenPalette().primaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.edit_playlist),
                style = StitchType.screenTitle,
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StitchSavePill(
                enabled = canSave,
                onClick = {
                    onSave(
                        name.trim(),
                        description,
                        artworkUri,
                        items,
                    )
                },
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    reorder.listTopPx = coordinates.positionInRoot().y
                    reorder.listHeightPx = coordinates.size.height.toFloat()
                }
                .bottomOverscrollStretch(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = listBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                EditIdentity(
                    artworkUri = artworkUri,
                    songs = items,
                    songById = songById,
                    onPickArtwork = {
                        artworkPicker.launch(PickVisualMediaRequest())
                    },
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = {
                            Text(
                                stringResource(R.string.playlist_name),
                                style = StitchType.label,
                                color = screenPalette().secondaryText,
                            )
                        },
                        textStyle = StitchType.body.copy(color = screenPalette().primaryText),
                        colors = stitchEditFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = {
                            Text(
                                stringResource(R.string.playlist_description),
                                style = StitchType.label,
                                color = screenPalette().secondaryText,
                            )
                        },
                        placeholder = {
                            Text(
                                stringResource(R.string.playlist_description_placeholder),
                                style = StitchType.body,
                                color = screenPalette().mutedText,
                            )
                        },
                        textStyle = StitchType.body.copy(color = screenPalette().primaryText),
                        colors = stitchEditFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.playlist_tracks),
                        style = StitchType.sectionTitle,
                        color = screenPalette().primaryText,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.edit_playlist_count, items.size),
                        style = StitchType.meta,
                        color = screenPalette().secondaryText,
                    )
                }
            }

            if (!initialized && playlist.songCount > 0) {
                item {
                    Text(
                        text = stringResource(R.string.loading),
                        style = StitchType.body,
                        color = screenPalette().secondaryText,
                    )
                }
            }

            itemsIndexed(
                items = items,
                key = { _, item -> item.itemId },
            ) { index, item ->
                EditReorderRow(
                    item = item,
                    position = index,
                    reorder = reorder,
                ) {
                    EditPlaylistRow(
                        item = item,
                        song = songById(item.songId),
                        reorder = reorder,
                        position = index,
                        onRemove = {
                            items = PlaylistEditLogic.remove(items, item.itemId)
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            if (initialized && items.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.edit_playlist_empty),
                        style = StitchType.body,
                        color = screenPalette().secondaryText,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }

            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(screenPalette().danger.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            screenPalette().danger.copy(alpha = 0.5f),
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { showDeleteDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.delete_playlist),
                        style = StitchType.label,
                        color = screenPalette().danger,
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = screenPalette().surface,
            title = {
                Text(
                    stringResource(R.string.delete_playlist_confirm_title),
                    style = StitchType.sectionTitle,
                    color = screenPalette().primaryText,
                )
            },
            text = {
                Text(
                    stringResource(R.string.delete_playlist_confirm_body),
                    style = StitchType.body,
                    color = screenPalette().secondaryText,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text(stringResource(R.string.delete), color = screenPalette().danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel), color = screenPalette().secondaryText)
                }
            },
        )
    }
}

/** Coral Save pill that preserves the original enabled/disabled behaviour. */
@Composable
private fun StitchSavePill(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) screenPalette().accent else screenPalette().surface)
            .border(
                1.dp,
                if (enabled) screenPalette().accent else screenPalette().glassBorder,
                RoundedCornerShape(999.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.save),
            style = StitchType.label,
            color = if (enabled) screenPalette().onAccent else screenPalette().mutedText,
            maxLines = 1,
        )
    }
}

@Composable
private fun EditIdentity(
    artworkUri: String?,
    songs: List<PlaylistSong>,
    songById: (Long) -> Song?,
    onPickArtwork: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(180.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(screenPalette().surfaceHigh)
                    .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(16.dp)),
            ) {
                if (artworkUri != null) {
                    SongArtwork(
                        artworkUri = artworkUri,
                        contentDescription = stringResource(R.string.playlist_cover),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    PlaylistCollage(
                        songs = songs,
                        songById = songById,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(screenPalette().accent)
                    .border(1.dp, screenPalette().onAccent, CircleShape)
                    .clickable(onClick = onPickArtwork),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = stringResource(R.string.change_playlist_cover),
                    tint = screenPalette().onAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaylistCollage(
    songs: List<PlaylistSong>,
    songById: (Long) -> Song?,
    modifier: Modifier,
) {
    Column(modifier = modifier) {
        repeat(2) { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                repeat(2) { column ->
                    val song = songs.getOrNull(row * 2 + column)
                    Box(Modifier.weight(1f)) {
                        SongArtwork(
                            artworkUri = song?.let { songById(it.songId)?.artworkUri },
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditPlaylistRow(
    item: PlaylistSong,
    song: Song?,
    reorder: EditReorderState,
    position: Int,
    onRemove: () -> Unit,
) {
    val handleRootY = remember(item.itemId) { mutableFloatStateOf(0f) }
    val dragModifier = Modifier
        .onGloballyPositioned { handleRootY.value = it.positionInRoot().y }
        .pointerInput(item.itemId) {
            detectVerticalDragGestures(
                onDragStart = { startPoint ->
                    reorder.start(item.itemId, position, handleRootY.value + startPoint.y)
                },
                onDragEnd = { reorder.finish() },
                onDragCancel = { reorder.cancel() },
                onVerticalDrag = { change, _ ->
                    change.consume()
                    reorder.update(handleRootY.value + change.position.y)
                },
            )
        }

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = EditPlaylistRowHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .then(dragModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = stringResource(R.string.reorder_row, item.title),
                tint = screenPalette().secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(screenPalette().surfaceHigh),
        ) {
            SongArtwork(
                artworkUri = song?.artworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = StitchType.rowTitle,
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(item.artist.ifBlank { stringResource(R.string.unknown_artist) })
                    append(" · ")
                    append(formatDuration(item.durationMs))
                },
                style = StitchType.meta,
                color = screenPalette().secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(screenPalette().surfaceHigh)
                .border(1.dp, screenPalette().glassBorder, CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = stringResource(R.string.remove_from_playlist),
                tint = screenPalette().danger,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun stitchEditFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = screenPalette().primaryText,
    unfocusedTextColor = screenPalette().primaryText,
    disabledTextColor = screenPalette().mutedText,
    focusedContainerColor = screenPalette().surfaceHigh,
    unfocusedContainerColor = screenPalette().surfaceHigh,
    disabledContainerColor = screenPalette().surface,
    focusedLabelColor = screenPalette().accent,
    unfocusedLabelColor = screenPalette().secondaryText,
    focusedPlaceholderColor = screenPalette().mutedText,
    unfocusedPlaceholderColor = screenPalette().mutedText,
    cursorColor = screenPalette().accent,
)
