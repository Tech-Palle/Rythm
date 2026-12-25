package com.techpalle.rythm.ui.favourites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.techpalle.rythm.ui.components.AlphabetFastScroller
import com.techpalle.rythm.ui.components.FastScrollerLogic
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import com.techpalle.rythm.ui.components.LocalSnackbarHostState
import com.techpalle.rythm.ui.components.RythmMessage
import com.techpalle.rythm.ui.components.RythmSnackbarHost
import com.techpalle.rythm.ui.components.rememberRythmSnackbarController
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.techpalle.rythm.ui.components.GlassIconButton
import com.techpalle.rythm.ui.components.LocalAddToQueue
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.components.SortSheetOption
import com.techpalle.rythm.ui.components.StagedSortSheet
import com.techpalle.rythm.ui.components.StitchCountActions
import com.techpalle.rythm.ui.components.StitchSongOptionsSheet
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.formatTotalDuration
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import com.techpalle.rythm.ui.library.librarySortIcon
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
    onSearchClick: () -> Unit = {},
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
) {
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    var moreSong by remember { mutableStateOf<Song?>(null) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = LocalSnackbarHostState.current
    val snackbar = rememberRythmSnackbarController()
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.removed_from_favourites)
    val undoLabel = stringResource(R.string.undo)

    // StitchSongRow highlights the selected track by id, so `isPlaying` is only kept
    // for callers passing the player state.

    fun toggleWithUndo(song: Song) {
        onEvent(FavouriteEvent.Toggle(song.id))
        scope.launch {
            snackbar.show(
                RythmMessage(
                    message = removedMessage,
                    actionLabel = undoLabel,
                    onAction = { onEvent(FavouriteEvent.Toggle(song.id)) },
                ),
            )
        }
    }

    val countText = countLabel(
        state.songs.size,
        R.string.song_count_one,
        R.string.song_count_other,
    )
    val summaryDuration = formatTotalDuration(
        durationMs = state.songs.sumOf { it.durationMs },
        hoursMinutesPattern = stringResource(R.string.duration_summary_hours_minutes),
        hoursPattern = stringResource(R.string.duration_summary_hours),
        minutesPattern = stringResource(R.string.duration_summary_minutes),
    )
    val summary = "$countText · $summaryDuration"

    Scaffold(
        containerColor = screenPalette().background,
        // RythmNavHost already consumed the status-bar inset exactly once.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { RythmSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(screenPalette().background)
                .padding(padding),
        ) {
            FavouritesHeader(onSearchClick = onSearchClick)
            HorizontalDivider(color = screenPalette().divider)
            Spacer(Modifier.height(12.dp))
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
                enabled = state.songs.isNotEmpty(),
            )
            Spacer(Modifier.height(12.dp))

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
                val favListState = rememberLazyListState()
                val favIndex = remember(state.songs, state.sortChoice.key, state.sortChoice.ascending) {
                    FastScrollerLogic.indexByLetter(
                        state.songs,
                        { it.title },
                        descending = !state.sortChoice.ascending,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = favListState,
                        modifier = Modifier.bottomOverscrollStretch(),
                        contentPadding = PaddingValues(bottom = listBottomPadding()),
                    ) {
                        items(state.songs, key = { it.id }) { song ->
                            StitchSongRow(
                                song = song,
                                isPlaying = song.id == currentSongId,
                                showFavourite = true,
                                isFavourite = true,
                                horizontalInset = 12.dp,
                                metaStyle = StitchType.mono,
                                onPlay = { onSongClick(song, state.songs) },
                                onFavourite = { toggleWithUndo(song) },
                                onMore = { moreSong = song },
                            )
                        }
                    }
                    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    if (!isLandscape && FastScrollerLogic.shouldShow(state.songs.size, state.sortChoice.key)) {
                        Box(Modifier.fillMaxSize().padding(top = 10.dp, bottom = listBottomPadding())) {
                            AlphabetFastScroller(
                                indexByLetter = favIndex,
                                onJump = { target ->
                                    scope.launch { favListState.scrollToItem(target) }
                                    Unit
                                },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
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
            countText = countText,
            onDismiss = { showSortSheet = false },
            onSelectKey = { onEvent(FavouriteEvent.SortKeySelected(it)) },
            onSelectDirection = { onEvent(FavouriteEvent.SortDirectionSelected(it)) },
        )
    }

    val addToQueue = LocalAddToQueue.current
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
            onAddToQueue = {
                moreSong = null
                addToQueue(song)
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

/** Dark header: square waveform mark, Playfair title, circular search button. */
@Composable
private fun FavouritesHeader(
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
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
        Spacer(Modifier.width(8.dp))
        GlassIconButton(
            icon = Icons.Filled.Search,
            contentDescription = stringResource(R.string.search),
            onClick = onSearchClick,
            size = 48.dp,
            iconSize = 20.dp,
        )
    }
}

/** Favourites sort: staged selection with Apply/Cancel via the shared sheet. */
@Composable
private fun StitchSortSheet(
    options: List<SortOption>,
    selectedKey: String,
    ascending: Boolean,
    countText: String,
    onDismiss: () -> Unit,
    onSelectKey: (String) -> Unit,
    onSelectDirection: (Boolean) -> Unit,
) {
    StagedSortSheet(
        title = stringResource(R.string.sort),
        countText = countText,
        options = options.map {
            SortSheetOption(it.key, stringResource(it.labelRes), librarySortIcon(it.key))
        },
        applied = SortChoice(selectedKey, ascending),
        onApply = { choice ->
            if (choice.key != selectedKey) onSelectKey(choice.key)
            if (choice.ascending != ascending) onSelectDirection(choice.ascending)
        },
        onDismiss = onDismiss,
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
