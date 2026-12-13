package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.ui.components.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbarHostState.showSnackbar(it)
            onEvent(PlaylistEvent.ClearSnackbar)
        }
    }
    val deletedMessage = stringResource(R.string.delete)
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(state.showUndo) {
        if (state.showUndo) {
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                onEvent(PlaylistEvent.UndoDelete)
            } else {
                onEvent(PlaylistEvent.DismissUndo)
            }
        }
    }

    if (state.selectedId != null) BackHandler { onEvent(PlaylistEvent.Back) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }

    val selectedPlaylist = state.playlists.firstOrNull { it.id == state.selectedId }

    val artworkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val id = state.selectedId
        if (id != null && uri != null) {
            onEvent(PlaylistEvent.SetArtwork(id, uri.toString()))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        selectedPlaylist?.name ?: stringResource(R.string.playlists_title),
                    )
                },
                actions = {
                    if (state.selectedId == null) {
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.create_playlist),
                            )
                        }
                        TextButton(
                            onClick = { onEvent(PlaylistEvent.ToggleView) },
                        ) {
                            Text(if (state.gridView) stringResource(R.string.list) else stringResource(R.string.grid))
                        }
                    } else {
                        IconButton(onClick = { renameTarget = selectedPlaylist }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.rename),
                            )
                        }
                        TextButton(onClick = {
                            onEvent(PlaylistEvent.SortSongs(state.selectedId))
                        }) {
                            Text(stringResource(R.string.sort_songs))
                        }
                        TextButton(onClick = {
                            onEvent(PlaylistEvent.RemoveDuplicates(state.selectedId))
                        }) {
                            Text(stringResource(R.string.remove_duplicates))
                        }
                        TextButton(onClick = {
                            artworkLauncher.launch(PickVisualMediaRequest())
                        }) {
                            Text(stringResource(R.string.set_artwork))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.selectedId == null) {
                PlaylistList(state.playlists, onEvent) { renameTarget = it }
            } else {
                PlaylistDetail(state, onEvent)
            }
        }
    }

    if (showCreateDialog) {
        NameDialog(
            title = stringResource(R.string.create_playlist),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onEvent(PlaylistEvent.Create(name))
                showCreateDialog = false
            },
        )
    }
    renameTarget?.let { target ->
        NameDialog(
            title = stringResource(R.string.rename),
            initial = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onEvent(PlaylistEvent.Rename(target.id, name))
                renameTarget = null
            },
        )
    }
}

@Composable
private fun PlaylistList(
    playlists: List<Playlist>,
    onEvent: (PlaylistEvent) -> Unit,
    onRename: (Playlist) -> Unit,
) {
    LazyColumn {
        itemsIndexed(playlists, key = { _, item -> item.id }) { _, playlist ->
            ListItem(
                headlineContent = { Text(playlist.name) },
                supportingContent = {
                    Text(
                        stringResource(R.string.songs_count, playlist.songCount) +
                            " · " + formatDuration(playlist.totalDurationMs),
                    )
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = { onRename(playlist) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.rename),
                            )
                        }
                        IconButton(onClick = { onEvent(PlaylistEvent.Delete(playlist.id)) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete),
                            )
                        }
                    }
                },
                modifier = Modifier.clickable { onEvent(PlaylistEvent.Open(playlist.id)) },
            )
        }
    }
}

@Composable
private fun PlaylistDetail(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
) {
    val id = state.selectedId ?: return
    Row(Modifier.fillMaxWidth().padding(8.dp)) {
        Button(onClick = { onEvent(PlaylistEvent.Play(id, false)) }) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(stringResource(R.string.play_playlist))
        }
        TextButton(onClick = { onEvent(PlaylistEvent.Play(id, true)) }) {
            Icon(Icons.Filled.Shuffle, contentDescription = null)
            Text(stringResource(R.string.shuffle_playlist))
        }
        TextButton(onClick = { onEvent(PlaylistEvent.AddAll(id, state.allSongs)) }) {
            Text(stringResource(R.string.add_all_library_songs))
        }
    }

    val playlist = state.playlists.firstOrNull { it.id == id }
    val artworkUri = playlist?.artworkUri
    if (artworkUri != null) {
        Artwork(uri = artworkUri)
    }

    if (state.songs.isEmpty()) {
        Text(stringResource(R.string.playlist_empty), modifier = Modifier.padding(16.dp))
        return
    }

    if (state.gridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(state.songs, key = { it.itemId }) { item ->
                PlaylistSongGridItem(
                    item = item,
                    playlistId = id,
                    onEvent = onEvent,
                )
            }
        }
    } else {
        LazyColumn {
            itemsIndexed(state.songs, key = { _, item -> item.itemId }) { index, item ->
                PlaylistSongRow(
                    item = item,
                    index = index,
                    count = state.songs.size,
                    onEvent = onEvent,
                    playlistId = id,
                )
            }
        }
    }
}

@Composable
private fun PlaylistSongRow(
    item: PlaylistSong,
    index: Int,
    count: Int,
    playlistId: Long,
    onEvent: (PlaylistEvent) -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = if (item.available) item.title else stringResource(R.string.unavailable_song),
                color = if (item.available) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                textDecoration = if (item.available) null else TextDecoration.LineThrough,
            )
        },
        supportingContent = { Text(formatDuration(item.durationMs)) },
        trailingContent = {
            Row {
                IconButton(
                    enabled = index > 0,
                    onClick = { onEvent(PlaylistEvent.MoveItem(playlistId, index, index - 1)) },
                ) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up))
                }
                IconButton(
                    enabled = index < count - 1,
                    onClick = { onEvent(PlaylistEvent.MoveItem(playlistId, index, index + 1)) },
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down))
                }
                IconButton(onClick = { onEvent(PlaylistEvent.RemoveItem(playlistId, item.itemId)) }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_from_playlist))
                }
            }
        },
    )
}

@Composable
private fun PlaylistSongGridItem(
    item: PlaylistSong,
    playlistId: Long,
    onEvent: (PlaylistEvent) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
    ) {
        Text(
            text = if (item.available) item.title else stringResource(R.string.unavailable_song),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
        )
        Text(
            text = if (item.available) item.artist else stringResource(R.string.unavailable_song),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = formatDuration(item.durationMs),
            style = MaterialTheme.typography.bodySmall,
        )
        IconButton(
            onClick = { onEvent(PlaylistEvent.RemoveItem(playlistId, item.itemId)) },
        ) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_from_playlist))
        }
    }
}

@Composable
private fun Artwork(uri: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = uri,
            contentDescription = stringResource(R.string.album_art),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.size(96.dp),
        )
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.create)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
