package com.techpalle.rythm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.favourites.FavouriteEvent
import com.techpalle.rythm.ui.favourites.FavouriteViewModel
import com.techpalle.rythm.ui.library.LibraryEvent
import com.techpalle.rythm.ui.library.LibraryViewModel
import com.techpalle.rythm.ui.navigation.RythmNavHost
import com.techpalle.rythm.ui.playlists.PlaylistEvent
import com.techpalle.rythm.ui.playlists.PlaylistViewModel
import com.techpalle.rythm.ui.player.PlayerEvent
import com.techpalle.rythm.ui.player.PlayerViewModel
import com.techpalle.rythm.ui.theme.RythmTheme

class MainActivity : ComponentActivity() {

    private val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    private var libraryViewModel: LibraryViewModel? = null
    private var playerViewModel: PlayerViewModel? = null
    private var favouriteViewModel: FavouriteViewModel? = null
    private var playlistViewModel: PlaylistViewModel? = null
    private var pendingPlay: (() -> Unit)? = null

    private val requestStorage = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        libraryViewModel?.onEvent(LibraryEvent.PermissionResult(granted))
    }

    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        pendingPlay?.invoke()
        pendingPlay = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as RythmApp).container

        setContent {
            RythmTheme {
                val libraryVm: LibraryViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return LibraryViewModel(
                                repository = container.musicRepository,
                                sortPreferences = container.sortPreferences,
                                hasPermission = {
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        storagePermission,
                                    ) == PackageManager.PERMISSION_GRANTED
                                },
                            ) as T
                        }
                    },
                )
                val playerVm: PlayerViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return PlayerViewModel(container.playbackController) as T
                        }
                    },
                )
                val favouriteVm: FavouriteViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return FavouriteViewModel(container.favouriteRepository) as T
                        }
                    },
                )
                val playlistVm: PlaylistViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return PlaylistViewModel(
                                repository = container.playlistRepository,
                                musicRepository = container.musicRepository,
                                onPlay = { songs, index -> playSongs(songs, index) },
                                alreadyInPlaylistMessage = getString(R.string.already_in_playlist),
                            ) as T
                        }
                    },
                )
                libraryViewModel = libraryVm
                playerViewModel = playerVm
                favouriteViewModel = favouriteVm
                playlistViewModel = playlistVm

                val libraryState by libraryVm.uiState.collectAsStateWithLifecycle()
                val playerState by playerVm.uiState.collectAsStateWithLifecycle()
                val favouriteIds by favouriteVm.favouriteIds.collectAsStateWithLifecycle()
                val playlistState by playlistVm.uiState.collectAsStateWithLifecycle()
                var songToAdd by remember { mutableStateOf<Song?>(null) }
                var showPermissionDialog by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            storagePermission,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        showPermissionDialog = true
                    }
                }

                if (showPermissionDialog) {
                    AlertDialog(
                        onDismissRequest = { showPermissionDialog = false },
                        title = { Text(stringResource(R.string.permission_title)) },
                        text = { Text(stringResource(R.string.permission_body)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showPermissionDialog = false
                                requestStorage.launch(storagePermission)
                            }) { Text(stringResource(R.string.allow_access)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showPermissionDialog = false }) {
                                Text(stringResource(R.string.not_now))
                            }
                        },
                    )
                }

                RythmNavHost(
                    libraryState = libraryState,
                    playerState = playerState,
                    onLibraryEvent = libraryVm::onEvent,
                    onPlayerEvent = playerVm::onEvent,
                    onPlaySong = { songs, index -> playSongs(songs, index) },
                    onOpenSettings = { openAppSettings() },
                    favouriteIds = favouriteIds,
                    onToggleFavourite = { favouriteVm.onEvent(FavouriteEvent.Toggle(it)) },
                    playlistState = playlistState,
                    onPlaylistEvent = playlistVm::onEvent,
                    onAddToPlaylist = { songToAdd = it },
                    onPlayAll = { songs -> playSongs(songs, 0, shuffle = false) },
                    onShuffleAll = { songs -> playSongs(songs, 0, shuffle = true) },
                )

                songToAdd?.let { song ->
                    AlertDialog(
                        onDismissRequest = { songToAdd = null },
                        title = { Text(stringResource(R.string.add_to_playlist)) },
                        text = {
                            Column {
                                playlistState.playlists.forEach { playlist ->
                                    TextButton(
                                        onClick = {
                                            playlistVm.onEvent(
                                                PlaylistEvent.AddSong(playlist.id, song),
                                            )
                                            songToAdd = null
                                        },
                                    ) {
                                        Text(playlist.name)
                                    }
                                }
                                if (playlistState.playlists.isEmpty()) {
                                    Text(stringResource(R.string.playlist_empty))
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { songToAdd = null }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    /** Notification permission is requested in context, when playback starts. */
    private fun playSongs(songs: List<Song>, index: Int, shuffle: Boolean = false) {
        val play = {
            playerViewModel?.onEvent(PlayerEvent.PlayQueue(songs, index, shuffle))
            Unit
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingPlay = play
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            play()
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        runCatching { startActivity(intent) }
    }
}
