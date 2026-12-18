package com.techpalle.rythm.ui.favourites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.StitchActionRow
import com.techpalle.rythm.ui.components.StitchBottomSheet
import com.techpalle.rythm.ui.components.StitchCountActions
import com.techpalle.rythm.ui.components.StitchSheetDivider
import com.techpalle.rythm.ui.components.StitchSongOptionsSheet
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavouritesScreen(
    state: FavouritesUiState,
    onEvent: (FavouriteEvent) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayAll: (List<Song>, QueueSource) -> Unit,
    onShuffleAll: (List<Song>, QueueSource) -> Unit,
    onPlayNext: (Song) -> Unit,
    onGoToAlbum: (Album) -> Unit,
    onGoToArtist: (Artist) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
) {
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    var moreSong by remember { mutableStateOf<Song?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.removed_from_favourites)
    val undoLabel = stringResource(R.string.undo)

    // Public signature is unchanged for NavHost callers. StitchSongRow highlights the
    // selected track by id, so `isPlaying` is no longer needed for the row indicator.

    fun toggleWithUndo(song: Song) {
        onEvent(FavouriteEvent.Toggle(song.id))
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = removedMessage,
                actionLabel = undoLabel,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onEvent(FavouriteEvent.Toggle(song.id))
            }
        }
    }

    val countText = countLabel(
        state.songs.size,
        R.string.song_count_one,
        R.string.song_count_other,
    )
    val summary = "$countText · ${formatDuration(state.songs.sumOf { it.durationMs })}"

    Scaffold(
        containerColor = screenPalette().background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = screenPalette().surfaceHigh,
                    contentColor = screenPalette().primaryText,
                    actionColor = screenPalette().accent,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(screenPalette().background)
                .padding(padding),
        ) {
            FavouritesHeader()
            HorizontalDivider(color = screenPalette().divider)
            StitchCountActions(
                countText = summary,
                onPlay = {
                    if (state.songs.isNotEmpty()) {
                        onPlayAll(state.songs, QueueSource.FAVOURITES)
                    }
                },
                onShuffle = {
                    if (state.songs.isNotEmpty()) {
                        onShuffleAll(state.songs, QueueSource.FAVOURITES)
                    }
                },
                onSort = { showSortSheet = true },
            )

            if (state.songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.favourites_empty_body),
                        style = StitchType.body,
                        color = screenPalette().secondaryText,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
                ) {
                    items(state.songs, key = { it.id }) { song ->
                        StitchSongRow(
                            song = song,
                            isPlaying = song.id == currentSongId,
                            showFavourite = true,
                            isFavourite = true,
                            onPlay = { onSongClick(song, state.songs) },
                            onFavourite = { toggleWithUndo(song) },
                            onMore = { moreSong = song },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        StitchSortSheet(
            options = favouriteSortOptions(),
            selectedKey = state.sortChoice.key,
            ascending = state.sortChoice.ascending,
            onDismiss = { showSortSheet = false },
            onSelectKey = { onEvent(FavouriteEvent.SortKeySelected(it)) },
            onSelectDirection = { onEvent(FavouriteEvent.SortDirectionSelected(it)) },
        )
    }

    moreSong?.let { song ->
        StitchSongOptionsSheet(
            song = song,
            isFavourite = true,
            onDismiss = { moreSong = null },
            onToggleFavourite = {
                moreSong = null
                toggleWithUndo(song)
            },
            onPlayNext = {
                moreSong = null
                onPlayNext(song)
            },
            onGoToAlbum = {
                moreSong = null
                onGoToAlbum(
                    Album(
                        id = song.albumId,
                        title = song.album,
                        artist = song.artist,
                        songCount = 0,
                        artworkUri = song.artworkUri,
                    ),
                )
            },
            onGoToArtist = {
                moreSong = null
                onGoToArtist(
                    Artist(
                        id = song.artistId,
                        name = song.artist,
                        albumCount = 0,
                        songCount = 0,
                    ),
                )
            },
            onAddToPlaylist = {
                moreSong = null
                onAddToPlaylist(song)
            },
            onDetails = {
                moreSong = null
                detailsSong = song
            },
            onShare = {
                moreSong = null
                onShare(song)
            },
            onDelete = {
                moreSong = null
                deleteCandidate = song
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

/** Dark header: square waveform mark, Playfair title. No trailing search icon: this
 * screen has no search-navigation callback from NavHost. */
@Composable
private fun FavouritesHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(screenPalette().surface)
                .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(10.dp, 18.dp, 26.dp, 14.dp).forEach { barHeight ->
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = barHeight)
                            .clip(RoundedCornerShape(2.dp))
                            .background(screenPalette().accent),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.favourites_title),
            style = StitchType.screenTitle,
            color = screenPalette().primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Sort options and direction in a dark Stitch bottom sheet, wired to the same
 * FavouriteEvent sort events used by the old popup menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StitchSortSheet(
    options: List<SortOption>,
    selectedKey: String,
    ascending: Boolean,
    onDismiss: () -> Unit,
    onSelectKey: (String) -> Unit,
    onSelectDirection: (Boolean) -> Unit,
) {
    StitchBottomSheet(onDismiss = onDismiss) {
        Text(
            text = stringResource(R.string.sort),
            style = StitchType.sectionTitle,
            color = screenPalette().primaryText,
        )
        Spacer(Modifier.height(4.dp))
        options.forEach { option ->
            val selected = option.key == selectedKey
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onDismiss()
                        onSelectKey(option.key)
                    }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = screenPalette().accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(option.labelRes),
                    style = StitchType.body,
                    color = if (selected) screenPalette().accent else screenPalette().primaryText,
                )
            }
        }
        StitchSheetDivider()
        StitchActionRow(
            icon = Icons.Filled.KeyboardArrowUp,
            label = stringResource(R.string.ascending),
            tint = if (ascending) screenPalette().accent else screenPalette().primaryText,
            onClick = {
                onDismiss()
                onSelectDirection(true)
            },
        )
        StitchActionRow(
            icon = Icons.Filled.KeyboardArrowDown,
            label = stringResource(R.string.descending),
            tint = if (!ascending) screenPalette().accent else screenPalette().primaryText,
            onClick = {
                onDismiss()
                onSelectDirection(false)
            },
        )
    }
}

@Composable
private fun countLabel(count: Int, oneRes: Int, otherRes: Int): String =
    stringResource(if (count == 1) oneRes else otherRes, count)

private fun favouriteSortOptions(): List<SortOption> = listOf(
    SortOption(LibrarySort.KEY_DATE_ADDED, R.string.sort_by_date_added),
    SortOption(LibrarySort.KEY_TITLE, R.string.sort_by_title),
    SortOption(LibrarySort.KEY_ARTIST, R.string.sort_by_artist),
    SortOption(LibrarySort.KEY_ALBUM, R.string.sort_by_album),
    SortOption(LibrarySort.KEY_DURATION, R.string.sort_by_duration),
)
