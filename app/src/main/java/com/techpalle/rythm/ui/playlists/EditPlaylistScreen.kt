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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset

private val EditPlaylistRowHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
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
    val density = LocalDensity.current
    val rowHeightPx = with(density) { EditPlaylistRowHeight.toPx() }
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var description by remember(playlist.id) { mutableStateOf(playlist.description) }
    var artworkUri by remember(playlist.id) { mutableStateOf(playlist.artworkUri) }
    var items by remember(playlist.id) { mutableStateOf<List<PlaylistSong>>(emptyList()) }
    var originalItems by remember(playlist.id) { mutableStateOf<List<PlaylistSong>>(emptyList()) }
    var initialized by remember(playlist.id) { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cancel_edit),
                        )
                    }
                },
                title = { Text(stringResource(R.string.edit_playlist)) },
                actions = {
                    TextButton(
                        onClick = {
                            onSave(
                                name.trim(),
                                description,
                                artworkUri,
                                items,
                            )
                        },
                        enabled = canSave,
                    ) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 16.dp + LocalMiniPlayerInset.current,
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
                        label = { Text(stringResource(R.string.playlist_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.playlist_description)) },
                        placeholder = { Text(stringResource(R.string.playlist_description_placeholder)) },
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
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.edit_playlist_count, items.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!initialized && playlist.songCount > 0) {
                item {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            itemsIndexed(
                items = items,
                key = { _, item -> item.itemId },
            ) { index, item ->
                EditPlaylistRow(
                    item = item,
                    song = songById(item.songId),
                    rowHeightPx = rowHeightPx,
                    onMove = { steps ->
                        val target = (index + steps).coerceIn(0, items.lastIndex)
                        if (target != index) {
                            items = PlaylistEditLogic.move(items, index, target)
                        }
                    },
                    onRemove = {
                        items = PlaylistEditLogic.remove(items, item.itemId)
                    },
                )
            }

            if (initialized && items.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.edit_playlist_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.delete_playlist),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDeleteDialog = true }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_playlist_confirm_title)) },
            text = { Text(stringResource(R.string.delete_playlist_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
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
            .padding(vertical = 4.dp),
    ) {
        if (artworkUri != null) {
            AsyncImage(
                model = artworkUri,
                contentDescription = stringResource(R.string.playlist_cover),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
            )
        } else {
            PlaylistCollage(
                songs = songs,
                songById = songById,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
        IconButton(
            onClick = onPickArtwork,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = stringResource(R.string.change_playlist_cover),
                modifier = Modifier.size(20.dp),
            )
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
            Row(Modifier.fillMaxWidth()) {
                repeat(2) { column ->
                    val index = row * 2 + column
                    val song = songs.getOrNull(index)
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (song == null) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            val artwork = songById(song.songId)?.artworkUri
                            if (artwork != null) {
                                AsyncImage(
                                    model = artwork,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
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
    rowHeightPx: Float,
    onMove: (steps: Int) -> Unit,
    onRemove: () -> Unit,
) {
    var dragOffset by remember(item.itemId) { mutableStateOf(0f) }
    val dragModifier = Modifier.pointerInput(item.itemId) {
        detectVerticalDragGestures(
            onDragStart = { },
            onDragEnd = {
                val steps = (dragOffset / rowHeightPx).roundToInt()
                if (steps != 0) onMove(steps)
            },
            onDragCancel = { },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                dragOffset += dragAmount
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
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            val artwork = song?.artworkUri
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.Center),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(item.artist.ifBlank { stringResource(R.string.unknown_artist) })
                    append(" · ")
                    append(formatDuration(item.durationMs))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .then(dragModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = stringResource(R.string.reorder_row, item.title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = stringResource(R.string.remove_from_playlist),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}