package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.StitchBackButton
import com.techpalle.rythm.ui.components.StitchSortOption
import com.techpalle.rythm.ui.components.StitchSortSheet
import com.techpalle.rythm.ui.components.StitchPlayFab
import com.techpalle.rythm.ui.components.StitchPlayShuffleRow
import com.techpalle.rythm.ui.components.StitchPill
import com.techpalle.rythm.ui.components.StitchSectionHeader
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import kotlin.math.roundToInt

/** Overflow handlers mirrored from SongRow so every playlist song action stays reachable. */
private data class PlaylistSongHandlers(
    val onPlayNext: (Song) -> Unit,
    val onGoToAlbum: (Album) -> Unit,
    val onGoToArtist: (Artist) -> Unit,
    val onAddToPlaylist: (Song) -> Unit,
    val onDetails: (Song) -> Unit,
    val onShare: (Song) -> Unit,
    val onDelete: (Song) -> Unit,
    val favouriteIds: Set<Long>,
    val onToggleFavourite: (Song) -> Unit,
)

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
    var showSortSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deletePlaylistCandidate by remember { mutableStateOf<Playlist?>(null) }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }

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

    val songHandlers = PlaylistSongHandlers(
        onPlayNext = onPlayNext,
        onGoToAlbum = onGoToAlbum,
        onGoToArtist = onGoToArtist,
        onAddToPlaylist = onAddToPlaylist,
        onDetails = { detailsSong = it },
        onShare = onShare,
        onDelete = { deleteCandidate = it },
        favouriteIds = favouriteIds,
        onToggleFavourite = { song -> onToggleFavourite(song.id) },
    )

    // NavHost already sits inside RythmNavHost's Scaffold padding. Applying another
    // Scaffold here consumed the status-bar/nav-bar insets twice and left an
    // unwanted gap above the header, so this screen uses a plain Box instead.
    Box(Modifier.fillMaxSize().background(StitchPalette.background)) {
        if (editingId != null && editingPlaylist != null) {
            EditPlaylistScreen(
                playlist = editingPlaylist,
                songs = state.songs,
                songById = songById,
                onSave = { newName, newDescription, newArtwork, items ->
                    onEvent(
                        PlaylistEvent.SavePlaylist(
                            editingId,
                            newName,
                            newDescription,
                            newArtwork,
                            items,
                        ),
                    )
                },
                onBack = { onEvent(PlaylistEvent.ExitEdit) },
                onDelete = { onEvent(PlaylistEvent.Delete(editingId)) },
            )
        } else {
            Column(Modifier.fillMaxSize()) {
                if (state.selectedId == null) {
                    StitchPlaylistsHeader { showCreateDialog = true }
                    PlaylistCountRow(
                        state = state,
                        onEvent = onEvent,
                        onSort = { showSortSheet = true },
                    )
                    PlaylistList(
                        playlists = state.playlists,
                        playlistArtworkUris = state.playlistArtworkUris,
                        gridView = state.gridView,
                        onEvent = onEvent,
                        onRename = { renameTarget = it },
                        onDeleteRequest = { deletePlaylistCandidate = it },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PlaylistDetail(
                        state = state,
                        onEvent = onEvent,
                        songById = songById,
                        onSongClick = onSongClick,
                        handlers = songHandlers,
                        onSetArtwork = { artworkLauncher.launch(PickVisualMediaRequest()) },
                        currentSongId = currentSongId,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalMiniPlayerInset.current + 16.dp),
        )
    }

    if (showSortSheet) {
        StitchSortSheet(
            title = stringResource(R.string.sort),
            countText = countLabel(
                state.playlists.size,
                R.string.playlist_count_one,
                R.string.playlist_count_other,
            ),
            ascending = state.playlistSort.ascending,
            options = playlistSortSheetOptions(),
            selectedKey = state.playlistSort.key,
            onAscendingChange = { ascending ->
                onEvent(PlaylistEvent.SortDirectionSelected(ascending))
                showSortSheet = false
            },
            onSelect = { key ->
                onEvent(PlaylistEvent.SortKeySelected(key))
                showSortSheet = false
            },
            onCancel = { showSortSheet = false },
            onApply = { showSortSheet = false },
        )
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

    deletePlaylistCandidate?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deletePlaylistCandidate = null },
            containerColor = StitchPalette.surface,
            title = {
                Text(
                    stringResource(R.string.delete_playlist_confirm_title),
                    style = StitchType.sectionTitle,
                    color = StitchPalette.primaryText,
                )
            },
            text = {
                Text(
                    stringResource(R.string.delete_playlist_confirm_body),
                    style = StitchType.body,
                    color = StitchPalette.secondaryText,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(PlaylistEvent.Delete(playlist.id))
                    deletePlaylistCandidate = null
                }) {
                    Text(
                        stringResource(R.string.delete),
                        color = StitchPalette.danger,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePlaylistCandidate = null }) {
                    Text(
                        stringResource(R.string.cancel),
                        color = StitchPalette.secondaryText,
                    )
                }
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

// ---------------------------------------------------------------------------
// Playlists list (Stitch)
// ---------------------------------------------------------------------------

/** Dark header: waveform mark, Playfair title and a coral circular add button. */
@Composable
private fun StitchPlaylistsHeader(onAdd: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StitchPalette.surface)
                .border(1.dp, StitchPalette.glassBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            WaveformMark(color = StitchPalette.accent)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.playlists_title),
            style = StitchType.screenTitle,
            color = StitchPalette.primaryText,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(StitchPalette.accent)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.create_playlist),
                tint = StitchPalette.onAccent,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Five-bar audio mark drawn in the header (no extra icon dependency). */
@Composable
private fun WaveformMark(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val barWidth = 2.dp.toPx()
        val gap = 3.dp.toPx()
        val heights = listOf(0.40f, 0.85f, 0.55f, 1.00f, 0.50f)
        val totalWidth = heights.size * barWidth + (heights.size - 1) * gap
        val startX = (size.width - totalWidth) / 2f
        heights.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(
                    x = startX + index * (barWidth + gap),
                    y = (size.height - barHeight) / 2f,
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** "N playlists" count plus a single view-toggle icon and the sort button. */
@Composable
private fun PlaylistCountRow(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
    onSort: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = countLabel(
                state.playlists.size,
                R.string.playlist_count_one,
                R.string.playlist_count_other,
            ),
            style = StitchType.body,
            color = StitchPalette.secondaryText,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onEvent(PlaylistEvent.ToggleView) },
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(StitchPalette.surface)
                .border(1.dp, StitchPalette.glassBorder, RoundedCornerShape(999.dp)),
        ) {
            Crossfade(
                targetState = state.gridView,
                animationSpec = tween(180),
                label = "playlist-view-toggle",
            ) { gridView ->
                Icon(
                    imageVector = if (gridView) Icons.AutoMirrored.Filled.List else Icons.Filled.GridView,
                    contentDescription = stringResource(
                        if (gridView) R.string.switch_to_list_view
                        else R.string.switch_to_grid_view,
                    ),
                    tint = StitchPalette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(StitchPalette.surface)
                .border(1.dp, StitchPalette.glassBorder, RoundedCornerShape(999.dp))
                .clickable(onClick = onSort),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(R.string.sort),
                tint = StitchPalette.primaryText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PlaylistList(
    playlists: List<Playlist>,
    playlistArtworkUris: Map<Long, List<String?>>,
    gridView: Boolean,
    onEvent: (PlaylistEvent) -> Unit,
    onRename: (Playlist) -> Unit,
    onDeleteRequest: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (gridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = LocalMiniPlayerInset.current + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistCard(
                    playlist = playlist,
                    collageUris = playlistArtworkUris[playlist.id].orEmpty(),
                    onEvent = onEvent,
                    onRename = onRename,
                    onDelete = onDeleteRequest,
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
        ) {
            itemsIndexed(playlists, key = { _, item -> item.id }) { _, playlist ->
                PlaylistRow(
                    playlist = playlist,
                    collageUris = playlistArtworkUris[playlist.id].orEmpty(),
                    onEvent = onEvent,
                    onDelete = onDeleteRequest,
                )
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    collageUris: List<String?>,
    onEvent: (PlaylistEvent) -> Unit,
    onRename: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StitchPalette.surface)
            .clickable { onEvent(PlaylistEvent.Open(playlist.id)) }
            .padding(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(StitchPalette.surfaceHigh),
        ) {
            PlaylistArtwork(
                uri = playlist.artworkUri,
                collageUris = collageUris,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
                StitchPlayFab(onClick = { onEvent(PlaylistEvent.Play(playlist.id, false)) })
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(StitchPalette.glassFill.copy(alpha = 0.85f))
                        .border(1.dp, StitchPalette.glassBorder, CircleShape)
                        .clickable { expanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.rename),
                        tint = StitchPalette.primaryText,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = StitchPalette.surface,
                ) {
                    DropdownMenuItem(
                        onClick = {
                            expanded = false
                            onRename(playlist)
                        },
                        text = {
                            Text(
                                stringResource(R.string.rename),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                    DropdownMenuItem(
                        onClick = {
                            expanded = false
                            onDelete(playlist)
                        },
                        text = {
                            Text(
                                stringResource(R.string.delete),
                                style = StitchType.body,
                                color = StitchPalette.danger,
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = StitchType.rowTitle,
            color = StitchPalette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row {
            Text(
                text = stringResource(R.string.songs_count, playlist.songCount),
                style = StitchType.meta,
                color = StitchPalette.accent,
            )
            Text(
                text = " · " + formatDuration(playlist.totalDurationMs),
                style = StitchType.meta,
                color = StitchPalette.secondaryText,
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    collageUris: List<String?>,
    onEvent: (PlaylistEvent) -> Unit,
    onDelete: (Playlist) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onEvent(PlaylistEvent.Open(playlist.id)) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StitchPalette.surfaceHigh),
        ) {
            PlaylistArtwork(
                uri = playlist.artworkUri,
                collageUris = collageUris,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = StitchType.rowTitle,
                color = StitchPalette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                Text(
                    text = stringResource(R.string.songs_count, playlist.songCount),
                    style = StitchType.meta,
                    color = StitchPalette.accent,
                )
                Text(
                    text = " · " + formatDuration(playlist.totalDurationMs),
                    style = StitchType.meta,
                    color = StitchPalette.secondaryText,
                )
            }
        }
        Box {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.playlist_options),
                    tint = StitchPalette.secondaryText,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = StitchPalette.surface,
            ) {
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onEvent(PlaylistEvent.EnterEdit(playlist.id))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = StitchPalette.secondaryText,
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.edit_playlist),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onDelete(playlist)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = StitchPalette.danger,
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.delete),
                            style = StitchType.body,
                            color = StitchPalette.danger,
                        )
                    },
                )
            }
        }
    }
}

/** Saved artwork wins; otherwise a playlist's own songs form the collage. An
 * empty playlist uses the same bundled default artwork as Playlist Details. */
@Composable
private fun PlaylistArtwork(
    uri: String?,
    collageUris: List<String?>,
    modifier: Modifier,
) {
    when {
        uri != null -> SongArtwork(
            artworkUri = uri,
            contentDescription = stringResource(R.string.playlist_cover),
            modifier = modifier,
        )
        collageUris.isEmpty() -> SongArtwork(
            artworkUri = null,
            contentDescription = stringResource(R.string.playlist_cover),
            modifier = modifier,
        )
        else -> PlaylistCollage(collageUris = collageUris, modifier = modifier)
    }
}

@Composable
private fun PlaylistCollage(
    collageUris: List<String?>,
    modifier: Modifier,
) {
    Column(modifier) {
        repeat(2) { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                repeat(2) { column ->
                    Box(Modifier.weight(1f)) {
                        SongArtwork(
                            artworkUri = collageUris.getOrNull(row * 2 + column),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Playlist detail (Stitch)
// ---------------------------------------------------------------------------

@Composable
private fun PlaylistDetail(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
    songById: (Long) -> Song?,
    onSongClick: (Song, List<Song>) -> Unit,
    handlers: PlaylistSongHandlers,
    onSetArtwork: () -> Unit,
    currentSongId: Long?,
    modifier: Modifier = Modifier,
) {
    val id = state.selectedId ?: return
    val queueSongs = state.songs.filter { it.available }.mapNotNull { songById(it.songId) }
    val playlist = state.playlists.firstOrNull { it.id == id }
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxWidth()
            .background(StitchPalette.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StitchBackButton(onClick = { onEvent(PlaylistEvent.Back) })
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(StitchPalette.surface)
                    .border(1.dp, StitchPalette.glassBorder, CircleShape)
                    .clickable { onEvent(PlaylistEvent.EnterEdit(id)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.edit_playlist),
                    tint = StitchPalette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(StitchPalette.surface)
                        .border(1.dp, StitchPalette.glassBorder, CircleShape)
                        .clickable { menuExpanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.sort_songs),
                        tint = StitchPalette.primaryText,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = StitchPalette.surface,
                ) {
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onEvent(PlaylistEvent.SortSongs(id))
                        },
                        text = {
                            Text(
                                stringResource(R.string.sort_songs),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onEvent(PlaylistEvent.RemoveDuplicates(id))
                        },
                        text = {
                            Text(
                                stringResource(R.string.remove_duplicates),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onSetArtwork()
                        },
                        text = {
                            Text(
                                stringResource(R.string.set_artwork),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                }
            }
        }

        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
        ) {
            item {
                val collageUris = playlistCollageUris(state.songs, songById)
                PlaylistHero(
                    artworkUri = playlist?.artworkUri,
                    collageUris = collageUris,
                    title = playlist?.name ?: "",
                    countText = countLabel(
                        state.songs.size,
                        R.string.song_count_one,
                        R.string.song_count_other,
                    ),
                    totalDurationMs = playlist?.totalDurationMs ?: 0L,
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
            item {
                StitchPlayShuffleRow(
                    onPlay = {
                        if (queueSongs.isNotEmpty()) onEvent(PlaylistEvent.Play(id, false))
                    },
                    onShuffle = {
                        if (queueSongs.isNotEmpty()) onEvent(PlaylistEvent.Play(id, true))
                    },
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    StitchPill(
                        label = stringResource(R.string.add_all_library_songs),
                        filled = false,
                        onClick = { onEvent(PlaylistEvent.AddAll(id, state.allSongs)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.songs.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.playlist_empty),
                        style = StitchType.body,
                        color = StitchPalette.secondaryText,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                item { Spacer(Modifier.height(16.dp)) }
                item {
                    StitchSectionHeader(
                        title = stringResource(R.string.playlist_tracks),
                        count = state.songs.size,
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }

                if (state.gridView) {
                    itemsIndexed(state.songs, key = { _, item -> item.itemId }) { _, item ->
                        PlaylistSongGridItem(
                            item = item,
                            playlistId = id,
                            onEvent = onEvent,
                        )
                    }
                } else {
                    itemsIndexed(state.songs, key = { _, item -> item.itemId }) { index, item ->
                        val resolved = if (item.available) songById(item.songId) else null
                        PlaylistDetailSongRow(
                            song = resolved ?: snapshotSong(item),
                            item = item,
                            index = index + 1,
                            isCurrent = resolved?.id == currentSongId,
                            available = resolved != null,
                            handlers = handlers,
                            onClick = { if (resolved != null) onSongClick(resolved, queueSongs) },
                            onRemove = { onEvent(PlaylistEvent.RemoveItem(id, item.itemId)) },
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
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistHero(
    artworkUri: String?,
    collageUris: List<String?>,
    title: String,
    countText: String,
    totalDurationMs: Long,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StitchPalette.surfaceHigh)
                .border(1.dp, StitchPalette.glassBorder, RoundedCornerShape(16.dp)),
        ) {
            PlaylistArtwork(
                uri = artworkUri,
                collageUris = collageUris,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = StitchType.detailTitle,
            color = StitchPalette.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$countText · ${formatDuration(totalDurationMs)}",
            style = StitchType.body,
            color = StitchPalette.secondaryText,
        )
    }
}

/**
 * Numbered Stitch song row with a drag handle for reordering. The overflow menu mirrors
 * SongRow's actions (plus remove-from-playlist and move up/down) and routes details/delete
 * through [PlaylistSongHandlers], which the parent's SongActionDialogs hosts.
 */
@Composable
private fun PlaylistDetailSongRow(
    song: Song,
    item: PlaylistSong,
    index: Int,
    isCurrent: Boolean,
    available: Boolean,
    handlers: PlaylistSongHandlers,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDragReorder: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var dragOffset by remember(item.itemId) { mutableFloatStateOf(0f) }
    val isFavourite = song.id in handlers.favouriteIds
    val dragModifier = Modifier.pointerInput(item.itemId) {
        detectVerticalDragGestures(
            onDragStart = {},
            onDragEnd = {
                val steps = (dragOffset / 64f).roundToInt()
                dragOffset = 0f
                if (steps != 0) onDragReorder(steps)
            },
            onDragCancel = { dragOffset = 0f },
            onVerticalDrag = { change, amount ->
                change.consume()
                dragOffset += amount
            },
        )
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StitchPalette.surface)
                .then(dragModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = stringResource(R.string.reorder_row, song.title),
                tint = StitchPalette.secondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f)) {
            StitchSongRow(
                song = song,
                isPlaying = isCurrent,
                index = index,
                showFavourite = available,
                isFavourite = isFavourite,
                onPlay = onClick,
                onFavourite = { handlers.onToggleFavourite(song) },
                onMore = { expanded = true },
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = StitchPalette.surface,
            ) {
                fun act(block: () -> Unit) {
                    expanded = false
                    block()
                }
                DropdownMenuItem(
                    onClick = { act { handlers.onPlayNext(song) } },
                    text = {
                        Text(
                            stringResource(R.string.play_next),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                DropdownMenuItem(
                    onClick = {
                        act {
                            handlers.onGoToAlbum(
                                Album(
                                    id = song.albumId,
                                    title = song.album,
                                    artist = song.artist,
                                    songCount = 0,
                                    artworkUri = song.artworkUri,
                                ),
                            )
                        }
                    },
                    text = {
                        Text(
                            stringResource(R.string.go_to_album),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                DropdownMenuItem(
                    onClick = {
                        act {
                            handlers.onGoToArtist(
                                Artist(
                                    id = song.artistId,
                                    name = song.artist,
                                    albumCount = 0,
                                    songCount = 0,
                                ),
                            )
                        }
                    },
                    text = {
                        Text(
                            stringResource(R.string.go_to_artist),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                DropdownMenuItem(
                    onClick = { act { handlers.onAddToPlaylist(song) } },
                    text = {
                        Text(
                            stringResource(R.string.add_to_playlist),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                if (available) {
                    DropdownMenuItem(
                        onClick = { act { handlers.onToggleFavourite(song) } },
                        text = {
                            Text(
                                stringResource(
                                    if (isFavourite) R.string.remove_from_favourites
                                    else R.string.add_to_favourites,
                                ),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                }
                DropdownMenuItem(
                    onClick = { act { handlers.onDetails(song) } },
                    text = {
                        Text(
                            stringResource(R.string.details),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                DropdownMenuItem(
                    onClick = { act { handlers.onShare(song) } },
                    text = {
                        Text(
                            stringResource(R.string.share),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                HorizontalDivider(color = StitchPalette.divider)
                DropdownMenuItem(
                    onClick = { act(onRemove) },
                    text = {
                        Text(
                            stringResource(R.string.remove_from_playlist),
                            style = StitchType.body,
                            color = StitchPalette.primaryText,
                        )
                    },
                )
                if (onMoveUp != null) {
                    DropdownMenuItem(
                        onClick = { act(onMoveUp) },
                        text = {
                            Text(
                                stringResource(R.string.move_up),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                }
                if (onMoveDown != null) {
                    DropdownMenuItem(
                        onClick = { act(onMoveDown) },
                        text = {
                            Text(
                                stringResource(R.string.move_down),
                                style = StitchType.body,
                                color = StitchPalette.primaryText,
                            )
                        },
                    )
                }
                DropdownMenuItem(
                    onClick = { act { handlers.onDelete(song) } },
                    text = {
                        Text(
                            stringResource(R.string.delete),
                            style = StitchType.body,
                            color = StitchPalette.danger,
                        )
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

@Composable
private fun playlistSortSheetOptions(): List<StitchSortOption> = listOf(
    StitchSortOption(
        LibrarySort.KEY_NAME,
        stringResource(R.string.sort_by_name),
        Icons.Filled.SortByAlpha,
    ),
    StitchSortOption(
        LibrarySort.KEY_DATE_CREATED,
        stringResource(R.string.sort_by_date_created),
        Icons.Filled.CalendarToday,
    ),
    StitchSortOption(
        LibrarySort.KEY_DATE_UPDATED,
        stringResource(R.string.sort_by_date_updated),
        Icons.Filled.History,
    ),
    StitchSortOption(
        LibrarySort.KEY_SONG_COUNT,
        stringResource(R.string.sort_by_song_count),
        Icons.Filled.MusicNote,
    ),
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
            .clip(RoundedCornerShape(12.dp))
            .background(StitchPalette.surface)
            .padding(10.dp),
    ) {
        Text(
            text = if (item.available) item.title else stringResource(R.string.unavailable_song),
            style = StitchType.rowTitle,
            color = StitchPalette.primaryText,
            maxLines = 2,
        )
        Text(
            text = if (item.available) item.artist else stringResource(R.string.unavailable_song),
            style = StitchType.meta,
            color = StitchPalette.secondaryText,
        )
        Text(
            text = formatDuration(item.durationMs),
            style = StitchType.meta,
            color = StitchPalette.secondaryText,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(StitchPalette.surfaceHigh)
                .clickable { onEvent(PlaylistEvent.RemoveItem(playlistId, item.itemId)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.remove_from_playlist),
                tint = StitchPalette.danger,
                modifier = Modifier.size(18.dp),
            )
        }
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
        containerColor = StitchPalette.surface,
        title = {
            Text(
                title,
                style = StitchType.sectionTitle,
                color = StitchPalette.primaryText,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = {
                    Text(
                        stringResource(R.string.playlist_name),
                        style = StitchType.label,
                        color = StitchPalette.secondaryText,
                    )
                },
                textStyle = StitchType.body.copy(color = StitchPalette.primaryText),
                colors = stitchPlaylistFieldColors(),
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.create), color = StitchPalette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = StitchPalette.secondaryText)
            }
        },
    )
}

@Composable
private fun stitchPlaylistFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = StitchPalette.primaryText,
    unfocusedTextColor = StitchPalette.primaryText,
    disabledTextColor = StitchPalette.mutedText,
    focusedContainerColor = StitchPalette.surfaceHigh,
    unfocusedContainerColor = StitchPalette.surfaceHigh,
    disabledContainerColor = StitchPalette.surface,
    focusedLabelColor = StitchPalette.accent,
    unfocusedLabelColor = StitchPalette.secondaryText,
    focusedPlaceholderColor = StitchPalette.mutedText,
    unfocusedPlaceholderColor = StitchPalette.mutedText,
    cursorColor = StitchPalette.accent,
)
