package com.techpalle.rythm.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import com.techpalle.rythm.ui.components.LocalSnackbarHostState
import com.techpalle.rythm.ui.components.RythmMessage
import com.techpalle.rythm.ui.components.RythmSnackbarController
import com.techpalle.rythm.ui.components.RythmSnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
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
import com.techpalle.rythm.domain.ProfileImportResult
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.ui.equalizer.EqualizerEvent
import com.techpalle.rythm.ui.equalizer.EqualizerScreen
import com.techpalle.rythm.ui.settings.AboutScreen
import com.techpalle.rythm.ui.settings.NowPlayingSkinScreen
import com.techpalle.rythm.ui.settings.SettingsEvent
import com.techpalle.rythm.ui.settings.SettingsScreen
import com.techpalle.rythm.ui.settings.SettingsUiState
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.HomeData
import com.techpalle.rythm.ui.home.HomeActions
import com.techpalle.rythm.ui.home.HomeListKind
import com.techpalle.rythm.ui.home.HomeListScreen
import com.techpalle.rythm.ui.search.SearchUiState
import com.techpalle.rythm.ui.components.HideOnScrollController
import com.techpalle.rythm.ui.components.LocalAddToQueue
import com.techpalle.rythm.ui.components.LocalTogglePlayPause
import com.techpalle.rythm.ui.components.hideOnScrollConnection
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable private object LibraryRoute
@Serializable private object PlaylistsRoute
@Serializable private object FavouritesRoute
@Serializable private object SettingsRoute
@Serializable private object NowPlayingStyleRoute
@Serializable private object AboutRoute
@Serializable private object EqualizerRoute
@Serializable private object SearchRoute
@Serializable private data class PlaylistDetailRoute(val playlistId: Long)
@Serializable private data class AlbumDetailRoute(val id: Long)
@Serializable private data class ArtistDetailRoute(val id: Long)
@Serializable private data class GenreDetailRoute(val id: Long)
@Serializable private data class FolderDetailRoute(val path: String)
@Serializable private data class HomeListRoute(val kind: String)

private data class TopLevel(
    val route: Any,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val TOP_LEVEL = listOf(
    TopLevel(LibraryRoute, R.string.library_title, Icons.Filled.Home),
    TopLevel(PlaylistsRoute, R.string.playlists_title, Icons.Filled.List),
    TopLevel(FavouritesRoute, R.string.favourites_title, Icons.Filled.Favorite),
    TopLevel(SettingsRoute, R.string.settings_title, Icons.Filled.Settings),
)

private const val NAV_ANIM_MS = 250
private const val TAB_FADE_MS = 150

private fun NavDestination.isTopLevel(): Boolean =
    TOP_LEVEL.any { hasRoute(it.route::class) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.isTopLevel() && targetState.destination.isTopLevel()

private fun NavHostController.navigateTopLevel(route: Any) {
    val current = currentBackStackEntry
    if (current != null && current.lifecycle.currentState != Lifecycle.State.RESUMED) return
    if (current?.destination?.hasRoute(route::class) == true) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.navigateForward(route: Any) {
    val current = currentBackStackEntry
    if (current != null && current.lifecycle.currentState != Lifecycle.State.RESUMED) return
    navigate(route) { launchSingleTop = true }
}

private fun NavHostController.popBackStackSafely() {
    val current = currentBackStackEntry ?: return
    if (current.lifecycle.currentState != Lifecycle.State.RESUMED) return
    if (previousBackStackEntry == null) return
    popBackStack()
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
    playerSkinName: String = "AURA",
    onSetPlayerSkin: (String) -> Unit = {},
    settingsState: SettingsUiState = SettingsUiState(),
    onSettingsEvent: (SettingsEvent) -> Unit = {},
    equalizerState: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT,
    onEqualizerEvent: (EqualizerEvent) -> Unit = {},
    equalizerImportPreview: ProfileImportResult? = null,
    exportEqualizerJson: () -> String = { "" },
    outputSnapshot: com.techpalle.rythm.domain.OutputSnapshot = com.techpalle.rythm.domain.OutputSnapshot(),
    outputResolution: com.techpalle.rythm.domain.ProfileResolution = com.techpalle.rythm.domain.ProfileResolution(),
    outputSettings: com.techpalle.rythm.domain.OutputProfileSettings = com.techpalle.rythm.domain.OutputProfileSettings.DEFAULT,
    deviceProfileImport: com.techpalle.rythm.domain.DeviceProfile? = null,
    exportDeviceProfileJson: (com.techpalle.rythm.domain.DeviceProfile) -> String = { "" },
    homeState: HomeData = HomeData(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val hideTabBarRoutes = listOf(
        PlaylistDetailRoute::class,
        NowPlayingStyleRoute::class,
        AboutRoute::class,
        EqualizerRoute::class,
    )
    val showTabBar = hideTabBarRoutes.none { currentDestination?.hasRoute(it) == true }
    val showMiniPlayer = hideTabBarRoutes.none { currentDestination?.hasRoute(it) == true }

    val selectedTopLevel = TOP_LEVEL.firstOrNull { item ->
        currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
    }?.route

    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var optionsSongId by rememberSaveable { mutableStateOf<Long?>(null) }
    var optionsDetailsSong by rememberSaveable { mutableStateOf<Long?>(null) }
    var optionsDeleteSongId by rememberSaveable { mutableStateOf<Long?>(null) }
    val libraryCollapse = remember { LibraryScrollCollapse() }

    val queueSnackbar = remember { SnackbarHostState() }
    val queueScope = rememberCoroutineScope()
    val addedToQueueText = stringResource(R.string.added_to_queue)
    val playNextText = stringResource(R.string.play_next)
    val undoText = stringResource(R.string.undo)
    val latestPlayerState by androidx.compose.runtime.rememberUpdatedState(playerState)
    // Created outside LocalSnackbarHostState's provider, so bind the concrete host directly;
    // reading the Local here would silently use a different, undisplayed host state.
    val snackbar = remember(queueSnackbar) { RythmSnackbarController(queueSnackbar) }
    val handleAddToQueue: (Song) -> Unit = { song ->
        val insertIndex = latestPlayerState.queue.size
        onPlayerEvent(PlayerEvent.AddToQueue(song))
        queueScope.launch {
            snackbar.show(
                RythmMessage(
                    message = addedToQueueText,
                    actionLabel = undoText,
                    duration = SnackbarDuration.Short,
                    onAction = { onPlayerEvent(PlayerEvent.RemoveQueueItem(insertIndex)) },
                ),
            )
        }
    }
    val handlePlayNext: (Song) -> Unit = { song ->
        onPlayNextSong(song)
        queueScope.launch { snackbar.show(RythmMessage(message = playNextText)) }
    }

    val optionsSong = playerState.currentSong?.takeIf { it.id == optionsSongId }
    val optionsDetailsSongResolved = playerState.currentSong?.takeIf { it.id == optionsDetailsSong }
    val optionsDeleteSongResolved = playerState.currentSong?.takeIf { it.id == optionsDeleteSongId }
    LaunchedEffect(playerState.currentSong?.id) {
        // Edge case: track changes (auto-advance/skip) while the options sheet is open.
        optionsSongId = null
        optionsDetailsSong = null
        optionsDeleteSongId = null
    }

    val hideController = remember { HideOnScrollController() }
    val miniVisible = playerState.currentSong != null && playerState.queue.isNotEmpty() && !playerExpanded
    LaunchedEffect(currentDestination) { hideController.show() }
    LaunchedEffect(playerExpanded) { if (playerExpanded) hideController.show() }
    val density = LocalDensity.current
    val context = LocalContext.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var tabBarHeightPx by remember { mutableIntStateOf(0) }
    val tabBarHeightDp = with(density) { tabBarHeightPx.toDp() }

    val miniInsetDp = miniPlayerInsetDp(miniVisible).dp

    // G4: ONE animated visibility fraction moves the nav pill and the mini player together.
    val navChromeTarget = showTabBar && hideController.visible
    val chromeFraction by animateFloatAsState(
        targetValue = if (navChromeTarget) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "navChromeFraction",
    )
    // Derived from the same fraction, so nav and mini player can never drift apart.
    val miniBottomDp = navBarInset + tabBarHeightDp * chromeFraction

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

    val handleLibraryRootEvent: (LibraryEvent) -> Unit = { event ->
        when (event) {
            is LibraryEvent.OpenAlbum -> openAlbumDetail(event.id)
            is LibraryEvent.OpenArtist -> openArtistDetail(event.id)
            is LibraryEvent.OpenGenre -> openGenreDetail(event.id)
            is LibraryEvent.OpenFolder -> openFolderDetail(event.path)
            else -> onLibraryEvent(event)
        }
    }

    val handleLibraryDetailEvent: (LibraryEvent) -> Unit = { event ->
        when (event) {
            LibraryEvent.Back -> navController.popBackStackSafely()
            is LibraryEvent.OpenAlbum -> openAlbumDetail(event.id)
            is LibraryEvent.OpenArtist -> openArtistDetail(event.id)
            is LibraryEvent.OpenGenre -> openGenreDetail(event.id)
            is LibraryEvent.OpenFolder -> openFolderDetail(event.path)
            else -> onLibraryEvent(event)
        }
    }

    val playLibrarySong: (Song, List<Song>, QueueSource) -> Unit = { song, list, source ->
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        onPlaySong(list, index, source)
    }

    val libraryDetail: @Composable () -> Unit = {
        LibraryDetailScreen(
            state = libraryState,
            onEvent = handleLibraryDetailEvent,
            onSongClick = playLibrarySong,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = handlePlayNext,
            onShareSong = onShareSong,
            onDeleteSong = onDeleteSong,
            favouriteIds = favouriteIds,
            onToggleFavourite = onToggleFavourite,
            currentSongId = playerState.currentSong?.id,
            isPlaying = playerState.isPlaying,
        )
    }

    CompositionLocalProvider(LocalLibraryScrollCollapse provides libraryCollapse) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { RythmSnackbarHost(queueSnackbar) },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color.Transparent)
                            .padding(bottom = navBarInset),
                    ) {
                        if (miniVisible) {
                            Spacer(
                                Modifier
                                    .fillMaxWidth()
                                    .height(miniInsetDp),
                            )
                        }

                        // G5: the pill always keeps its layout slot (constant list padding);
                        // only the draw phase moves it, driven by the shared fraction.
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .onSizeChanged { if (it.height > 0) tabBarHeightPx = it.height }
                                .graphicsLayer {
                                    translationY = size.height * (1f - chromeFraction)
                                    alpha = chromeFraction
                                }
                        ) {
                            GlassBottomNav(
                                items = TOP_LEVEL.map { BottomNavItem(it.route, it.labelRes, it.icon) },
                                selectedRoute = selectedTopLevel,
                                onSelect = { route -> navController.navigateTopLevel(route) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                val bottomInset = innerPadding.calculateBottomPadding()
                val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                CompositionLocalProvider(
                    LocalMiniPlayerInset provides bottomInset,
                    LocalAddToQueue provides handleAddToQueue,
                    LocalTogglePlayPause provides { onPlayerEvent(PlayerEvent.TogglePlayPause) },
                    LocalSnackbarHostState provides queueSnackbar,
                ) {
                    val navNestedScroll = remember(hideController, density, playerExpanded) {
                        hideOnScrollConnection(
                            controller = hideController,
                            density = density,
                            overlayOpen = { playerExpanded },
                            // G6: never hide for touch exploration / TalkBack users.
                            accessibilityEnabled = {
                                val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE)
                                    as? android.view.accessibility.AccessibilityManager
                                am?.isTouchExplorationEnabled == true
                            },
                        )
                    }
                    NavHost(
                        navController = navController,
                        startDestination = LibraryRoute,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(navNestedScroll)
                            .padding(top = topInset)
                            .background(MaterialTheme.colorScheme.background),
                        enterTransition = {
                            if (isTabSwitch()) {
                                fadeIn(tween(TAB_FADE_MS))
                            } else {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Start,
                                    animationSpec = tween(NAV_ANIM_MS),
                                )
                            }
                        },
                        exitTransition = {
                            if (isTabSwitch()) {
                                fadeOut(tween(TAB_FADE_MS))
                            } else {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Start,
                                    animationSpec = tween(NAV_ANIM_MS),
                                )
                            }
                        },
                        popEnterTransition = {
                            if (isTabSwitch()) {
                                fadeIn(tween(TAB_FADE_MS))
                            } else {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.End,
                                    animationSpec = tween(NAV_ANIM_MS),
                                )
                            }
                        },
                        popExitTransition = {
                            if (isTabSwitch()) {
                                fadeOut(tween(TAB_FADE_MS))
                            } else {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.End,
                                    animationSpec = tween(NAV_ANIM_MS),
                                )
                            }
                        },
                    ) {
                        composable<LibraryRoute> {
                            LibraryScreen(
                                state = libraryState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = handleLibraryRootEvent,
                                onSongClick = playLibrarySong,
                                onOpenSettings = onOpenSettings,
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayAll = onPlayAll,
                                onShuffleAll = onShuffleAll,
                                onShuffleAllLibrary = onShuffleAllLibrary,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                                onPlayNext = handlePlayNext,
                                onShareSong = onShareSong,
                                onDeleteSong = onDeleteSong,
                                onSearchClick = { navController.navigateForward(SearchRoute) },
                                homeState = homeState,
                                onOpenHomeList = { kind ->
                                    navController.navigateForward(HomeListRoute(kind.name))
                                },
                                onOpenFavourites = { navController.navigateTopLevel(FavouritesRoute) },
                            )
                        }
                        composable<HomeListRoute> { entry ->
                            val route = entry.toRoute<HomeListRoute>()
                            val kind = HomeListKind.entries.firstOrNull { it.name == route.kind }
                                ?: HomeListKind.TOP_TRACKS
                            HomeListScreen(
                                kind = kind,
                                home = homeState,
                                onBack = { navController.popBackStackSafely() },
                                actions = HomeActions(
                                    onPlayList = { list, source -> onPlayAll(list, source) },
                                    onPlayFrom = { song, list, source ->
                                        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                        onPlaySong(list, index, source)
                                    },
                                    onOpenList = { target ->
                                        navController.navigateForward(HomeListRoute(target.name))
                                    },
                                    onOpenFavourites = {
                                        navController.navigateTopLevel(FavouritesRoute)
                                    },
                                    onOpenAlbum = { id -> openAlbumDetail(id) },
                                    onOpenArtist = { id -> openArtistDetail(id) },
                                    onPlayNext = handlePlayNext,
                                    onAddToPlaylist = onAddToPlaylist,
                                    onDetails = {},
                                    onShare = onShareSong,
                                    onDelete = {},
                                    onToggleFavourite = { song -> onToggleFavourite(song.id) },
                                    favouriteIds = favouriteIds,
                                    currentSongId = playerState.currentSong?.id,
                                    isPlaying = playerState.isPlaying,
                                ),
                            )
                        }
                        composable<AlbumDetailRoute> { entry ->
                            val route = entry.toRoute<AlbumDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenAlbum(route.id)) }
                            libraryDetail()
                        }
                        composable<ArtistDetailRoute> { entry ->
                            val route = entry.toRoute<ArtistDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenArtist(route.id)) }
                            libraryDetail()
                        }
                        composable<GenreDetailRoute> { entry ->
                            val route = entry.toRoute<GenreDetailRoute>()
                            LaunchedEffect(route.id) { onLibraryEvent(LibraryEvent.OpenGenre(route.id)) }
                            libraryDetail()
                        }
                        composable<FolderDetailRoute> { entry ->
                            val route = entry.toRoute<FolderDetailRoute>()
                            LaunchedEffect(route.path) { onLibraryEvent(LibraryEvent.OpenFolder(route.path)) }
                            libraryDetail()
                        }

                        composable<PlaylistsRoute> {
                            PlaylistScreen(
                                state = playlistState,
                                detailId = null,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = { event ->
                                    when (event) {
                                        is PlaylistEvent.Open ->
                                            navController.navigateForward(PlaylistDetailRoute(event.id))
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
                                onPlayNext = handlePlayNext,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<PlaylistDetailRoute> { entry ->
                            val route = entry.toRoute<PlaylistDetailRoute>()
                            LaunchedEffect(route.playlistId) {
                                onPlaylistEvent(PlaylistEvent.Open(route.playlistId))
                            }
                            PlaylistScreen(
                                state = playlistState,
                                detailId = route.playlistId,
                                onBack = { navController.popBackStackSafely() },
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = onPlaylistEvent,
                                songById = songById,
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.PLAYLIST)
                                },
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = handlePlayNext,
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
                                onPlayNext = handlePlayNext,
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                onSearchClick = { navController.navigateForward(SearchRoute) },
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(
                                state = settingsState,
                                onEvent = onSettingsEvent,
                                alwaysOnLimiter = equalizerState.alwaysOnLimiter,
                                onAlwaysOnLimiterChanged = {
                                    onEqualizerEvent(EqualizerEvent.AlwaysOnLimiterChanged(it))
                                },
                                playerSkinName = playerSkinName,
                                onOpenNowPlayingStyle = { navController.navigateForward(NowPlayingStyleRoute) },
                                onOpenAbout = { navController.navigateForward(AboutRoute) },
                                onOpenEqualizer = { navController.navigateForward(EqualizerRoute) },
                            )
                        }
                        composable<AboutRoute> {
                            AboutScreen(onBack = { navController.popBackStackSafely() })
                        }
                        composable<EqualizerRoute> {
                            EqualizerScreen(
                                state = equalizerState,
                                onEvent = onEqualizerEvent,
                                onBack = { navController.popBackStackSafely() },
                                importPreview = equalizerImportPreview,
                                exportJson = exportEqualizerJson,
                                outputSnapshot = outputSnapshot,
                                outputResolution = outputResolution,
                                outputSettings = outputSettings,
                                deviceProfileImport = deviceProfileImport,
                                exportDeviceProfileJson = exportDeviceProfileJson,
                            )
                        }
                        composable<NowPlayingStyleRoute> {
                            val skinWindow = com.techpalle.rythm.playback.UpNextLogic.resolveTrackWindow(
                                queue = playerState.queue,
                                playbackOrder = playerState.playbackOrder,
                                currentIndex = playerState.currentIndex,
                                repeat = playerState.repeat,
                            )
                            NowPlayingSkinScreen(
                                song = playerState.currentSong,
                                isPlaying = playerState.isPlaying,
                                positionMs = positionMs,
                                durationMs = playerState.durationMs,
                                upNextTitle = skinWindow.next?.title,
                                selectedSkinName = playerSkinName,
                                onApplySkin = onSetPlayerSkin,
                                onBack = { navController.popBackStackSafely() },
                            )
                        }
                        composable<SearchRoute> {
                            SearchScreen(
                                state = searchState,
                                favouriteIds = favouriteIds,
                                onToggleFavourite = onToggleFavourite,
                                onEvent = onSearchEvent,
                                onBack = { navController.popBackStackSafely() },
                                onSongClick = { song, list ->
                                    val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySong(list, index, QueueSource.SEARCH)
                                },
                                onGoToAlbum = { album -> openAlbumDetail(album.id) },
                                onGoToArtist = { artist -> openArtistDetail(artist.id) },
                                onGoToGenre = { genre -> openGenreDetail(genre.id) },
                                onAddToPlaylist = onAddToPlaylist,
                                onPlayNext = handlePlayNext,
                                onShare = onShareSong,
                                onDelete = onDeleteSong,
                                currentSongId = playerState.currentSong?.id,
                                isPlaying = playerState.isPlaying,
                            )
                        }
                    }
                }
            }

            val miniBottomBarHeightPx = with(density) { miniBottomDp.toPx() }
            PlayerSheet(
                state = playerState,
                positionMs = positionMs,
                onEvent = onPlayerEvent,
                isFavourite = playerState.currentSong?.id in favouriteIds,
                onToggleFavourite = onToggleFavourite,
                sleepTimerState = sleepTimerState,
                bottomBarHeightPx = miniBottomBarHeightPx,
                showMiniPlayer = showMiniPlayer,
                playerSkinName = playerSkinName,
                onExpandedChange = { playerExpanded = it },
                onTrackOptions = { playerState.currentSong?.let { optionsSongId = it.id } },
            )

            // Now Playing track options: same shared sheet and dismissal policy
            // as every song row (run the action, then dismiss once).
            optionsSong?.let { song ->
                val addToQueue = LocalAddToQueue.current
                fun dismissAnd(action: () -> Unit) {
                    optionsSongId = null
                    action()
                }
                com.techpalle.rythm.ui.components.StitchSongOptionsSheet(
                    song = song,
                    isFavourite = song.id in favouriteIds,
                    onDismiss = { optionsSongId = null },
                    onToggleFavourite = { dismissAnd { onToggleFavourite(song.id) } },
                    onPlayNext = { dismissAnd { handlePlayNext(song) } },
                    onAddToQueue = { dismissAnd { addToQueue(song) } },
                    onGoToAlbum = {
                        dismissAnd {
                            playerExpanded = false
                            openAlbumDetail(song.albumId)
                        }
                    },
                    onGoToArtist = {
                        dismissAnd {
                            playerExpanded = false
                            openArtistDetail(song.artistId)
                        }
                    },
                    onAddToPlaylist = { dismissAnd { onAddToPlaylist(song) } },
                    onDetails = {
                        dismissAnd { optionsDetailsSong = song.id }
                    },
                    onShare = { dismissAnd { onShareSong(song) } },
                    onDelete = {
                        dismissAnd { optionsDeleteSongId = song.id }
                    },
                )
            }
            com.techpalle.rythm.ui.components.SongActionDialogs(
                detailsSong = optionsDetailsSongResolved,
                deleteCandidate = optionsDeleteSongResolved,
                onDismissDetails = { optionsDetailsSong = null },
                onDismissDelete = { optionsDeleteSongId = null },
                onConfirmDelete = { song ->
                    optionsDeleteSongId = null
                    onDeleteSong(song)
                },
            )
        }
    }
}
