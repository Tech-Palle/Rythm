package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.CountActionHeader
import com.techpalle.rythm.ui.components.RythmTopBar
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongRow
import com.techpalle.rythm.ui.components.SortMenu
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
    songById: (Long) -> Song? = { null },
    onSongClick: (Song, List<Song>) -> Unit = { _, _ -> },
    onGoToAlbum: (Album) -> Unit = {},
    onGoToArtist: (Artist) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onShare: (Song) -> Unit = {},
    onDelete: (Song) -> Unit = {},
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    favouriteIds: Set<Long> = emptySet(),
    onToggleFavourite: (Long) -> Unit = {},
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
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }

    val selectedPlaylist = state.playlists.firstOrNull { it.id == state.selectedId }
    val editingId = state.editingId
    val editingPlaylist = state.playlists.firstOrNull { it.id == editingId }

    val artworkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val id = state.selectedId
        if (id != null && uri != null) {
            onEvent(PlaylistEvent.SetArtwork(id, uri.toString()))
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.editingId == null) {
                RythmTopBar(
                    title = selectedPlaylist?.name ?: stringResource(R.string.playlists_title),
                    scrollBehavior = scrollBehavior,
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
                            IconButton(
                                onClick = {
                                    selectedPlaylist?.let { onEvent(PlaylistEvent.EnterEdit(it.id)) }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.edit_playlist),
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
            }
        },
    ) { padding ->
        if (editingId != null && editingPlaylist != null) {
            EditPlaylistScreen(
                playlist = editingPlaylist,
                songs = state.songs,
                songById = songById,
                onSave = { newName, newDescription, newArtwork, items ->
                    onEvent(PlaylistEvent.SavePlaylist(editingId, newName, newDescription, newArtwork, items))
                },
                onBack = { onEvent(PlaylistEvent.ExitEdit) },
                onDelete = { onEvent(PlaylistEvent.Delete(editingId)) },
                modifier = Modifier.padding(padding),
            )
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                if (state.selectedId == null) {
                    CountActionHeader(
                        countText = countLabel(
                            state.playlists.size,
                            R.string.playlist_count_one,
                            R.string.playlist_count_other,
                        ),
                    ) {
                        SortMenu(
                            options = playlistSortOptions(),
                            selectedKey = state.playlistSort.key,
                            ascending = state.playlistSort.ascending,
                            onSelectKey = { onEvent(PlaylistEvent.SortKeySelected(it)) },
                            onSelectDirection = { onEvent(PlaylistEvent.SortDirectionSelected(it)) },
                        )
                    }
                    PlaylistList(state.playlists, onEvent) { renameTarget = it }
                } else {
                    PlaylistDetail(
                        state = state,
                        onEvent = onEvent,
                        songById = songById,
                        onSongClick = onSongClick,
                        onGoToAlbum = onGoToAlbum,
                        onGoToArtist = onGoToArtist,
                        onAddToPlaylist = onAddToPlaylist,
                        onPlayNext = onPlayNext,
                        onShare = onShare,
                        onDetails = { detailsSong = it },
                        onDeleteRequest = { deleteCandidate = it },
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        favouriteIds = favouriteIds,
                        onToggleFavourite = onToggleFavourite,
                    )
                }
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

    SongActionDialogs(
        detailsSong = detailsSong,
        deleteCandidate = deleteCandidate,
        onDismissDetails = { detailsSong = null },
        onDismissDelete = { deleteCandidate = null },
        onConfirmDelete = { song ->
            deleteCandidate = null
            onDelete(song)
        },
    )
}

@Composable
private fun PlaylistList(
    playlists: List<Playlist>,
    onEvent: (PlaylistEvent) -> Unit,
    onRename: (Playlist) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current)) {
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
    songById: (Long) -> Song?,
    onSongClick: (Song, List<Song>) -> Unit,
    onGoToAlbum: (Album) -> Unit,
    onGoToArtist: (Artist) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onDetails: (Song) -> Unit,
    onDeleteRequest: (Song) -> Unit,
    currentSongId: Long?,
    isPlaying: Boolean,
    favouriteIds: Set<Long>,
    onToggleFavourite: (Long) -> Unit,
) {
    val id = state.selectedId ?: return
    val queueSongs = state.songs.filter { it.available }.mapNotNull { songById(it.songId) }
    val noopSong: (Song) -> Unit = {}

    CountActionHeader(
        countText = countLabel(
            state.songs.size,
            R.string.song_count_one,
            R.string.song_count_other,
        ),
    ) {
        TextButton(
            onClick = { onEvent(PlaylistEvent.Play(id, false)) },
            enabled = queueSongs.isNotEmpty(),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.play_all))
        }
        TextButton(
            onClick = { onEvent(PlaylistEvent.Play(id, true)) },
            enabled = queueSongs.isNotEmpty(),
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.shuffle_all))
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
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
            contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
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
        LazyColumn(contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current)) {
            itemsIndexed(state.songs, key = { _, item -> item.itemId }) { index, item ->
                val resolved = if (item.available) songById(item.songId) else null
                SongRow(
                    song = resolved ?: snapshotSong(item),
                    isCurrentlyPlaying = resolved?.id == currentSongId,
                    isUnavailable = !item.available,
                    isPlaying = isPlaying,
                    isFavourite = resolved != null && resolved.id in favouriteIds,
                    onToggleFavourite = if (resolved != null) {
                        { s -> onToggleFavourite(s.id) }
                    } else {
                        null
                    },
                    showFavouriteIndicator = true,
                    onClick = if (resolved != null) {
                        { onSongClick(resolved, queueSongs) }
                    } else {
                        {}
                    },
                    onPlayNext = if (resolved != null) onPlayNext else noopSong,
                    onGoToAlbum = if (resolved != null) onGoToAlbum else ({}),
                    onGoToArtist = if (resolved != null) onGoToArtist else ({}),
                    onAddToPlaylist = if (resolved != null) onAddToPlaylist else noopSong,
                    onDetails = if (resolved != null) onDetails else noopSong,
                    onShare = if (resolved != null) onShare else noopSong,
                    onDelete = if (resolved != null) onDeleteRequest else noopSong,
                    onRemoveFromPlaylist = { ps ->
                        onEvent(PlaylistEvent.RemoveItem(id, ps.itemId))
                    },
                    playlistSong = item,
                    onMoveUp = if (index > 0) {
                        { onEvent(PlaylistEvent.MoveItem(id, index, index - 1)) }
                    } else {
                        null
                    },
                    onMoveDown = if (index < state.songs.size - 1) {
                        { onEvent(PlaylistEvent.MoveItem(id, index, index + 1)) }
                    } else {
                        null
                    },
                    onDragReorder = { steps ->
                        val target = PlaylistEditLogic.dragTarget(index, steps, state.songs.size)
                        if (target != index) {
                            onEvent(PlaylistEvent.MoveItem(id, index, target))
                        }
                    },
                )
            }
        }
    }
}

/** Fallback row model for unavailable items, built from the stored snapshot. */
private fun snapshotSong(item: PlaylistSong): Song = Song(
    id = item.songId,
    title = item.title,
    artist = item.artist,
    artistId = 0,
    album = "",
    albumId = 0,
    genre = "",
    durationMs = item.durationMs,
    track = 0,
    year = 0,
    dateAdded = 0,
    mimeType = "",
    displayName = item.displayName,
    artworkUri = null,
)

@Composable
private fun countLabel(count: Int, oneRes: Int, otherRes: Int): String =
    stringResource(if (count == 1) oneRes else otherRes, count)

private fun playlistSortOptions(): List<SortOption> = listOf(
    SortOption(LibrarySort.KEY_NAME, R.string.sort_by_name),
    SortOption(LibrarySort.KEY_DATE_CREATED, R.string.sort_by_date_created),
    SortOption(LibrarySort.KEY_DATE_UPDATED, R.string.sort_by_date_updated),
    SortOption(LibrarySort.KEY_SONG_COUNT, R.string.sort_by_song_count),
)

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
