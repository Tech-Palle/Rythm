package com.techpalle.rythm.ui.favourites

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.components.CountActionHeader
import com.techpalle.rythm.ui.components.RythmTopBar
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongRow
import com.techpalle.rythm.ui.components.SortMenu
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.library.LibrarySort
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
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.removed_from_favourites)
    val undoLabel = stringResource(R.string.undo)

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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            RythmTopBar(
                title = stringResource(R.string.favourites_title),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            CountActionHeader(
                countText = countLabel(
                    state.songs.size,
                    R.string.song_count_one,
                    R.string.song_count_other,
                ),
            ) {
                TextButton(
                    onClick = { onPlayAll(state.songs, QueueSource.FAVOURITES) },
                    enabled = state.songs.isNotEmpty(),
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
                    onClick = { onShuffleAll(state.songs, QueueSource.FAVOURITES) },
                    enabled = state.songs.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.shuffle_all))
                }
                SortMenu(
                    options = favouriteSortOptions(),
                    selectedKey = state.sortChoice.key,
                    ascending = state.sortChoice.ascending,
                    onSelectKey = { onEvent(FavouriteEvent.SortKeySelected(it)) },
                    onSelectDirection = { onEvent(FavouriteEvent.SortDirectionSelected(it)) },
                )
            }

            if (state.songs.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.favourites_empty_body),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            } else {
                LazyColumn(
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
                ) {
                    items(state.songs, key = { it.id }) { song ->
                        SongRow(
                            song = song,
                            isCurrentlyPlaying = song.id == currentSongId,
                            isUnavailable = !song.isAvailable,
                            isPlaying = isPlaying,
                            isFavourite = true,
                            onToggleFavourite = { toggleWithUndo(it) },
                            showFavouriteIndicator = true,
                            onClick = { onSongClick(song, state.songs) },
                            onPlayNext = onPlayNext,
                            onGoToAlbum = onGoToAlbum,
                            onGoToArtist = onGoToArtist,
                            onAddToPlaylist = onAddToPlaylist,
                            onDetails = { detailsSong = it },
                            onShare = onShare,
                            onDelete = { deleteCandidate = it },
                        )
                    }
                }
            }
        }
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
private fun countLabel(count: Int, oneRes: Int, otherRes: Int): String =
    stringResource(if (count == 1) oneRes else otherRes, count)

private fun favouriteSortOptions(): List<SortOption> = listOf(
    SortOption(LibrarySort.KEY_DATE_ADDED, R.string.sort_by_date_added),
    SortOption(LibrarySort.KEY_TITLE, R.string.sort_by_title),
    SortOption(LibrarySort.KEY_ARTIST, R.string.sort_by_artist),
    SortOption(LibrarySort.KEY_ALBUM, R.string.sort_by_album),
    SortOption(LibrarySort.KEY_DURATION, R.string.sort_by_duration),
)
