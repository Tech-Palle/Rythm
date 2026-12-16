package com.techpalle.rythm.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Folder
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongRow
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.libraryPalette

private val TAB_LABELS = listOf(
    R.string.tab_songs,
    R.string.tab_albums,
    R.string.tab_artists,
    R.string.tab_genres,
    R.string.tab_files,
)

/** Overflow-menu actions shared by every song row on Library surfaces. */
private data class SongRowHandlers(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    onOpenSettings: () -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onPlayAll: (List<Song>, QueueSource) -> Unit = { _, _ -> },
    onShuffleAll: (List<Song>, QueueSource) -> Unit = { _, _ -> },
    onShuffleAllLibrary: (List<Song>) -> Unit = {},
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    favouriteIds: Set<Long> = emptySet(),
    onToggleFavourite: (Long) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onShareSong: (Song) -> Unit = {},
    onDeleteSong: (Song) -> Unit = {},
    onSearchClick: () -> Unit = {},
) {
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    val handlers = SongRowHandlers(
        onPlayNext = onPlayNext,
        onGoToAlbum = { onEvent(LibraryEvent.OpenAlbum(it.id)) },
        onGoToArtist = { onEvent(LibraryEvent.OpenArtist(it.id)) },
        onAddToPlaylist = onAddToPlaylist,
        onDetails = { detailsSong = it },
        onShare = onShareSong,
        onDelete = { deleteCandidate = it },
        favouriteIds = favouriteIds,
        onToggleFavourite = { song -> onToggleFavourite(song.id) },
    )

    if (state.detail != null) {
        BackHandler { onEvent(LibraryEvent.Back) }
        DetailScreen(
            state = state,
            onEvent = onEvent,
            onSongClick = onSongClick,
            handlers = handlers,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
        )
    } else {
        LibraryHome(
            state = state,
            onEvent = onEvent,
            onSongClick = onSongClick,
            onOpenSettings = onOpenSettings,
            onAddToPlaylist = onAddToPlaylist,
            onPlayAll = onPlayAll,
            onShuffleAll = onShuffleAll,
            onShuffleAllLibrary = onShuffleAllLibrary,
            handlers = handlers,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            onSearchClick = onSearchClick,
        )
    }

    SongActionDialogs(
        detailsSong = detailsSong,
        deleteCandidate = deleteCandidate,
        onDismissDetails = { detailsSong = null },
        onDismissDelete = { deleteCandidate = null },
        onConfirmDelete = { song ->
            deleteCandidate = null
            onDeleteSong(song)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryHome(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayAll: (List<Song>, QueueSource) -> Unit,
    onShuffleAll: (List<Song>, QueueSource) -> Unit,
    onShuffleAllLibrary: (List<Song>) -> Unit,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
    onSearchClick: () -> Unit,
) {
    val songs = state.songs
    val albums = state.albums
    val artists = state.artists
    val genres = state.genres

    val palette = libraryPalette()
    val songsListState = rememberLazyListState()
    val albumsListState = rememberLazyListState()
    val artistsListState = rememberLazyListState()
    val genresListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()

    val tab = LibraryTab.fromIndex(state.tab)
    val filteredCounts = intArrayOf(
        songs.size,
        albums.size,
        artists.size,
        genres.size,
        state.folders.size,
    )
    val countText = when (tab) {
        LibraryTab.SONGS -> countLabel(filteredCounts[0], R.string.song_count_one, R.string.song_count_other)
        LibraryTab.ALBUMS -> countLabel(filteredCounts[1], R.string.album_count_one, R.string.album_count_other)
        LibraryTab.ARTISTS -> countLabel(filteredCounts[2], R.string.artist_count_one, R.string.artist_count_other)
        LibraryTab.GENRES -> countLabel(filteredCounts[3], R.string.genre_count_one, R.string.genre_count_other)
        LibraryTab.FOLDERS -> countLabel(filteredCounts[4], R.string.folder_count_one, R.string.folder_count_other)
    }
    val choice = state.sortChoices.getValue(tab)

    Column(Modifier.fillMaxSize().background(palette.background)) {
        LibraryHeader(
            title = stringResource(R.string.library_title),
            onSearchClick = onSearchClick,
        )
        LibraryTabStrip(
            labels = TAB_LABELS,
            selectedIndex = state.tab,
            onSelect = { onEvent(LibraryEvent.SelectTab(it)) },
        )
        LibraryActionHeader(
            countText = countText,
            sortOptions = sortOptionsFor(tab),
            selectedSortKey = choice.key,
            ascending = choice.ascending,
            onSelectSortKey = { onEvent(LibraryEvent.SortKeySelected(tab, it)) },
            onSelectSortDirection = { onEvent(LibraryEvent.SortDirectionSelected(tab, it)) },
            onPlayAll = if (tab == LibraryTab.SONGS) {
                { onPlayAll(songs, QueueSource.LIBRARY) }
            } else {
                null
            },
            onShuffle = if (tab == LibraryTab.SONGS) {
                { onShuffleAllLibrary(songs) }
            } else {
                null
            },
        )

        var dragAccum by remember { mutableFloatStateOf(0f) }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(state.tab) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragAccum > 120f -> onEvent(LibraryEvent.SelectTab((state.tab - 1).coerceAtLeast(0)))
                                dragAccum < -120f -> onEvent(LibraryEvent.SelectTab((state.tab + 1).coerceAtMost(4)))
                            }
                            dragAccum = 0f
                        },
                        onHorizontalDrag = { _, amount -> dragAccum += amount },
                    )
                },
        ) {
            when {
                !state.permissionGranted -> PermissionDenied(onOpenSettings)
                state.isLoading && state.songs.isEmpty() -> Loading()
                state.songs.isEmpty() -> EmptyLibrary()
                else -> when (state.tab) {
                    0 -> SongList(songs, onSongClick, handlers, currentSongId, isPlaying, songsListState)
                    1 -> AlbumList(albums, albumsListState) { onEvent(LibraryEvent.OpenAlbum(it)) }
                    2 -> ArtistList(artists, artistsListState) { onEvent(LibraryEvent.OpenArtist(it)) }
                    3 -> GenreList(genres, genresListState) { onEvent(LibraryEvent.OpenGenre(it)) }
                    4 -> FolderList(state.folders, foldersListState) { onEvent(LibraryEvent.OpenFolder(it)) }
                }
            }
        }
    }
}

@Composable
private fun countLabel(count: Int, oneRes: Int, otherRes: Int): String =
    stringResource(if (count == 1) oneRes else otherRes, count)

private fun sortOptionsFor(tab: LibraryTab): List<SortOption> = when (tab) {
    LibraryTab.SONGS -> listOf(
        SortOption(LibrarySort.KEY_TITLE, R.string.sort_by_title),
        SortOption(LibrarySort.KEY_ARTIST, R.string.sort_by_artist),
        SortOption(LibrarySort.KEY_ALBUM, R.string.sort_by_album),
        SortOption(LibrarySort.KEY_DATE_ADDED, R.string.sort_by_date_added),
        SortOption(LibrarySort.KEY_DURATION, R.string.sort_by_duration),
    )
    LibraryTab.ALBUMS -> listOf(
        SortOption(LibrarySort.KEY_TITLE, R.string.sort_by_title),
        SortOption(LibrarySort.KEY_ARTIST, R.string.sort_by_artist),
        SortOption(LibrarySort.KEY_YEAR, R.string.sort_by_year),
        SortOption(LibrarySort.KEY_SONG_COUNT, R.string.sort_by_song_count),
    )
    LibraryTab.ARTISTS -> listOf(
        SortOption(LibrarySort.KEY_NAME, R.string.sort_by_name),
        SortOption(LibrarySort.KEY_SONG_COUNT, R.string.sort_by_song_count),
        SortOption(LibrarySort.KEY_ALBUM_COUNT, R.string.sort_by_album_count),
    )
    LibraryTab.GENRES -> listOf(
            SortOption(LibrarySort.KEY_NAME, R.string.sort_by_name),
            SortOption(LibrarySort.KEY_SONG_COUNT, R.string.sort_by_song_count),
        )
        LibraryTab.FOLDERS -> listOf(
            SortOption(LibrarySort.KEY_NAME, R.string.sort_by_name),
        )
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
) {
    val source = when (state.detail) {
        is LibraryDetail.AlbumDetail -> QueueSource.ALBUM
        is LibraryDetail.ArtistDetail -> QueueSource.ARTIST
        is LibraryDetail.GenreDetail -> QueueSource.GENRE
                is LibraryDetail.FolderDetail -> QueueSource.LIBRARY
                null -> QueueSource.LIBRARY
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.detailTitle) },
                navigationIcon = {
                    IconButton(onClick = { onEvent(LibraryEvent.Back) }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
            ) {
                val artistDetail = state.detail as? LibraryDetail.ArtistDetail
                val artistArtwork = state.artists.firstOrNull { it.id == artistDetail?.id }?.artworkUri
                    ?: state.detailAlbums.firstOrNull()?.artworkUri
                if (artistDetail != null) {
                    item {
                        ArtistHeader(
                            artworkUri = artistArtwork,
                            songCount = state.detailSongs.size,
                            albumCount = state.detailAlbums.size,
                        )
                    }
                }
                if (state.detail is LibraryDetail.ArtistDetail && state.detailAlbums.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.albums_count, state.detailAlbums.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                items(state.detailAlbums, key = { it.id }) { album ->
                    AlbumRow(album = album, onClick = { onEvent(LibraryEvent.OpenAlbum(album.id)) })
                }
            }
            if (state.detailSongs.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.songs_count, state.detailSongs.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                items(state.detailSongs, key = { it.id }) { song ->
                    LibrarySongRow(
                        song = song,
                        handlers = handlers,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onClick = { onSongClick(song, state.detailSongs, source) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongList(
    songs: List<Song>,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
    listState: LazyListState? = null,
) {
    val state = listState ?: rememberLazyListState()
    val palette = libraryPalette()
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
    ) {
        items(songs, key = { it.id }) { song ->
            LibrarySongRow(
                song = song,
                handlers = handlers,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onClick = { onSongClick(song, songs, QueueSource.LIBRARY) },
            )
        }
    }
}

/** The uniform song row, wired to this screen's overflow handlers. */
@Composable
private fun LibrarySongRow(
    song: Song,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val palette = libraryPalette()
    val current = song.id == currentSongId
    SongRow(
        song = song,
        isCurrentlyPlaying = current,
        isUnavailable = !song.isAvailable,
        isPlaying = isPlaying,
        dense = true,
        showArtworkWhenPlaying = true,
        highlightFill = if (current) palette.rowHighlightFill else null,
        highlightBorder = if (current) palette.rowHighlightBorder else null,
        titleColorOverride = if (current) palette.accent else null,
        isFavourite = song.id in handlers.favouriteIds,
        onToggleFavourite = handlers.onToggleFavourite,
        showFavouriteIndicator = true,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp),
        onPlayNext = handlers.onPlayNext,
        onGoToAlbum = handlers.onGoToAlbum,
        onGoToArtist = handlers.onGoToArtist,
        onAddToPlaylist = handlers.onAddToPlaylist,
        onDetails = handlers.onDetails,
        onShare = handlers.onShare,
        onDelete = handlers.onDelete,
    )
}

@Composable
private fun AlbumList(
    albums: List<Album>,
    listState: LazyListState? = null,
    onClick: (Long) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
    ) {
        items(albums, key = { it.id }) { album -> AlbumRow(album) { onClick(album.id) } }
    }
}

@Composable
private fun ArtistList(
    artists: List<Artist>,
    listState: LazyListState? = null,
    onClick: (Long) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
    ) {
        items(artists, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name) },
                supportingContent = {
                    Text(
                        stringResource(R.string.songs_count, artist.songCount) +
                            " · " + stringResource(R.string.albums_count, artist.albumCount)
                    )
                },
                leadingContent = {
                                    val uri = artist.artworkUri
                                    if (uri != null) {
                                        Artwork(uri)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                                .padding(8.dp),
                                        )
                                    }
                                },
                modifier = Modifier.clickable { onClick(artist.id) },
            )
        }
    }
}

@Composable
private fun GenreList(
    genres: List<Genre>,
    listState: LazyListState? = null,
    onClick: (Long) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
    ) {
        items(genres, key = { it.id }) { genre ->
            ListItem(
                headlineContent = { Text(genre.name) },
                supportingContent = { Text(stringResource(R.string.songs_count, genre.songCount)) },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(8.dp),
                    )
                },
                modifier = Modifier.clickable { onClick(genre.id) },
            )
        }
    }
}

@Composable
private fun FolderList(
    folders: List<Folder>,
    listState: LazyListState? = null,
    onClick: (String) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
    ) {
        items(folders, key = { it.path }) { folder ->
            ListItem(
                headlineContent = { Text(folder.name) },
                supportingContent = {
                    Text(stringResource(R.string.songs_count, folder.songCount))
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(8.dp),
                    )
                },
                modifier = Modifier.clickable { onClick(folder.path) },
            )
        }
    }
}

@Composable
private fun AlbumRow(album: Album, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(album.title) },
        supportingContent = {
            Text(stringResource(R.string.song_item, album.artist, stringResource(R.string.songs_count, album.songCount)))
        },
        leadingContent = { Artwork(uri = album.artworkUri) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun Artwork(uri: String?) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = uri,
            contentDescription = stringResource(R.string.album_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ArtistHeader(
    artworkUri: String?,
    songCount: Int,
    albumCount: Int,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artworkUri != null) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(R.string.songs_count, songCount) +
                " · " + stringResource(R.string.albums_count, albumCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun EmptyLibrary() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(stringResource(R.string.empty_library_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.empty_library_body))
    }
}

@Composable
private fun PermissionDenied(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = stringResource(R.string.permission_needed_icon),
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.size(16.dp))
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.permission_body))
        Spacer(Modifier.size(16.dp))
        androidx.compose.material3.Button(onClick = onOpenSettings) {
            Text(stringResource(R.string.open_settings))
        }
    }
}
