package com.techpalle.rythm.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.ui.favourites.FavouriteEvent
import com.techpalle.rythm.ui.favourites.FavouritesScreen
import com.techpalle.rythm.ui.favourites.FavouritesUiState
import com.techpalle.rythm.ui.library.LibraryDetailScreen
import com.techpalle.rythm.ui.library.LibraryEvent
import com.techpalle.rythm.ui.library.LibraryScreen
import com.techpalle.rythm.ui.library.LibraryScrollCollapse
import com.techpalle.rythm.ui.library.LibraryUiState
import com.techpalle.rythm.ui.library.LocalLibraryScrollCollapse
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.player.PlayerEvent
import com.techpalle.rythm.ui.player.PlayerSheet
import com.techpalle.rythm.ui.player.miniPlayerInsetDp
import com.techpalle.rythm.ui.playlists.PlaylistEvent
import com.techpalle.rythm.ui.playlists.PlaylistScreen
import com.techpalle.rythm.ui.playlists.PlaylistUiState
import com.techpalle.rythm.ui.search.SearchEvent
import com.techpalle.rythm.ui.search.SearchScreen
import com.techpalle.rythm.ui.search.SearchUiState
import kotlinx.serialization.Serializable

@Serializable private object LibraryRoute
@Serializable private object PlaylistsRoute
@Serializable private object FavouritesRoute
@Serializable private object SearchRoute
@Serializable private data class PlaylistDetailRoute(val playlistId: Long)
@Serializable private data class AlbumDetailRoute(val id: Long)
@Serializable private data class ArtistDetailRoute(val id: Long)
@Serializable private data class GenreDetailRoute(val id: Long)
@Serializable private data class FolderDetailRoute(val path: String)

private data class TopLevel(
    val route: Any,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val TOP_LEVEL = listOf(
    TopLevel(LibraryRoute, R.string.library_title, Icons.Filled.Home),
    TopLevel(PlaylistsRoute, R.string.playlists_title, Icons.Filled.List),
    TopLevel(FavouritesRoute, R.string.favourites_title, Icons.Filled.Favorite),
)

private fun NavHostController.navigateTopLevel(route: Any) {
    // Guard against double-tap / re-entrant navigation.
    val current = currentBackStackEntry
    if (current != null && current.lifecycle.currentState != Lifecycle.State.RESUMED) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.navigateForward(route: Any) {
    val current = currentBackStackEntry
    if (current != null && current.lifecycle.currentState != Lifecycle.State.RESUMED) return
    navigate(route) { launchSingleTop = true }
}

@Composable
fun RythmNavHost(
    libraryState: LibraryUiState,
    playerState: PlayerUiState,
    onLibraryEvent: (LibraryEvent) -> Unit,
    onPlayerEvent: (PlayerEvent) -> Unit,
    onPlaySong: (List<Song>, Int, QueueSource) -> Unit,
    onOpenSettings: () -> Unit,
    favouriteIds: Set<Long>,
    onToggleFavourite: (Long) -> Unit,
    playlistState: PlaylistUiState,
    onPlaylistEvent: (PlaylistEvent) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayAll: (List<Song>, QueueSource) -> Unit,
    onShuffleAll: (List<Song>, QueueSource) -> Unit,
    onShuffleAllLibrary: (List<Song>) -> Unit,
    onPlayNextSong: (Song) -> Unit,
    onShareSong: (Song) -> Unit,
    onDeleteSong: (Song) -> Unit,
    searchState: SearchUiState,
    onSearchEvent: (SearchEvent) -> Unit,
    favouritesState: FavouritesUiState,
    onFavouriteEvent: (FavouriteEvent) -> Unit,
    songById: (Long) -> Song?,
    positionMs: State<Long>,
    sleepTimerState: SleepTimerState,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isTabRoot = TOP_LEVEL.any { item -> currentDestination?.hasRoute(item.route::class) == true }
    // Hide the tab bar only on Playlist Details (easy to extend by adding routes here).
    val hideTabBarRoutes = listOf(
        PlaylistDetailRoute::class,
    )
    val showTabBar = hideTabBarRoutes.none { currentDestination?.hasRoute(it) == true }

    val selectedTopLevel = TOP_LEVEL.firstOrNull { item ->
        currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
    }?.route

    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    val libraryCollapse = remember { LibraryScrollCollapse() }

    val miniVisible = playerState.currentSong != null && playerState.queue.isNotEmpty() && !playerExpanded
    val density = LocalDensity.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var tabBarHeightPx by remember { mutableIntStateOf(0) }
    val tabBarHeightDp = with(density) { tabBarHeightPx.toDp() }

    // Mini player height contribution (card + margins) used for content padding reservation.
    val miniInsetDp = miniPlayerInsetDp(miniVisible).dp

    // Bottom offset for PlayerSheet mini card. Nav inset is applied once on the bottom Column.
    // When tab bar is visible, mini sits above tab bar (+ nav inset already in column). 
    val targetMiniBottomDp = if (showTabBar) (tabBarHeightDp + navBarInset) else navBarInset
    val animatedMiniBottomDp by animateDpAsState(
        targetValue = targetMiniBottomDp,
        animationSpec = tween(durationMillis = 280),
        label = "miniBottomOffset",
    )

    fun openAlbumDetail(id: Long) {
        onLibraryEvent(LibraryEvent.OpenAlbum(id))
        navController.navigateForward(AlbumDetailRoute(id))
    }
    fun openArtistDetail(id: Long) {
        onLibraryEvent(LibraryEvent.OpenArtist(id))
        navController.navigateForward(ArtistDetailRoute(id))
    }
    fun openGenreDetail(id: Long) {
        onLibraryEvent(LibraryEvent.OpenGenre(id))
        navController.navigateForward(GenreDetailRoute(id))
    }
    fun openFolderDetail(path: String) {
        onLibraryEvent(LibraryEvent.OpenFolder(path))
        navController.navigateForward(FolderDetailRoute(path))
    }

    CompositionLocalProvider(LocalLibraryScrollCollapse provides libraryCollapse) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                // Insets handled manually: top padding applied to NavHost, bottom owned by bottomBar.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    // Single bottom layout: reserve mini-player space, then tab bar (animated).
                    // The PlayerSheet overlay draws the actual mini player at the same bottom offset.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color.Transparent)
                            // Apply system navigation bar inset exactly once, to the bottom-most element.
                            .padding(bottom = navBarInset),
                    ) {
                        if (miniVisible) {
                            // Reserve space for the floating mini player (card + margins).
                            // Mini player sits directly above the tab bar (or above nav inset when hidden).
                            Spacer(
                                Modifier
                                    .fillMaxWidth()
                                    .height(miniInsetDp),
                            )
                        }

                        AnimatedVisibility(
                            visible = showTabBar,
                            enter = slideInVertically(animationSpec = tween(280)) { it } + fadeIn(tween(220)),
                            exit = slideOutVertically(animationSpec = tween(260)) { it } + fadeOut(tween(180)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { if (it.height > 0) tabBarHeightPx = it.height }
                            ) {
                                GlassBottomNav(
                                    items = TOP_LEVEL.map { BottomNavItem(it.route, it.labelRes, it.icon) },
                                    selectedRoute = selectedTopLevel,
                                    onSelect = { route -> navController.navigateTopLevel(route) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                val bottomInset = innerPadding.calculateBottomPadding()
                // Expose combined bottom inset for screens using LocalMiniPlayerInset.
                // NavHost is not padded here; screens consume LocalMiniPlayerInset for list padding
                // to avoid double-padding with Scaffold's bottomBar inset.
                val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                CompositionLocalProvider(LocalMiniPlayerInset provides bottomInset) {
                    NavHost(
                        navController = navController,
                        startDestination = LibraryRoute,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topInset),
                    ) {
                        composable<LibraryRoute> {
                            LibraryScreen(
                                state = libraryState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = { event ->
                                    when (event) {
                                        is LibraryEvent.OpenAlbum -> {
                                            onLibraryEvent(event)
                                            navController.navigateForward(AlbumDetailRoute(event.id))
                                        }
                                        is LibraryEvent.OpenArtist -> {
                                            onLibraryEvent(event)
                                            navController.navigateForward(ArtistDetailRoute(event.id))
                                        }
                                        is LibraryEvent.OpenGenre -> {
                                            onLibraryEvent(event)
                                            navController.navigateForward(GenreDetailRoute(event.id))
                                        }
                                        is LibraryEvent.OpenFolder -> {
                                            onLibraryEvent(event)
                                            navController.navigateForward(FolderDetailRoute(event.path))
                                        }
                                        else -> onLibraryEvent(event)
                                    }
                                },
                                onSongClick = { song, list, source ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, source)
                                },
                                onOpenSettings = onOpenSettings,
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayAll = onPlayAll,
                                onShuffleAll = onShuffleAll,
                                onShuffleAllLibrary = onShuffleAllLibrary,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                                onPlayNext = onPlayNextSong,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                onSearchClick = { navController.navigateForward(SearchRoute) },
                            )
                        }
                        composable<AlbumDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<AlbumDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenAlbum(route.id)) }
                            LibraryDetailScreen(
                                state = libraryState,
                                onEvent = { event ->
                                    when (event) {
                                        LibraryEvent.Back -> { if (navController.previousBackStackEntry != null) navController.popBackStack() }
                                        is LibraryEvent.OpenAlbum -> { onLibraryEvent(event); navController.navigateForward(AlbumDetailRoute(event.id)) }
                                        is LibraryEvent.OpenArtist -> { onLibraryEvent(event); navController.navigateForward(ArtistDetailRoute(event.id)) }
                                        is LibraryEvent.OpenGenre -> { onLibraryEvent(event); navController.navigateForward(GenreDetailRoute(event.id)) }
                                        is LibraryEvent.OpenFolder -> { onLibraryEvent(event); navController.navigateForward(FolderDetailRoute(event.path)) }
                                        else -> onLibraryEvent(event)
                                    }
                                },
                                onSongClick = { song, list, source ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, source)
                                },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<ArtistDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<ArtistDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenArtist(route.id)) }
                            LibraryDetailScreen(
                                state = libraryState,
                                onEvent = { event ->
                                    when (event) {
                                        LibraryEvent.Back -> { if (navController.previousBackStackEntry != null) navController.popBackStack() }
                                        is LibraryEvent.OpenAlbum -> { onLibraryEvent(event); navController.navigateForward(AlbumDetailRoute(event.id)) }
                                        is LibraryEvent.OpenArtist -> { onLibraryEvent(event); navController.navigateForward(ArtistDetailRoute(event.id)) }
                                        is LibraryEvent.OpenGenre -> { onLibraryEvent(event); navController.navigateForward(GenreDetailRoute(event.id)) }
                                        is LibraryEvent.OpenFolder -> { onLibraryEvent(event); navController.navigateForward(FolderDetailRoute(event.path)) }
                                        else -> onLibraryEvent(event)
                                    }
                                },
                                onSongClick = { song, list, source ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, source)
                                },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<GenreDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<GenreDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenGenre(route.id)) }
                            LibraryDetailScreen(
                                state = libraryState,
                                onEvent = { event ->
                                    when (event) {
                                        LibraryEvent.Back -> { if (navController.previousBackStackEntry != null) navController.popBackStack() }
                                        is LibraryEvent.OpenAlbum -> { onLibraryEvent(event); navController.navigateForward(AlbumDetailRoute(event.id)) }
                                        is LibraryEvent.OpenArtist -> { onLibraryEvent(event); navController.navigateForward(ArtistDetailRoute(event.id)) }
                                        is LibraryEvent.OpenGenre -> { onLibraryEvent(event); navController.navigateForward(GenreDetailRoute(event.id)) }
                                        is LibraryEvent.OpenFolder -> { onLibraryEvent(event); navController.navigateForward(FolderDetailRoute(event.path)) }
                                        else -> onLibraryEvent(event)
                                    }
                                },
                                onSongClick = { song, list, source ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, source)
                                },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<FolderDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<FolderDetailRoute>()
                            LaunchedEffect(route.path) { onLibraryEvent(LibraryEvent.OpenFolder(route.path)) }
                            LibraryDetailScreen(
                                state = libraryState,
                                onEvent = { event ->
                                    when (event) {
                                        LibraryEvent.Back -> { if (navController.previousBackStackEntry != null) navController.popBackStack() }
                                        is LibraryEvent.OpenAlbum -> { onLibraryEvent(event); navController.navigateForward(AlbumDetailRoute(event.id)) }
                                        is LibraryEvent.OpenArtist -> { onLibraryEvent(event); navController.navigateForward(ArtistDetailRoute(event.id)) }
                                        is LibraryEvent.OpenGenre -> { onLibraryEvent(event); navController.navigateForward(GenreDetailRoute(event.id)) }
                                        is LibraryEvent.OpenFolder -> { onLibraryEvent(event); navController.navigateForward(FolderDetailRoute(event.path)) }
                                        else -> onLibraryEvent(event)
                                    }
                                },
                                onSongClick = { song, list, source ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, source)
                                },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<PlaylistsRoute> {
                            // Ensure list mode when returning to Playlists tab.
                            LaunchedEffect(Unit) {
                                if (playlistState.selectedId != null) {
                                    onPlaylistEvent(PlaylistEvent.Back)
                                }
                            }
                            PlaylistScreen(
                                state = playlistState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = { event ->
                                    when (event) {
                                        is PlaylistEvent.Open -> {
                                            onPlaylistEvent(event)
                                            navController.navigateForward(PlaylistDetailRoute(event.id))
                                        }
                                        else -> onPlaylistEvent(event)
                                    }
                                },
                                songById = songById,
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.PLAYLIST)
                                },
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<PlaylistDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<PlaylistDetailRoute>()
                            LaunchedEffect(route.playlistId) {
                                onPlaylistEvent(PlaylistEvent.Open(route.playlistId))
                            }
                            PlaylistScreen(
                                state = playlistState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = { event ->
                                    when (event) {
                                        PlaylistEvent.Back -> {
                                            onPlaylistEvent(event)
                                            if (navController.previousBackStackEntry != null) {
                                                navController.popBackStack()
                                            }
                                        }
                                        else -> onPlaylistEvent(event)
                                    }
                                },
                                songById = songById,
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.PLAYLIST)
                                },
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<FavouritesRoute> {
                            FavouritesScreen(
                                state = favouritesState,
                                onEvent = onFavouriteEvent,
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.FAVOURITES)
                                },
                                onPlayAll = onPlayAll,
                                onShuffleAll = onShuffleAll,
                                onPlayNext = onPlayNextSong,
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<SearchRoute> {
                            SearchScreen(
                                state = searchState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = onSearchEvent,
                                onBack = { if (navController.previousBackStackEntry != null) navController.popBackStack() },
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.SEARCH)
                                },
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onGoToGenre = { genre -> openGenreDetail(genre.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = onPlayNextSong,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                    }
                }
            }

            // Player sheet overlays the whole root. The mini card floats above the measured
            // bottom bar area (tab bar + nav inset when visible, or nav inset only when hidden).
            val miniBottomBarHeightPx = with(density) { animatedMiniBottomDp.toPx() }
            PlayerSheet(
                state = playerState,
                positionMs = positionMs,
                onEvent = onPlayerEvent,
                isFavourite = playerState.currentSong?.id in favouriteIds,
                onToggleFavourite = onToggleFavourite,
                sleepTimerState = sleepTimerState,
                bottomBarHeightPx = miniBottomBarHeightPx,
                onExpandedChange = { playerExpanded = it },
            )
        }
    }
}
