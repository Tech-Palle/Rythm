package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import com.techpalle.rythm.ui.components.SongRowOverflow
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
import com.techpalle.rythm.ui.player.UpNextReorderLogic
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette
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

    // Back is handled by NavHost when Playlist Details is a real destination.

    var showCreateDialog by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showSongSortSheet by remember { mutableStateOf(false) }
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
    Box(Modifier.fillMaxSize().background(screenPalette().background)) {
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
                        onSortSongs = { showSongSortSheet = true },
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

    if (showSongSortSheet && state.selectedId != null) {
        StitchSortSheet(
            title = stringResource(R.string.sort_songs),
            countText = countLabel(
                state.songs.size,
                R.string.song_count_one,
                R.string.song_count_other,
            ),
            ascending = state.songSort.ascending,
            options = playlistSongSortSheetOptions(),
            selectedKey = state.songSort.key,
            onAscendingChange = { ascending ->
                onEvent(PlaylistEvent.SongSortDirectionSelected(ascending))
                showSongSortSheet = false
            },
            onSelect = { key ->
                onEvent(PlaylistEvent.SongSortKeySelected(key))
                showSongSortSheet = false
            },
            onCancel = { showSongSortSheet = false },
            onApply = { showSongSortSheet = false },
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
                    onEvent(PlaylistEvent.Delete(playlist.id))
                    deletePlaylistCandidate = null
                }) {
                    Text(
                        stringResource(R.string.delete),
                        color = screenPalette().danger,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePlaylistCandidate = null }) {
                    Text(
                        stringResource(R.string.cancel),
                        color = screenPalette().secondaryText,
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
                .background(screenPalette().surface)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            WaveformMark(color = screenPalette().accent)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.playlists_title),
            style = StitchType.screenTitle,
            color = screenPalette().primaryText,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(screenPalette().accent)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.create_playlist),
                tint = screenPalette().onAccent,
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
            color = screenPalette().secondaryText,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onEvent(PlaylistEvent.ToggleView) },
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(screenPalette().surface)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(999.dp)),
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
                    tint = screenPalette().primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(screenPalette().surface)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(999.dp))
                .clickable(onClick = onSort),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(R.string.sort),
                tint = screenPalette().primaryText,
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
    val openDetails = { onEvent(PlaylistEvent.Open(playlist.id)) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(screenPalette().surface)
            .padding(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(screenPalette().surfaceHigh),
        ) {
            PlaylistArtwork(
                uri = playlist.artworkUri,
                collageUris = collageUris,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = openDetails),
            )
            // Play button: self-contained click (does not open details), reuses
            // the same Play All event/logic as Playlist Details.
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                StitchPlayFab(
                    onClick = { onEvent(PlaylistEvent.Play(playlist.id, false)) },
                    enabled = playlist.songCount > 0,
                )
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(screenPalette().glassFill.copy(alpha = 0.85f))
                        .border(1.dp, screenPalette().glassBorder, CircleShape)
                        .clickable { expanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.rename),
                        tint = screenPalette().primaryText,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = screenPalette().surface,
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
                                color = screenPalette().primaryText,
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
                                color = screenPalette().danger,
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().clickable(onClick = openDetails)) {
            Text(
                text = playlist.name,
                style = StitchType.rowTitle,
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row {
                Text(
                    text = stringResource(R.string.songs_count, playlist.songCount),
                    style = StitchType.meta,
                    color = screenPalette().accent,
                )
                Text(
                    text = " · " + formatDuration(playlist.totalDurationMs),
                    style = StitchType.meta,
                    color = screenPalette().secondaryText,
                )
            }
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
                .background(screenPalette().surfaceHigh),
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
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                Text(
                    text = stringResource(R.string.songs_count, playlist.songCount),
                    style = StitchType.meta,
                    color = screenPalette().accent,
                )
                Text(
                    text = " · " + formatDuration(playlist.totalDurationMs),
                    style = StitchType.meta,
                    color = screenPalette().secondaryText,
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
                    tint = screenPalette().secondaryText,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = screenPalette().surface,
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
                            tint = screenPalette().secondaryText,
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.edit_playlist),
                            style = StitchType.body,
                            color = screenPalette().primaryText,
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
                            tint = screenPalette().danger,
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.delete),
                            style = StitchType.body,
                            color = screenPalette().danger,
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
    onSortSongs: () -> Unit,
    currentSongId: Long?,
    modifier: Modifier = Modifier,
) {
    val id = state.selectedId ?: return
    // Songs are already in the active sort order in state. Playing a tapped song
    // or Play All therefore always follows exactly what the user sees.
    val queueSongs = state.songs.filter { it.available }.mapNotNull { songById(it.songId) }
    val playlist = state.playlists.firstOrNull { it.id == id }
    var menuExpanded by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Transparent header floats over the hero inside the list.
    Box(
        modifier
            .fillMaxWidth()
            .background(screenPalette().background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
        ) {
            item(key = "hero") {
                val collageUris = playlistCollageUris(state.songs, songById)
                PlaylistHero(
                    artworkUri = playlist?.artworkUri,
                    collageUris = collageUris,
                    title = playlist?.name ?: "",
                    songCount = state.songs.size,
                    totalDurationMs = playlist?.totalDurationMs ?: 0L,
                    onBack = { onEvent(PlaylistEvent.Back) },
                    onMenu = { menuExpanded = true },
                )
            }
            item(key = "actions") {
                val hasSongs = queueSongs.isNotEmpty()
                PlaylistDetailActions(
                    enabled = hasSongs,
                    onPlayAll = { onEvent(PlaylistEvent.Play(id, false)) },
                    onShuffle = { onEvent(PlaylistEvent.Play(id, true)) },
                )
            }

            if (state.songs.isEmpty()) {
                item(key = "empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.playlist_empty),
                            style = StitchType.body,
                            color = screenPalette().secondaryText,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.playlist_empty_actions_hint),
                            style = StitchType.meta,
                            color = screenPalette().mutedText,
                        )
                    }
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
                        modifier = Modifier.animateItem(fadeInSpec = tween(180), fadeOutSpec = tween(120)),
                    )
                }
            }
        }

        // Menu anchored to hero top-end (transparent header).
        Box(Modifier.align(Alignment.TopEnd).padding(top = 72.dp, end = 20.dp)) {
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = screenPalette().surface,
            ) {
                DropdownMenuItem(
                    onClick = {
                        menuExpanded = false
                        onEvent(PlaylistEvent.EnterEdit(id))
                    },
                    text = {
                        Text(stringResource(R.string.edit_playlist), style = StitchType.body, color = screenPalette().primaryText)
                    },
                )
                DropdownMenuItem(
                    onClick = {
                        menuExpanded = false
                        onSortSongs()
                    },
                    text = {
                        Text(stringResource(R.string.sort_songs), style = StitchType.body, color = screenPalette().primaryText)
                    },
                )
                DropdownMenuItem(
                    onClick = {
                        menuExpanded = false
                        onSetArtwork()
                    },
                    text = {
                        Text(stringResource(R.string.set_artwork), style = StitchType.body, color = screenPalette().primaryText)
                    },
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetailActions(
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Saffron filled Play All button, black label/icon.
        Box(
            Modifier
                .weight(1f)
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) screenPalette().accent else screenPalette().surfaceHigh)
                .then(if (enabled) Modifier.clickable(onClick = onPlayAll) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = if (enabled) screenPalette().onAccent else screenPalette().mutedText,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.play_all),
                    style = StitchType.label,
                    color = if (enabled) screenPalette().onAccent else screenPalette().mutedText,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // Icon-only shuffle, secondary surface.
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(screenPalette().surfaceHigh)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(14.dp))
                .then(if (enabled) Modifier.clickable(onClick = onShuffle) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                tint = if (enabled) screenPalette().primaryText else screenPalette().mutedText,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PlaylistHero(
    artworkUri: String?,
    collageUris: List<String?>,
    title: String,
    songCount: Int,
    totalDurationMs: Long,
    onBack: () -> Unit,
    onMenu: () -> Unit,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroHeight = screenHeight * 0.33f
    Box(
        Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(screenPalette().surfaceHigh),
    ) {
        if (artworkUri != null) {
            PlaylistArtwork(
                uri = artworkUri,
                collageUris = emptyList(),
                modifier = Modifier.fillMaxSize(),
            )
        } else if (collageUris.isNotEmpty()) {
            PlaylistArtworkCarousel(
                uris = collageUris,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Empty playlist: default artwork, no animation.
            PlaylistArtwork(uri = null, collageUris = emptyList(), modifier = Modifier.fillMaxSize())
        }

        // Bottom gradient blends hero into the screen background.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            screenPalette().background.copy(alpha = 0.15f),
                            screenPalette().background.copy(alpha = 0.92f),
                            screenPalette().background,
                        ),
                    ),
                ),
        )

        // Transparent header floats over hero.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroCircleButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = screenPalette().primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            HeroCircleButton(onClick = onMenu) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.playlist_options),
                    tint = screenPalette().primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text(
                text = title,
                style = StitchType.detailTitle,
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${
                    countLabel(songCount, R.string.song_count_one, R.string.song_count_other)
                } · ${formatDuration(totalDurationMs)}",
                style = StitchType.body,
                color = screenPalette().secondaryText,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HeroCircleButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(screenPalette().glassFill.copy(alpha = 0.45f))
            .border(1.dp, screenPalette().glassBorder.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/**
 * Slow diagonal (north-east) drifting artwork tile grid for playlists with no
 * custom artwork. Offset is driven by an infinite transition and applied via
 * graphicsLayer (no recomposition per frame). Pauses when the screen is not
 * visible via [rememberInfiniteTransition] lifecycle.
 *
 * The grid is symmetrically padded (leading/trailing) and clipped to the padded
 * area so tiles never spill into the side margins while the drift stays seamless.
 */
@Composable
private fun PlaylistArtworkCarousel(uris: List<String?>, modifier: Modifier = Modifier) {
    val items = remember(uris) {
        val base = if (uris.isEmpty()) listOf<String?>(null) else uris.distinct().ifEmpty { listOf(null) }
        buildList {
            var i = 0
            while (size < 36) {
                add(base[i % base.size])
                i++
            }
        }
    }
    val transition = rememberInfiniteTransition(label = "playlistCarousel")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
        ),
        label = "carouselProgress",
    )
    val horizontalPadding = 20.dp
    val gap = 8.dp
    val cols = 4
    Box(modifier.clip(RectangleShape)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val available = maxWidth - horizontalPadding * 2
            val tile = ((available - gap * (cols - 1)) / cols).coerceAtLeast(56.dp)
            val tilePx = with(LocalDensity.current) { (tile + gap).toPx() }
            val offsetPx = -(progress * tilePx)
            val rows = 10
            // Clip the drifting grid to the padded content area (no spill into margins).
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Column(
                    Modifier.graphicsLayer {
                        // Continuous vertical drift (upward), seamless modulo loop.
                        translationY = offsetPx
                    },
                ) {
                    for (r in 0 until rows) {
                        Row {
                            for (c in 0 until cols) {
                                val art = items[(r * cols + c) % items.size]
                                SongArtwork(
                                    artworkUri = art,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = if (c == cols - 1) 0.dp else gap, bottom = gap)
                                        .size(tile)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            }
                        }
                    }
                }
                // Subtle dark scrim for text readability over mixed artwork.
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            }
        }
    }
}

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
    modifier: Modifier = Modifier,
) {
    val isFavourite = song.id in handlers.favouriteIds
    StitchSongRow(
        song = song,
        isPlaying = isCurrent,
        index = index,
        showFavourite = false,
        isFavourite = isFavourite,
        modifier = modifier,
        moreButton = {
            SongRowOverflow(
                song = song,
                onPlayNext = handlers.onPlayNext,
                onGoToAlbum = handlers.onGoToAlbum,
                onGoToArtist = handlers.onGoToArtist,
                onAddToPlaylist = handlers.onAddToPlaylist,
                onDetails = handlers.onDetails,
                onShare = handlers.onShare,
                onDelete = handlers.onDelete,
                onRemoveFromPlaylist = { onRemove() },
                isFavourite = isFavourite,
                onToggleFavourite = if (available) handlers.onToggleFavourite else null,
                playlistSong = item,
                onMoveUp = null,
                onMoveDown = null,
                tint = screenPalette().secondaryText,
            )
        },
        onPlay = onClick,
        onFavourite = { handlers.onToggleFavourite(song) },
        onMore = {},
    )
}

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
private fun playlistSongSortSheetOptions(): List<StitchSortOption> = listOf(
    StitchSortOption(
        PlaylistSort.KEY_CUSTOM_ORDER,
        stringResource(R.string.sort_by_custom_order),
        Icons.AutoMirrored.Filled.List,
    ),
    StitchSortOption(
        LibrarySort.KEY_TITLE,
        stringResource(R.string.sort_by_title),
        Icons.Filled.SortByAlpha,
    ),
    StitchSortOption(
        LibrarySort.KEY_ARTIST,
        stringResource(R.string.sort_by_artist),
        Icons.Filled.Person,
    ),
    StitchSortOption(
        LibrarySort.KEY_ALBUM,
        stringResource(R.string.sort_by_album),
        Icons.Filled.Album,
    ),
    StitchSortOption(
        LibrarySort.KEY_DATE_ADDED,
        stringResource(R.string.sort_by_date_added),
        Icons.Filled.CalendarToday,
    ),
    StitchSortOption(
        LibrarySort.KEY_DURATION,
        stringResource(R.string.sort_by_duration),
        Icons.Filled.Schedule,
    ),
)

@Composable
private fun PlaylistSongGridItem(
    item: PlaylistSong,
    song: Song,
    isCurrent: Boolean,
    isFavourite: Boolean,
    handlers: PlaylistSongHandlers,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    // Same Stitch cell (thumbnail, title/artist/duration, 48dp overflow) used
    // by Library detail rows, so grid and list views stay visually consistent.
    // No inline delete icon: removal lives in the shared song options sheet.
    StitchSongRow(
        song = song,
        isPlaying = isCurrent,
        showFavourite = false,
        isFavourite = isFavourite,
        moreButton = {
            SongRowOverflow(
                song = song,
                onPlayNext = handlers.onPlayNext,
                onGoToAlbum = handlers.onGoToAlbum,
                onGoToArtist = handlers.onGoToArtist,
                onAddToPlaylist = handlers.onAddToPlaylist,
                onDetails = handlers.onDetails,
                onShare = handlers.onShare,
                onDelete = handlers.onDelete,
                onRemoveFromPlaylist = { onRemove() },
                isFavourite = isFavourite,
                onToggleFavourite = if (item.available) handlers.onToggleFavourite else null,
                playlistSong = item,
                onMoveUp = null,
                onMoveDown = null,
                tint = screenPalette().secondaryText,
            )
        },
        onPlay = onClick,
        onFavourite = { handlers.onToggleFavourite(song) },
        onMore = {},
    )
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
        containerColor = screenPalette().surface,
        title = {
            Text(
                title,
                style = StitchType.sectionTitle,
                color = screenPalette().primaryText,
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
                        color = screenPalette().secondaryText,
                    )
                },
                textStyle = StitchType.body.copy(color = screenPalette().primaryText),
                colors = stitchPlaylistFieldColors(),
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.create), color = screenPalette().accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = screenPalette().secondaryText)
            }
        },
    )
}

@Composable
private fun stitchPlaylistFieldColors() = OutlinedTextFieldDefaults.colors(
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
