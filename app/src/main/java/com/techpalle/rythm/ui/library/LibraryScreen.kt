package com.techpalle.rythm.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.RythmScreenHeader
import com.techpalle.rythm.ui.components.RythmScreenScaffold
import com.techpalle.rythm.ui.library.LibraryTabStrip
import com.techpalle.rythm.ui.components.LocalAddToQueue
import com.techpalle.rythm.ui.components.DetailTopBar
import com.techpalle.rythm.ui.components.HideOnScrollController
import com.techpalle.rythm.ui.components.hideOnScrollConnection
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.AlphabetFastScroller
import com.techpalle.rythm.ui.components.FastScrollerLogic
import com.techpalle.rythm.ui.components.LargeTitleHeader
import com.techpalle.rythm.ui.motion.MotionLogic
import com.techpalle.rythm.ui.components.LocalTogglePlayPause
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import com.techpalle.rythm.ui.navigation.ScreenBreakpoints
import com.techpalle.rythm.ui.components.StitchHeroArtwork
import com.techpalle.rythm.ui.components.StitchPlayShuffleRow
import com.techpalle.rythm.ui.components.StitchPill
import com.techpalle.rythm.ui.components.StitchScreenHeader
import com.techpalle.rythm.ui.components.StitchSectionHeader
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Folder
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongRow
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.SortOption
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.libraryPalette
import com.techpalle.rythm.ui.theme.screenPalette
import com.techpalle.rythm.ui.library.LibrarySortSheet
import com.techpalle.rythm.ui.library.LibrarySortUiOption
import com.techpalle.rythm.ui.library.librarySortIcon
import com.techpalle.rythm.ui.components.StitchSongOptionsSheet
import com.techpalle.rythm.domain.HomeData
import com.techpalle.rythm.ui.home.HomeActions
import com.techpalle.rythm.ui.home.HomeForYou
import com.techpalle.rythm.ui.home.HomeListKind

private val TAB_LABELS = listOf(
    R.string.tab_for_you,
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
    homeState: HomeData = HomeData(),
    onOpenHomeList: (HomeListKind) -> Unit = {},
    onOpenFavourites: () -> Unit = {},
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
    val homeActions = HomeActions(
        onPlayList = { list, source -> onPlayAll(list, source) },
        onPlayFrom = { song, list, source -> onSongClick(song, list, source) },
        onOpenList = onOpenHomeList,
        onOpenFavourites = onOpenFavourites,
        onOpenAlbum = { id -> onEvent(LibraryEvent.OpenAlbum(id)) },
        onOpenArtist = { id -> onEvent(LibraryEvent.OpenArtist(id)) },
        onPlayNext = { onPlayNext(it) },
        onAddToPlaylist = { onAddToPlaylist(it) },
        onDetails = { detailsSong = it },
        onShare = { onShareSong(it) },
        onDelete = { deleteCandidate = it },
        onToggleFavourite = { onToggleFavourite(it.id) },
        favouriteIds = favouriteIds,
        currentSongId = currentSongId,
        isPlaying = isPlaying,
    )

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
        homeState = homeState,
        homeActions = homeActions,
    )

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
    homeState: HomeData,
    homeActions: HomeActions,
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
    val homeListState = rememberLazyListState()

    val tab = LibraryTab.fromIndex(state.tab)
    val filteredCounts = intArrayOf(
        songs.size,
        albums.size,
        artists.size,
        genres.size,
        state.folders.size,
    )
    val countText = when (tab) {
        LibraryTab.FOR_YOU -> ""
        LibraryTab.SONGS -> countLabel(filteredCounts[0], R.string.song_count_one, R.string.song_count_other)
        LibraryTab.ALBUMS -> countLabel(filteredCounts[1], R.string.album_count_one, R.string.album_count_other)
        LibraryTab.ARTISTS -> countLabel(filteredCounts[2], R.string.artist_count_one, R.string.artist_count_other)
        LibraryTab.GENRES -> countLabel(filteredCounts[3], R.string.genre_count_one, R.string.genre_count_other)
        LibraryTab.FOLDERS -> {
            val folderSongs = state.folders.sumOf { it.songCount }
            countLabel(filteredCounts[4], R.string.folder_count_one, R.string.folder_count_other) +
                " \u2022 " +
                countLabel(folderSongs, R.string.song_count_one, R.string.song_count_other)
        }
    }
    val choice = state.sortChoices.getValue(tab)
    var showSortSheet by rememberSaveable { mutableStateOf(false) }

    val albumsGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val genresGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val pagerState = rememberPagerState(
        initialPage = state.tab.coerceIn(0, TAB_LABELS.lastIndex),
        pageCount = { TAB_LABELS.size },
    )
    val pageScope = rememberCoroutineScope()
    val animationsEnabled = rememberAnimationsEnabled()

    // Action bar hide-on-scroll: same non-consuming state machine as the host bottom nav.
    // The bar overlays the pager and only slides/fades; the list viewport never resizes.
    val actionBarController = remember { HideOnScrollController() }
    val context = LocalContext.current
    val density = LocalDensity.current
    val albumViewModeState = rememberUpdatedState(state.albumViewMode)
    var actionBarHeightPx by remember { mutableIntStateOf(0) }
    val actionBarHeight = if (actionBarHeightPx > 0) {
        with(density) { actionBarHeightPx.toDp() }
    } else {
        LibraryActionHeaderHeight
    }
    val actionBarFraction by animateFloatAsState(
        targetValue = if (actionBarController.visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "libraryActionBarFraction",
    )
    val actionBarAtTopState = remember {
        derivedStateOf {
            when (pagerState.currentPage) {
                0 -> homeListState.firstVisibleItemIndex == 0 &&
                    homeListState.firstVisibleItemScrollOffset == 0
                1 -> songsListState.firstVisibleItemIndex == 0 &&
                    songsListState.firstVisibleItemScrollOffset == 0
                2 -> if (albumViewModeState.value == LibraryViewMode.GRID) {
                    albumsGridState.firstVisibleItemIndex == 0 &&
                        albumsGridState.firstVisibleItemScrollOffset == 0
                } else {
                    albumsListState.firstVisibleItemIndex == 0 &&
                        albumsListState.firstVisibleItemScrollOffset == 0
                }
                3 -> artistsListState.firstVisibleItemIndex == 0 &&
                    artistsListState.firstVisibleItemScrollOffset == 0
                4 -> genresGridState.firstVisibleItemIndex == 0 &&
                    genresGridState.firstVisibleItemScrollOffset == 0
                else -> foldersListState.firstVisibleItemIndex == 0 &&
                    foldersListState.firstVisibleItemScrollOffset == 0
            }
        }
    }
    val actionBarAtTop by actionBarAtTopState
    val actionBarNestedScroll = remember(actionBarController, density) {
        hideOnScrollConnection(
            controller = actionBarController,
            density = density,
            atTop = { actionBarAtTopState.value },
            // Never hide for touch exploration / TalkBack users.
            accessibilityEnabled = {
                val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE)
                    as? android.view.accessibility.AccessibilityManager
                am?.isTouchExplorationEnabled == true
            },
        )
    }
    // A new tab or non-scrollable content always shows the bar again.
    LaunchedEffect(pagerState.settledPage) {
        actionBarController.show()
        val page = pagerState.settledPage
        if (page != state.tab) onEvent(LibraryEvent.SelectTab(page))
    }
    LaunchedEffect(actionBarAtTop) {
        if (actionBarAtTop) actionBarController.show()
    }
    val hasScrollableContent = state.permissionGranted && state.songs.isNotEmpty()
    LaunchedEffect(hasScrollableContent) {
        if (!hasScrollableContent) actionBarController.show()
    }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        LibraryTopHeader(
            title = stringResource(R.string.library_title),
            labels = TAB_LABELS,
            selectedIndex = pagerState.currentPage,
            onSearchClick = onSearchClick,
            onSelect = { page ->
                pageScope.launch {
                    pagerState.animateScrollToPage(
                        page,
                        animationSpec = if (animationsEnabled) RythmMotion.pageSettle else
                            androidx.compose.animation.core.tween(1),
                    )
                }
                onEvent(LibraryEvent.SelectTab(page))
            },
        )
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .nestedScroll(actionBarNestedScroll),
        ) {
            when {
                !state.permissionGranted -> PermissionDenied(onOpenSettings)
                state.isLoading && state.songs.isEmpty() -> Loading()
                state.songs.isEmpty() -> EmptyLibrary()
                else -> HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    key = { it },
                ) { page ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val offset =
                                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                alpha = MotionLogic.pageBlendAlpha(offset)
                                if (animationsEnabled) {
                                    val s = MotionLogic.pageBlendScale(offset, false)
                                    scaleX = s
                                    scaleY = s
                                }
                            },
                    ) {
                        when (page) {
                            0 -> HomeForYou(
                                home = homeState,
                                listState = homeListState,
                                actions = homeActions,
                            )
                            1 -> SongList(
                                songs,
                                onSongClick,
                                handlers,
                                currentSongId,
                                isPlaying,
                                songsListState,
                                topContentPadding = actionBarHeight,
                            )
                            2 -> Crossfade(targetState = state.albumViewMode, label = "albumsView") { mode ->
                                when (mode) {
                                    LibraryViewMode.GRID -> AlbumGrid(
                                        albums = albums,
                                        songs = songs,
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        onPlayAlbum = { album ->
                                            val albumSongs = songs.filter { it.albumId == album.id }
                                            if (albumSongs.isNotEmpty()) onSongClick(albumSongs.first(), albumSongs, QueueSource.ALBUM)
                                        },
                                        gridState = albumsGridState,
                                        topContentPadding = actionBarHeight,
                                    ) { onEvent(LibraryEvent.OpenAlbum(it)) }
                                    LibraryViewMode.LIST -> AlbumList(
                                        albums = albums,
                                        songs = songs,
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        listState = albumsListState,
                                        topContentPadding = actionBarHeight,
                                        onPlayAlbum = { album ->
                                            val albumSongs = songs.filter { it.albumId == album.id }
                                            if (albumSongs.isNotEmpty()) onSongClick(albumSongs.first(), albumSongs, QueueSource.ALBUM)
                                        },
                                    ) { onEvent(LibraryEvent.OpenAlbum(it)) }
                                }
                            }
                            3 -> ArtistList(
                                artists,
                                artistsListState,
                                topContentPadding = actionBarHeight,
                            ) { onEvent(LibraryEvent.OpenArtist(it)) }
                            4 -> GenreList(
                                genres,
                                genresGridState,
                                topContentPadding = actionBarHeight,
                            ) { onEvent(LibraryEvent.OpenGenre(it)) }
                            5 -> FolderList(
                                state.folders,
                                foldersListState,
                                topContentPadding = actionBarHeight,
                            ) { onEvent(LibraryEvent.OpenFolder(it)) }
                        }

                        val tab = LibraryTab.fromIndex(page)
                        val choice = state.sortChoices.getValue(tab)
                        val jump: (Int) -> Unit = { target ->
                            pageScope.launch {
                                when (tab) {
                                    LibraryTab.FOR_YOU -> Unit
                                    LibraryTab.SONGS -> songsListState.scrollToItem(target)
                                    LibraryTab.ALBUMS -> if (state.albumViewMode == LibraryViewMode.GRID) {
                                        albumsGridState.scrollToItem(target)
                                    } else {
                                        albumsListState.scrollToItem(target)
                                    }
                                    LibraryTab.ARTISTS -> artistsListState.scrollToItem(target)
                                    LibraryTab.GENRES -> genresGridState.scrollToItem(target)
                                    LibraryTab.FOLDERS -> foldersListState.scrollToItem(target)
                                }
                            }
                            Unit
                        }
                        when (tab) {
                            LibraryTab.FOR_YOU -> Unit
                            LibraryTab.SONGS -> NameFastScrollerRail(songs, { it.title }, choice.key, choice.ascending, actionBarHeight, jump)
                            LibraryTab.ALBUMS -> NameFastScrollerRail(albums, { it.title }, choice.key, choice.ascending, actionBarHeight, jump)
                            LibraryTab.ARTISTS -> NameFastScrollerRail(artists, { it.name }, choice.key, choice.ascending, actionBarHeight, jump)
                            LibraryTab.GENRES -> NameFastScrollerRail(genres, { it.name }, choice.key, choice.ascending, actionBarHeight, jump)
                            LibraryTab.FOLDERS -> NameFastScrollerRail(state.folders, { it.name }, choice.key, choice.ascending, actionBarHeight, jump)
                        }
                    }
                }
            }

            // Overlay action bar: slides/fades away on swipe-up (see HideOnScrollController).
            // The list keeps its viewport and only pads the first item, so hiding never
            // relayouts content or leaves blank space.
            if (tab != LibraryTab.FOR_YOU) {
                LibraryActionHeader(
                    countText = countText,
                    onOpenSort = { showSortSheet = true },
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
                    viewMode = if (tab == LibraryTab.ALBUMS) state.albumViewMode else null,
                    onToggleView = if (tab == LibraryTab.ALBUMS) {
                        { onEvent(LibraryEvent.ToggleAlbumView) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onSizeChanged { actionBarHeightPx = it.height }
                        .graphicsLayer {
                            translationY = -size.height * (1f - actionBarFraction)
                            alpha = actionBarFraction
                        }
                        // Swallow taps on the bar's blank area so rows behind it stay untouched.
                        .pointerInput(Unit) { detectTapGestures(onTap = {}) },
                )
            }
        }

        if (showSortSheet) {
            LibrarySortSheet(
                title = when (tab) {
                    LibraryTab.FOR_YOU -> stringResource(R.string.library_title)
                    LibraryTab.SONGS -> stringResource(R.string.sort_songs)
                    LibraryTab.ALBUMS -> stringResource(R.string.sort_albums)
                    LibraryTab.ARTISTS -> stringResource(R.string.sort_artists)
                    LibraryTab.GENRES -> stringResource(R.string.sort_genres)
                    LibraryTab.FOLDERS -> stringResource(R.string.sort_folders)
                },
                countText = countText,
                options = sortOptionsFor(tab).map {
                    LibrarySortUiOption(
                        key = it.key,
                        label = stringResource(it.labelRes),
                        icon = librarySortIcon(it.key),
                    )
                },
                selectedKey = choice.key,
                ascending = choice.ascending,
                onSelectKey = { onEvent(LibraryEvent.SortKeySelected(tab, it)) },
                onAscendingChange = { onEvent(LibraryEvent.SortDirectionSelected(tab, it)) },
                onDismiss = { showSortSheet = false },
                onApplyChoice = { onEvent(LibraryEvent.SortApplied(tab, it)) },
            )
        }
    }
}

@Composable
private fun <T> NameFastScrollerRail(
    items: List<T>,
    nameOf: (T) -> String,
    sortKey: String,
    ascending: Boolean,
    topInset: Dp,
    onJump: (Int) -> Unit,
) {
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (isLandscape) return
    val index = remember(items, sortKey, ascending) {
        FastScrollerLogic.indexByLetter(items, nameOf, descending = !ascending)
    }
    if (FastScrollerLogic.shouldShow(items.size, sortKey)) {
        Box(Modifier.fillMaxSize().padding(top = 10.dp + topInset, bottom = listBottomPadding())) {
            AlphabetFastScroller(
                indexByLetter = index,
                onJump = onJump,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun countLabel(count: Int, oneRes: Int, otherRes: Int): String =
    stringResource(if (count == 1) oneRes else otherRes, count)

private fun sortOptionsFor(tab: LibraryTab): List<SortOption> = when (tab) {
    LibraryTab.FOR_YOU -> emptyList()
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

@Composable
fun LibraryDetailScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    onAddToPlaylist: (Song) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onShareSong: (Song) -> Unit = {},
    onDeleteSong: (Song) -> Unit = {},
    favouriteIds: Set<Long> = emptySet(),
    onToggleFavourite: (Long) -> Unit = {},
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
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
    DetailScreen(
        state = state,
        onEvent = onEvent,
        onSongClick = onSongClick,
        handlers = handlers,
        currentSongId = currentSongId,
        isPlaying = isPlaying,
    )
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

@Composable
private fun DetailScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    onSongClick: (Song, List<Song>, QueueSource) -> Unit,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
) {
    val palette = screenPalette()
    val source = when (state.detail) {
        is LibraryDetail.AlbumDetail -> QueueSource.ALBUM
        is LibraryDetail.ArtistDetail -> QueueSource.ARTIST
        is LibraryDetail.GenreDetail -> QueueSource.GENRE
                is LibraryDetail.FolderDetail -> QueueSource.LIBRARY
                null -> QueueSource.LIBRARY
    }
    val songs = state.detailSongs
    val firstSong = songs.firstOrNull()
    val totalDuration = songs.sumOf { it.durationMs }
    val songCountText = stringResource(R.string.songs_count, songs.size)
    val albumsCountText = stringResource(R.string.albums_count, state.detailAlbums.size)
    val playFirst: () -> Unit = { firstSong?.let { onSongClick(it, songs, source) } }
    val shufflePlay: () -> Unit = {
        if (songs.isNotEmpty()) {
            val shuffled = songs.shuffled()
            onSongClick(shuffled.first(), shuffled, source)
        }
    }

    // Songs carry the year, the Album model does not: resolve it for the artist album cards.
    val albumYearById = remember(songs) {
        val map = mutableMapOf<Long, Int>()
        for (song in songs) {
            if (song.year > 0 && !map.containsKey(song.albumId)) map[song.albumId] = song.year
        }
        map.toMap()
    }

    // Distinct artists represented in a genre, preferring the fully populated models.
    val genreArtists = remember(songs, state.artists) {
        val ids = songs.map { it.artistId }.toSet()
        val fromState = state.artists.filter { it.id in ids }
        if (fromState.isNotEmpty()) {
            fromState
        } else {
            songs
                .filter { it.artist.isNotBlank() }
                .distinctBy { it.artistId }
                .map { Artist(it.artistId, it.artist, 0, 0) }
        }
    }

    RythmScreenScaffold(background = screenPalette().background) {
        val detailListState = rememberLazyListState()
        val density = LocalDensity.current
        val heroHeightPx = with(density) { 300.dp.toPx() }
        val barHeightPx = with(density) { 56.dp.toPx() }
        val animationsEnabled = rememberAnimationsEnabled()
        val zoomPx = remember { androidx.compose.animation.core.Animatable(0f) }
        val zoomScope = rememberCoroutineScope()
        val zoomConnection = remember {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                    if (available.y > 0f && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput &&
                        detailListState.firstVisibleItemIndex == 0 && detailListState.firstVisibleItemScrollOffset == 0
                    ) {
                        val newVal = (zoomPx.value + available.y * 0.45f).coerceAtMost(with(density) { 180.dp.toPx() })
                        zoomScope.launch { zoomPx.snapTo(newVal) }
                        return androidx.compose.ui.geometry.Offset(0f, available.y)
                    }
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                    if (zoomPx.value > 0f) {
                        zoomScope.launch { zoomPx.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f)) }
                    }
                    return androidx.compose.ui.unit.Velocity.Zero
                }
            }
        }
        val collapseFraction by remember {
            androidx.compose.runtime.derivedStateOf {
                if (detailListState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    MotionLogic.collapseFraction(
                        detailListState.firstVisibleItemScrollOffset.toFloat(),
                        heroHeightPx,
                        barHeightPx,
                        0f,
                    )
                }
            }
        }
        val heroMotion = Modifier.graphicsLayer {
            // Draw-phase read: a pull frame never recomposes the list.
            val heroScale = MotionLogic.heroZoom(-zoomPx.value, heroHeightPx, !animationsEnabled)
            alpha = MotionLogic.heroAlpha(collapseFraction)
            scaleX = heroScale
            scaleY = heroScale
        }
        LazyColumn(
            state = detailListState,
            modifier = Modifier.fillMaxSize().nestedScroll(zoomConnection).bottomOverscrollStretch(),
            contentPadding = PaddingValues(bottom = listBottomPadding()),
        ) {
            item { Spacer(Modifier.height(56.dp)) }

            when (val detail = state.detail) {
                is LibraryDetail.AlbumDetail -> {
                    item {
                        val year = firstSong?.year ?: 0
                        val subtitle = buildString {
                            if (year > 0) append(year).append(" Â· ")
                            append(songCountText).append(" Â· ").append(formatDuration(totalDuration))
                        }
                        StitchHeroArtwork(
                            artworkUri = firstSong?.artworkUri,
                            title = state.detailTitle,
                            subtitle = subtitle,
                            modifier = heroMotion,
                            square = true,
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item { StitchPlayShuffleRow(onPlay = playFirst, onShuffle = shufflePlay) }
                }

                is LibraryDetail.ArtistDetail -> {
                    val artistArtwork = state.artists
                        .firstOrNull { it.id == detail.id }
                        ?.artworkUri
                        ?: state.detailAlbums.firstOrNull()?.artworkUri
                    item {
                        StitchHeroArtwork(
                            artworkUri = artistArtwork,
                            title = state.detailTitle,
                            subtitle = "$songCountText Â· $albumsCountText Â· ${formatDuration(totalDuration)}",
                            modifier = heroMotion,
                            square = false,
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item { StitchPlayShuffleRow(onPlay = playFirst, onShuffle = shufflePlay) }
                    if (state.detailAlbums.isNotEmpty()) {
                        item { Spacer(Modifier.height(12.dp)) }
                        item {
                            StitchSectionHeader(
                                title = stringResource(R.string.tab_albums),
                                count = state.detailAlbums.size,
                            )
                        }
                        // Gap between the Albums heading and the cards.
                        item { Spacer(Modifier.height(12.dp)) }
                        item {
                            StitchAlbumCardsRow(
                                albums = state.detailAlbums,
                                yearById = albumYearById,
                                songs = songs,
                                currentSongId = currentSongId,
                                isPlaying = isPlaying,
                                onPlayAlbum = { album ->
                                    val albumSongs = songs.filter { it.albumId == album.id }
                                    if (albumSongs.isNotEmpty()) onSongClick(albumSongs.first(), albumSongs, QueueSource.ALBUM)
                                },
                                onClick = { onEvent(LibraryEvent.OpenAlbum(it.id)) },
                            )
                        }
                    }
                }

                is LibraryDetail.GenreDetail -> {
                    item {
                        StitchCollageHero(
                            artworkUris = songs.map { it.artworkUri },
                            title = state.detailTitle,
                            subtitle = "$songCountText Â· ${formatDuration(totalDuration)}",
                            modifier = heroMotion,
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item { StitchPlayShuffleRow(onPlay = playFirst, onShuffle = shufflePlay) }
                    if (genreArtists.isNotEmpty()) {
                        item { Spacer(Modifier.height(12.dp)) }
                        item {
                            StitchSectionHeader(
                                title = stringResource(R.string.tab_artists),
                                count = genreArtists.size,
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                        item {
                            StitchArtistChipRow(
                                artists = genreArtists,
                                onClick = { artist -> onEvent(LibraryEvent.OpenArtist(artist.id)) },
                            )
                        }
                    }
                }

                is LibraryDetail.FolderDetail -> {
                    // Name, count and path under the header, leading-aligned,
                    // count only once.
                    item {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = detail.path.trimEnd('/').substringAfterLast('/'),
                                style = StitchType.detailTitle,
                                color = palette.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$songCountText Â· ${formatDuration(totalDuration)}",
                                style = StitchType.body,
                                color = palette.secondaryText,
                            )
                        }
                    }
                    if (detail.path.trimEnd('/').substringAfterLast('/') != detail.path) item {
                        Text(
                            text = detail.path,
                            style = TextStyle(
                                fontFamily = SpaceMonoFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                letterSpacing = 0.25.sp,
                            ),
                            color = palette.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item { StitchPlayShuffleRow(onPlay = playFirst, onShuffle = shufflePlay) }
                }

                null -> Unit
            }

            if (songs.isNotEmpty()) {
                // Tight gap above the heading (owner: too much air between the
                // album row and the Songs section); 12dp below it is kept.
                item { Spacer(Modifier.height(8.dp)) }
                item {
                    StitchSectionHeader(
                        title = stringResource(R.string.tab_songs),
                    )
                }
                // 12dp clear gap so the highlighted row never touches the heading.
                item { Spacer(Modifier.height(12.dp)) }
                itemsIndexed(songs) { index, song ->
                    Column {
                        DetailSongRow(
                            song = song,
                            index = index + 1,
                            handlers = handlers,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            onClick = { onSongClick(song, songs, source) },
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
        DetailTopBar(
            onBack = { onEvent(LibraryEvent.Back) },
            onOverflow = null,
            modifier = Modifier.align(Alignment.TopCenter),
        )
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
    topContentPadding: Dp = 0.dp,
) {
    val state = listState ?: rememberLazyListState()
    val palette = libraryPalette()
    LazyColumn(
        state = state,
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = listBottomPadding(),
        ),
    ) {
        items(songs, key = { it.id }) { song ->
            // Stable keys + animateItem give a smooth one-shot reorder when a
            // staged sort is applied, without recomposing on playback ticks.
            Box(Modifier.animateItem()) {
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
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    listState: LazyListState? = null,
    topContentPadding: Dp = 0.dp,
    onPlayAlbum: (Album) -> Unit,
    onClick: (Long) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = listBottomPadding(),
        ),
    ) {
        if (albums.isEmpty()) {
            item { EmptySection(stringResource(R.string.empty_albums)) }
        }
        items(albums, key = { it.id }) { album ->
            val albumSongs = songs.filter { it.albumId == album.id }
            val albumPlaying = isPlaying && albumSongs.any { it.id == currentSongId }
            val togglePlayPause = LocalTogglePlayPause.current
            AlbumRow(
                album = album,
                year = albumYear(album, songs),
                albumPlaying = albumPlaying,
                hasSongs = albumSongs.isNotEmpty(),
                onPlay = { if (albumPlaying) togglePlayPause() else onPlayAlbum(album) },
                onClick = { onClick(album.id) },
            )
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<Album>,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlayAlbum: (Album) -> Unit,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    topContentPadding: Dp = 0.dp,
    onClick: (Long) -> Unit,
) {
    val palette = libraryPalette()
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = ScreenBreakpoints.GRID_TARGET_CELL_DP.dp),
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = topContentPadding + 16.dp,
            end = 16.dp,
            bottom = listBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (albums.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                EmptySection(stringResource(R.string.empty_albums))
            }
        }
        gridItems(albums, key = { it.id }) { album ->
            val cardPalette = screenPalette()
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardPalette.cardAccentFill)
                    .border(1.dp, cardPalette.glassBorder, RoundedCornerShape(12.dp))
                    .clickable { onClick(album.id) }
                    .padding(8.dp),
            ) {
                Box {
                    SongArtwork(
                        artworkUri = album.artworkUri,
                        contentDescription = stringResource(R.string.album_art),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    val albumSongs = songs.filter { it.albumId == album.id }
                    val albumPlaying = isPlaying && albumSongs.any { it.id == currentSongId }
                    val togglePlayPause = LocalTogglePlayPause.current
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = albumSongs.isNotEmpty(),
                                onClick = { if (albumPlaying) togglePlayPause() else onPlayAlbum(album) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(palette.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (albumPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.play_album_name, album.title),
                                tint = palette.onAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = album.title,
                    style = StitchType.rowTitle,
                    color = cardPalette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist.ifBlank { stringResource(R.string.unknown_artist) },
                    style = StitchType.meta,
                    color = cardPalette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val countText = stringResource(R.string.songs_count, album.songCount)
                val year = albumYear(album, songs)
                Text(
                    text = if (year > 0) "$year · $countText" else countText,
                    style = StitchType.meta,
                    color = cardPalette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun albumYear(album: Album, songs: List<Song>): Int =
    songs.firstOrNull { it.albumId == album.id }?.year ?: 0

@Composable
private fun EmptySection(message: String) {
    val palette = libraryPalette()
    Box(
        Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, color = palette.secondaryText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ArtistList(
    artists: List<Artist>,
    listState: LazyListState? = null,
    topContentPadding: Dp = 0.dp,
    onClick: (Long) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = listBottomPadding(),
        ),
    ) {
        if (artists.isEmpty()) {
            item { EmptySection(stringResource(R.string.empty_artists)) }
        }
        items(artists, key = { it.id }) { artist ->
            ListItem(
                headlineContent = {
                    Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                supportingContent = {
                    Text(
                        stringResource(R.string.songs_count, artist.songCount) +
                            " Â· " + stringResource(R.string.albums_count, artist.albumCount),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingContent = {
                    SongArtwork(
                        artworkUri = artist.artworkUri,
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape),
                    )
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClick(artist.id) },
            )
        }
    }
}

@Composable
private fun GenreList(
    genres: List<Genre>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    topContentPadding: Dp = 0.dp,
    onClick: (Long) -> Unit,
) {
    val palette = libraryPalette()
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = ScreenBreakpoints.GRID_TARGET_CELL_DP.dp),
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = topContentPadding + 16.dp,
            end = 16.dp,
            bottom = listBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (genres.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                EmptySection(stringResource(R.string.empty_genres))
            }
        }
        gridItems(genres, key = { it.id }) { genre ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.glassFill)
                    .clickable { onClick(genre.id) }
                    .padding(12.dp),
            ) {
                Column {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(palette.accentDim),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = genreIcon(genre.name),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = genre.name.ifBlank { stringResource(R.string.unknown_genre) },
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.songs_count, genre.songCount),
                        color = palette.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp),
                )
            }
        }
    }
}

private fun genreIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector {
    val n = name.lowercase()
    return when {
        "cinema" in n || "movie" in n || "ost" in n -> Icons.Filled.Movie
        "jazz" in n || "soul" in n -> Icons.Filled.Headset
        "electronic" in n || "synth" in n || "lo-fi" in n || "ambient" in n -> Icons.Filled.GraphicEq
        "folk" in n || "acoustic" in n -> Icons.Filled.MusicNote
        else -> Icons.Filled.Album
    }
}

@Composable
private fun FolderList(
    folders: List<Folder>,
    listState: LazyListState? = null,
    topContentPadding: Dp = 0.dp,
    onClick: (String) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    LazyColumn(
        state = state,
        modifier = Modifier.bottomOverscrollStretch(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = listBottomPadding(),
        ),
    ) {
        if (folders.isEmpty()) {
            item { EmptySection(stringResource(R.string.empty_folders)) }
        }
        items(folders, key = { it.path }) { folder ->
            FolderRow(folder = folder, onClick = { onClick(folder.path) })
            androidx.compose.material3.HorizontalDivider(
                color = libraryPalette().divider.copy(alpha = 0.4f),
                thickness = 1.dp,
            )
        }
    }
}

@Composable
private fun FolderRow(
    folder: Folder,
    onClick: () -> Unit,
) {
    val palette = libraryPalette()
    val titleStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )
    val pathStyle = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    )
    val countStyle = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.tabUnselectedFill)
                .border(
                    width = 1.dp,
                    color = palette.glassBorder,
                    shape = RoundedCornerShape(6.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = folder.name.ifBlank { stringResource(R.string.unknown_artist) },
                style = titleStyle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = folder.path,
                style = pathStyle,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = folder.songCount.toString(),
            style = countStyle,
            color = palette.secondaryText,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun AlbumRow(
    album: Album,
    year: Int,
    albumPlaying: Boolean,
    hasSongs: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
) {
    val palette = libraryPalette()
    ListItem(
        headlineContent = {
            Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.primaryText)
        },
        supportingContent = {
            Text(
                buildString {
                    append(album.artist.ifBlank { stringResource(R.string.unknown_artist) })
                    if (year > 0) append(" Â· ").append(year)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = palette.secondaryText,
            )
        },
        leadingContent = { Artwork(uri = album.artworkUri) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.songs_count, album.songCount),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelSmall,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasSongs, onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (albumPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.play_album_name, album.title),
                        tint = palette.primaryText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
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
        SongArtwork(
            artworkUri = uri,
            contentDescription = stringResource(R.string.album_art),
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
            SongArtwork(
                artworkUri = artworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = stringResource(R.string.songs_count, songCount) +
                " Â· " + stringResource(R.string.albums_count, albumCount),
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

// ---------------------------------------------------------------------------
// Stitch detail-screen helpers (used only by DetailScreen)
// ---------------------------------------------------------------------------

/** Dark horizontal row of small album cards used by the artist detail screen. */
@Composable
private fun StitchAlbumCardsRow(
    albums: List<Album>,
    yearById: Map<Long, Int>,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlayAlbum: (Album) -> Unit,
    onClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            Column(
                modifier = Modifier
                    .width(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(screenPalette().cardAccentFill)
                    .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(12.dp))
                    .clickable { onClick(album) }
                    .padding(8.dp),
            ) {
                Box {
                    SongArtwork(
                        artworkUri = album.artworkUri,
                        contentDescription = album.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    val albumSongs = songs.filter { it.albumId == album.id }
                    val albumPlaying = isPlaying && albumSongs.any { it.id == currentSongId }
                    val togglePlayPause = LocalTogglePlayPause.current
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = albumSongs.isNotEmpty()) {
                                if (albumPlaying) togglePlayPause() else onPlayAlbum(album)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(libraryPalette().accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (albumPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.play_album_name, album.title),
                                tint = screenPalette().onAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = album.title,
                    style = StitchType.rowTitle,
                    color = screenPalette().primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val countText = stringResource(R.string.songs_count, album.songCount)
                val year = yearById[album.id] ?: 0
                Text(
                    text = if (year > 0) "$year Â· $countText" else countText,
                    style = StitchType.meta,
                    color = screenPalette().accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 2x2 collage of up to four artworks used as the genre detail hero. */
@Composable
private fun StitchCollageHero(
    artworkUris: List<String?>,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceHigh)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp)),
        ) {
            val slots = List(4) { artworkUris.getOrNull(it) }
            Column(Modifier.size(200.dp)) {
                Row(Modifier.size(width = 200.dp, height = 100.dp)) {
                    Box(Modifier.size(100.dp)) {
                        SongArtwork(slots[0], null, Modifier.fillMaxSize())
                    }
                    Box(Modifier.size(100.dp)) {
                        SongArtwork(slots[1], null, Modifier.fillMaxSize())
                    }
                }
                Row(Modifier.size(width = 200.dp, height = 100.dp)) {
                    Box(Modifier.size(100.dp)) {
                        SongArtwork(slots[2], null, Modifier.fillMaxSize())
                    }
                    Box(Modifier.size(100.dp)) {
                        SongArtwork(slots[3], null, Modifier.fillMaxSize())
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = StitchType.detailTitle,
            color = palette.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = StitchType.body,
                color = palette.secondaryText,
                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}

/** Horizontally scrollable row of artist name pills. */
@Composable
private fun StitchArtistChipRow(
    artists: List<Artist>,
    onClick: (Artist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(artists, key = { it.id }) { artist ->
            StitchPill(
                label = artist.name,
                filled = false,
                onClick = { onClick(artist) },
            )
        }
    }
}

/**
 * Numbered Stitch song row. The overflow menu mirrors [SongRow]'s actions and routes the
 * details/delete actions through [SongRowHandlers], which are hosted by the parent's
 * existing SongActionDialogs - no new dialog host is created here.
 */
@Composable
private fun DetailSongRow(
    song: Song,
    index: Int,
    handlers: SongRowHandlers,
    currentSongId: Long?,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }
    val isFavourite = song.id in handlers.favouriteIds
    val addToQueue = LocalAddToQueue.current

    fun dismissAnd(action: () -> Unit) {
        showSheet = false
        action()
    }

    StitchSongRow(
        song = song,
        isPlaying = MotionLogic.isHighlighted(song.id.toString(), currentSongId?.toString(), isPlaying),
        index = index,
        showFavourite = true,
        isFavourite = isFavourite,
        onPlay = onClick,
        onFavourite = { handlers.onToggleFavourite(song) },
        onMore = { showSheet = true },
    )

    if (showSheet) {
        StitchSongOptionsSheet(
            song = song,
            isFavourite = isFavourite,
            onToggleFavourite = { dismissAnd { handlers.onToggleFavourite(song) } },
            onPlayNext = { dismissAnd { handlers.onPlayNext(song) } },
            onAddToQueue = { dismissAnd { addToQueue(song) } },
            onGoToAlbum = {
                dismissAnd {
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
            onGoToArtist = {
                dismissAnd {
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
            onAddToPlaylist = { dismissAnd { handlers.onAddToPlaylist(song) } },
            onDetails = { dismissAnd { handlers.onDetails(song) } },
            onShare = { dismissAnd { handlers.onShare(song) } },
            onDelete = { dismissAnd { handlers.onDelete(song) } },
            onDismiss = { showSheet = false },
        )
    }
}

