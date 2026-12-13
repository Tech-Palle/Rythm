package com.techpalle.rythm.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.favourites.FavouriteEvent
import com.techpalle.rythm.ui.favourites.FavouritesScreen
import com.techpalle.rythm.ui.favourites.FavouritesUiState
import com.techpalle.rythm.ui.library.LibraryEvent
import com.techpalle.rythm.ui.library.LibraryScreen
import com.techpalle.rythm.ui.library.LibraryUiState
import com.techpalle.rythm.ui.playlists.PlaylistEvent
import com.techpalle.rythm.ui.search.SearchEvent
import com.techpalle.rythm.ui.search.SearchScreen
import com.techpalle.rythm.ui.search.SearchUiState
import com.techpalle.rythm.ui.playlists.PlaylistScreen
import com.techpalle.rythm.ui.playlists.PlaylistUiState
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.player.MiniPlayer
import com.techpalle.rythm.ui.player.miniPlayerInsetDp
import com.techpalle.rythm.ui.player.NowPlayingScreen
import com.techpalle.rythm.ui.player.PlayerEvent

private object Route {
    const val LIBRARY = "library"
    const val PLAYLISTS = "playlists"
    const val FAVOURITES = "favourites"
    const val NOW_PLAYING = "now_playing"
    const val SEARCH = "search"
}

private data class TopLevel(
    val route: String,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val TOP_LEVEL = listOf(
    TopLevel(Route.LIBRARY, R.string.library_title, Icons.Filled.Home),
    TopLevel(Route.PLAYLISTS, R.string.playlists_title, Icons.Filled.List),
    TopLevel(Route.FAVOURITES, R.string.favourites_title, Icons.Filled.Favorite),
)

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
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    /** Opens a Library detail (already fired via [onLibraryEvent]) from another tab. */
    fun openInLibrary(openDetail: () -> Unit) {
        openDetail()
        navController.navigate(Route.LIBRARY) {
            popUpTo(Route.LIBRARY) { inclusive = false }
            launchSingleTop = true
        }
    }

    val miniVisible = playerState.currentSong != null && playerState.queue.isNotEmpty()
    val miniInset = miniPlayerInsetDp(miniVisible).dp

    Scaffold(
        bottomBar = {
            NavigationBar {
                    TOP_LEVEL.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = stringResource(item.labelRes),
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
                }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            CompositionLocalProvider(LocalMiniPlayerInset provides miniInset) {
                NavHost(
                    navController = navController,
                    startDestination = Route.LIBRARY,
                    modifier = Modifier.fillMaxSize(),
                ) {
            composable(Route.LIBRARY) {
                LibraryScreen(
                    state = libraryState,
                    onEvent = onLibraryEvent,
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
                    onSearchClick = { navController.navigate(Route.SEARCH) },
                )
            }
            composable(Route.PLAYLISTS) {
                PlaylistScreen(
                    state = playlistState,
                    onEvent = onPlaylistEvent,
                    songById = songById,
                    onSongClick = { song, list ->
                        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                        onPlaySong(list, index, QueueSource.PLAYLIST)
                    },
                    onGoToAlbum = { album ->
                        openInLibrary { onLibraryEvent(LibraryEvent.OpenAlbum(album.id)) }
                    },
                    onGoToArtist = { artist ->
                        openInLibrary { onLibraryEvent(LibraryEvent.OpenArtist(artist.id)) }
                    },
                    onAddToPlaylist = onAddToPlaylist,
                    onPlayNext = onPlayNextSong,
                    onShare = onShareSong,
                    onDelete = onDeleteSong,
                    currentSongId = playerState.currentSong?.id,
                    isPlaying = playerState.isPlaying,
                )
            }
            composable(Route.FAVOURITES) {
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
                    onGoToAlbum = { album ->
                        openInLibrary { onLibraryEvent(LibraryEvent.OpenAlbum(album.id)) }
                    },
                    onGoToArtist = { artist ->
                        openInLibrary { onLibraryEvent(LibraryEvent.OpenArtist(artist.id)) }
                    },
                    onAddToPlaylist = onAddToPlaylist,
                    onShare = onShareSong,
                    onDelete = onDeleteSong,
                    currentSongId = playerState.currentSong?.id,
                    isPlaying = playerState.isPlaying,
                )
            }
            composable(Route.NOW_PLAYING) {
                NowPlayingScreen(
                    state = playerState,
                    positionMs = positionMs,
                    onEvent = onPlayerEvent,
                    onBack = { navController.popBackStack() },
                    isFavourite = playerState.currentSong?.id in favouriteIds,
                    onToggleFavourite = onToggleFavourite,
                )
            }
            composable(Route.SEARCH) {
                SearchScreen(
                    state = searchState,
                    onEvent = onSearchEvent,
                    onBack = { navController.popBackStack() },
                    onSongClick = { song, list ->
                        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                        onPlaySong(list, index, QueueSource.SEARCH)
                    },
                    onGoToAlbum = { album ->
                        onLibraryEvent(LibraryEvent.OpenAlbum(album.id))
                        navController.navigate(Route.LIBRARY) {
                            popUpTo(Route.LIBRARY) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onGoToArtist = { artist ->
                        onLibraryEvent(LibraryEvent.OpenArtist(artist.id))
                        navController.navigate(Route.LIBRARY) {
                            popUpTo(Route.LIBRARY) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onGoToGenre = { genre ->
                        onLibraryEvent(LibraryEvent.OpenGenre(genre.id))
                        navController.navigate(Route.LIBRARY) {
                            popUpTo(Route.LIBRARY) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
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
            AnimatedVisibility(
                visible = miniVisible,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                MiniPlayer(
                    state = playerState,
                    positionMs = positionMs,
                    onEvent = onPlayerEvent,
                    onOpen = { navController.navigate(Route.NOW_PLAYING) },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String) {
    Column(
        modifier = Modifier.padding(24.dp),
    ) {
        Text(title)
        Text(stringResource(R.string.coming_later))
    }
}
