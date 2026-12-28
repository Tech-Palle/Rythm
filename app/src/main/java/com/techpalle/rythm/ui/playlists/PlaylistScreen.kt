package com.techpalle.rythm.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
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
import com.techpalle.rythm.ui.components.RythmMessage
import com.techpalle.rythm.ui.components.rememberRythmSnackbarController
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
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
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.player.UpNextReorderLogic
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.motion.MotionLogic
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

/**
 * One composable, two destinations. The ROUTE decides what is drawn, never shared state:
 *  - detailId == null  -> the playlists LIST (used by PlaylistsRoute)
 *  - detailId != null  -> the DETAIL of that playlist (used by PlaylistDetailRoute)
 *
 * Going back from detail is only a NavController pop (onBack). We never mutate shared state
 * on the way out, so the screen can't change its content while the back animation runs.
 */
@Composable
fun PlaylistScreen(
    state: PlaylistUiState,
    onEvent: (PlaylistEvent) -> Unit,
    detailId: Long? = null,
    onBack: () -> Unit = {},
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
    val snackbar = rememberRythmSnackbarController()
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbar.show(RythmMessage(message = it, duration = SnackbarDuration.Short))
            onEvent(PlaylistEvent.ClearSnackbar)
        }
    }
    val deletedMessage = stringResource(R.string.delete)
    val undoLabel = stringResource(R.string.undo)
    // Root cause of the stuck toast: this used a raw SnackbarHostState with no explicit
    // duration and queued behind other messages. The shared controller replaces immediately,
    // pins a 4s duration and commits Undo on dismiss/timeout as well as on action.
    LaunchedEffect(state.showUndo) {
        if (state.showUndo) {
            snackbar.show(
                RythmMessage(
                    message = deletedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                    onAction = { onEvent(PlaylistEvent.UndoDelete) },
                    onDismiss = { onEvent(PlaylistEvent.DismissUndo) },
                ),
            )
        }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var showSongSortSheet by rememberSaveable { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deletePlaylistCandidate by remember { mutableStateOf<Playlist?>(null) }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }

    val editingId = state.editingId
    val editingPlaylist = state.playlists.firstOrNull { it.id == editingId }
    val isEditingInList = detailId == null && editingId != null && editingPlaylist != null

    // Legit in-screen state to dismiss first: system back closes the editor before leaving the tab.
    BackHandler(enabled = isEditingInList) { onEvent(PlaylistEvent.ExitEdit) }

    val artworkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (detailId != null && uri != null) {
            onEvent(PlaylistEvent.SetArtwork(detailId, uri.toString()))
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

    // NavHost already sits inside RythmNavHost's Scaffold padding, so this is a plain Box.
    Box(Modifier.fillMaxSize().background(screenPalette().background)) {
        if (detailId == null) {
            if (isEditingInList && editingId != null && editingPlaylist != null) {
                EditPlaylistScreen(
                    playlist = editingPlaylist,
                    songs = state.editSongs,
                    loaded = state.editingReady,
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
                }
            }
        } else {
            PlaylistDetail(
                playlistId = detailId,
                state = state,
                onBack = onBack,
                onEvent = onEvent,
                songById = songById,
                onSongClick = onSongClick,
                handlers = songHandlers,
                onSetArtwork = { artworkLauncher.launch(PickVisualMediaRequest()) },
                onSortSongs = { showSongSortSheet = true },
                currentSongId = currentSongId,
                modifier = Modifier.fillMaxSize(),
            )
        }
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

    if (showSongSortSheet && detailId != null) {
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

/** Shared top header matching the Library screen, with Add action. */
@Composable
private fun StitchPlaylistsHeader(onAdd: () -> Unit) {
    val palette = com.techpalle.rythm.ui.theme.libraryPalette()
    com.techpalle.rythm.ui.library.LibraryHeader(
        title = stringResource(R.string.playlists_title),
        onSearchClick = onAdd,
        trailing = {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(screenPalette().accent)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.create_playlist),
                    tint = screenPalette().onAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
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
            modifier = modifier.fillMaxWidth().bottomOverscrollStretch(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = listBottomPadding(),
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
            modifier = modifier.fillMaxWidth().bottomOverscrollStretch(),
            contentPadding = PaddingValues(bottom = listBottomPadding()),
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
                    .clip(RoundedCornerShape(12.dp))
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
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = openDetails),
        ) {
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
            .clip(RoundedCornerShape(12.dp))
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
                    tint = screenPalette().primaryText,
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
    playlistId: Long,
    state: PlaylistUiState,
    onBack: () -> Unit,
    onEvent: (PlaylistEvent) -> Unit,
    songById: (Long) -> Song?,
    onSongClick: (Song, List<Song>) -> Unit,
    handlers: PlaylistSongHandlers,
    onSetArtwork: () -> Unit,
    onSortSongs: () -> Unit,
    currentSongId: Long?,
    modifier: Modifier = Modifier,
) {
    val id = playlistId
    // The ViewModel loads songs for the last opened playlist. Only trust them when they
    // belong to THIS route's playlist, so a stale list never flashes while loading.
    val loaded = state.selectedId == id
    val songs = if (loaded) state.songs else emptyList()
    // Songs are already in the active sort order in state, so Play All and tapped-song
    // playback always follow exactly what the user sees.
    val queueSongs = songs.filter { it.available }.mapNotNull { songById(it.songId) }
    val playlist = state.playlists.firstOrNull { it.id == id }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAddSongsSheet by rememberSaveable(playlistId) { mutableStateOf(false) }
    var searching by rememberSaveable(playlistId) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(playlistId) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val closeSearch = {
        searching = false
        searchQuery = ""
        focusManager.clearFocus()
    }
    BackHandler(enabled = searching) { closeSearch() }
    LaunchedEffect(searching) {
        if (searching) focusRequester.requestFocus()
    }

    val visibleSongs = if (searchQuery.isBlank()) {
        songs
    } else {
        PlaylistDetailLogic.filterPlaylistSongs(songs, searchQuery, songById)
    }

    val listState = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val heroHeightPx = with(density) { (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.33f).toPx() }
    val zoomPx = remember { Animatable(0f) }
    val zoomScope = rememberCoroutineScope()
    val zoomConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput &&
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                ) {
                    val newVal = (zoomPx.value + available.y * 0.45f).coerceAtMost(with(density) { 180.dp.toPx() })
                    zoomScope.launch { zoomPx.snapTo(newVal) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (zoomPx.value > 0f) {
                    zoomScope.launch { zoomPx.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f)) }
                }
                return Velocity.Zero
            }
        }
    }
    // Read scroll state in the draw/derived layer so only the pinned bar's background
    // alpha updates while scrolling; the song list itself is not recomposed per frame.
    val headerFadeFraction by remember(listState, density) {
        androidx.compose.runtime.derivedStateOf {
            PlaylistDetailLogic.headerBackgroundFraction(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                fadeDistancePx = PlaylistDetailLogic.HEADER_FADE_DISTANCE_DP * density.density,
            )
        }
    }
    val headerBackgroundAlpha = if (searching) 1f else headerFadeFraction

    // Pinned top bar sits above the scrolling hero/list. Its background fades in as the
    // hero scrolls under it; the DropdownMenu is anchored to the pinned overflow button.
    Box(
        modifier
            .fillMaxWidth()
            .background(screenPalette().background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(zoomConnection)
                .bottomOverscrollStretch(),
            contentPadding = PaddingValues(bottom = listBottomPadding()),
        ) {
            item(key = "hero") {
                val collageUris = playlistCollageUris(songs, songById)
                Box(
                    Modifier.graphicsLayer {
                        // Draw-phase read: a pull frame never recomposes the list.
                        val heroScale = MotionLogic.heroZoom(-zoomPx.value, heroHeightPx, false)
                        scaleX = heroScale
                        scaleY = heroScale
                    },
                ) {
                    PlaylistHero(
                        artworkUri = playlist?.artworkUri,
                        collageUris = collageUris,
                        title = playlist?.name ?: "",
                        songCount = songs.size,
                        totalDurationMs = playlist?.totalDurationMs ?: 0L,
                    )
                }
            }
            item(key = "actions") {
                val hasSongs = queueSongs.isNotEmpty()
                PlaylistDetailActions(
                    enabled = hasSongs,
                    onPlayAll = { onEvent(PlaylistEvent.Play(id, false)) },
                    onShuffle = { onEvent(PlaylistEvent.Play(id, true)) },
                    onAddSongs = { showAddSongsSheet = true },
                )
            }

            if (songs.isEmpty()) {
                if (loaded) {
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
                }
            } else if (visibleSongs.isEmpty()) {
                item(key = "search_empty") {
                    Text(
                        text = stringResource(R.string.no_results, searchQuery.trim()),
                        style = StitchType.body,
                        color = screenPalette().secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp),
                    )
                }
            } else {
                itemsIndexed(visibleSongs, key = { _, item -> item.itemId }) { index, item ->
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

        PlaylistDetailTopBar(
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = headerBackgroundAlpha,
            searching = searching,
            query = searchQuery,
            playlistName = playlist?.name.orEmpty(),
            matchCount = visibleSongs.size,
            onQueryChange = { searchQuery = it },
            onCloseSearch = closeSearch,
            onOpenSearch = { searching = true },
            onClearQuery = { searchQuery = "" },
            onBack = onBack,
            menuExpanded = menuExpanded,
            onMenu = { menuExpanded = true },
            onMenuDismiss = { menuExpanded = false },
            onSortSongs = {
                menuExpanded = false
                onSortSongs()
            },
            onSetArtwork = {
                menuExpanded = false
                onSetArtwork()
            },
            focusRequester = focusRequester,
        )
    }

    if (showAddSongsSheet) {
        val existingIds = state.existingSongIds
        val availableSongs = remember(state.allSongs, existingIds) {
            PlaylistDetailLogic.songsNotInPlaylist(state.allSongs, existingIds)
        }
        AddSongsSheet(
            playlistName = playlist?.name.orEmpty(),
            availableSongs = availableSongs,
            libraryEmpty = state.allSongs.isEmpty(),
            onDismiss = { showAddSongsSheet = false },
            onConfirm = { selected ->
                showAddSongsSheet = false
                onEvent(PlaylistEvent.AddSongs(id, selected))
            },
        )
    }
}

/**
 * Fixed top bar for Playlist Details. When searching, the search field sits beside the
 * back button in the top row; below it a status row shows "Searching in {playlist}"
 * and the match count.
 */
@Composable
private fun PlaylistDetailTopBar(
    backgroundAlpha: Float,
    searching: Boolean,
    query: String,
    playlistName: String,
    matchCount: Int,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onBack: () -> Unit,
    menuExpanded: Boolean,
    onMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    onSortSongs: () -> Unit,
    onSetArtwork: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    val focusManager = LocalFocusManager.current
    Column(
        modifier
            .fillMaxWidth()
            .background(palette.background.copy(alpha = backgroundAlpha.coerceIn(0f, 1f))),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroCircleButton(onClick = if (searching) onCloseSearch else onBack) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = palette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (searching) {
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_in_playlist),
                            style = StitchType.body,
                            color = palette.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = onClearQuery, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.clear_search),
                                    tint = palette.secondaryText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    textStyle = StitchType.body.copy(color = palette.primaryText),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.accent.copy(alpha = 0.45f),
                        cursorColor = palette.accent,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
            } else {
                Spacer(Modifier.weight(1f))
                HeroCircleButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.search_in_playlist),
                        tint = palette.primaryText,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    HeroCircleButton(onClick = onMenu) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.playlist_options),
                            tint = palette.primaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = onMenuDismiss,
                        containerColor = palette.surface,
                    ) {
                        DropdownMenuItem(
                            onClick = onSortSongs,
                            text = {
                                Text(
                                    stringResource(R.string.sort_songs),
                                    style = StitchType.body,
                                    color = palette.primaryText,
                                )
                            },
                        )
                        DropdownMenuItem(
                            onClick = onSetArtwork,
                            text = {
                                Text(
                                    stringResource(R.string.set_artwork),
                                    style = StitchType.body,
                                    color = palette.primaryText,
                                )
                            },
                        )
                    }
                }
            }
        }
        if (searching) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.searching_in_playlist, playlistName),
                    style = StitchType.meta,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (matchCount == 1) {
                        stringResource(R.string.search_match_count, matchCount)
                    } else {
                        stringResource(R.string.search_matches_count, matchCount)
                    },
                    style = StitchType.meta,
                    color = palette.secondaryText,
                    maxLines = 1,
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
    onAddSongs: () -> Unit,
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
        Spacer(Modifier.width(10.dp))
        // Rounded-square "+" opens the multi-select add-songs sheet. Always enabled so
        // the sheet can explain when every library song is already in the playlist.
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(screenPalette().surfaceHigh)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onAddSongs),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.add_songs),
                tint = screenPalette().primaryText,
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

        // Title, count and duration are start-aligned (RTL-safe) with the same
        // horizontal inset as the song row cards below the hero.
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                style = StitchType.detailTitle,
                color = screenPalette().primaryText,
                maxLines = 2,
                textAlign = TextAlign.Start,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${
                    countLabel(songCount, R.string.song_count_one, R.string.song_count_other)
                } · ${formatDuration(totalDurationMs)}",
                style = StitchType.body,
                color = screenPalette().secondaryText,
                textAlign = TextAlign.Start,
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
 * Slow diagonal drifting artwork tile grid for playlists with no custom artwork.
 * Full-bleed (no leading/trailing padding): tiles are clipped by screen edges.
 * Offset is driven by an infinite transition and applied via graphicsLayer
 * (no recomposition per frame).
 */
@Composable
private fun PlaylistArtworkCarousel(uris: List<String?>, modifier: Modifier = Modifier) {
    val items = remember(uris) {
        val base = if (uris.isEmpty()) listOf<String?>(null) else uris.distinct().ifEmpty { listOf(null) }
        buildList {
            var i = 0
            while (size < 120) {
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
            animation = tween(durationMillis = 26000, easing = LinearEasing),
        ),
        label = "carouselProgress",
    )
    Box(modifier.clip(RectangleShape)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val gap = 10.dp
            // ~2.3-2.5 tiles visible across (tile ~40-45% of width).
            val tile = (maxWidth * 0.42f).coerceAtLeast(140.dp)
            val corner = (tile * 0.11f).coerceIn(14.dp, 18.dp)
            val tilePx = with(LocalDensity.current) { (tile + gap).toPx() }
            // Seamless loop: move by exactly one tile+gap and wrap via modulo in layout.
            val offsetPx = progress * tilePx
            val cols = 6
            val rows = 8
            // Full-bleed: no horizontal padding; clip at screen edges.
            Box(Modifier.fillMaxSize().clip(RectangleShape)) {
                Column(
                    Modifier.graphicsLayer {
                        rotationZ = -16f
                        translationX = -offsetPx * 0.85f
                        translationY = -offsetPx
                        // Scale up so rotation doesn't reveal empty corners.
                        scaleX = 1.35f
                        scaleY = 1.35f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.2f, 0.2f)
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
                                        .padding(end = gap, bottom = gap)
                                        .size(tile)
                                        .clip(RoundedCornerShape(corner)),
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