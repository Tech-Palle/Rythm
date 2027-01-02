package com.techpalle.rythm

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.techpalle.rythm.data.local.DatabaseState
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.contentUri
import com.techpalle.rythm.ui.favourites.FavouriteEvent
import com.techpalle.rythm.ui.favourites.FavouriteViewModel
import com.techpalle.rythm.ui.library.LibraryEvent
import com.techpalle.rythm.ui.library.LibraryViewModel
import com.techpalle.rythm.ui.navigation.RythmNavHost
import com.techpalle.rythm.ui.playlists.PlaylistEvent
import com.techpalle.rythm.ui.playlists.PlaylistViewModel
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.search.SearchEvent
import com.techpalle.rythm.ui.search.SearchViewModel
import com.techpalle.rythm.ui.player.PlayerEvent
import com.techpalle.rythm.ui.player.PlayerViewModel
import com.techpalle.rythm.ui.equalizer.EqualizerViewModel
import com.techpalle.rythm.ui.home.HomeViewModel
import com.techpalle.rythm.ui.settings.SettingsViewModel
import com.techpalle.rythm.ui.theme.RythmColorRevealHost
import com.techpalle.rythm.ui.DatabaseGateScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private var searchViewModel: SearchViewModel? = null
    private var settingsViewModel: SettingsViewModel? = null
    private var equalizerViewModel: EqualizerViewModel? = null
    private var pendingPlay: (() -> Unit)? = null
    private var container: AppContainer? = null
    private val deleteScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val pendingDeleteQueue = ArrayDeque<Song>()
    private var pendingDeleteBatch: List<Song> = emptyList()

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

    private val deleteRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (pendingDeleteBatch.isNotEmpty()) {
                onSongsDeleted(pendingDeleteBatch)
                pendingDeleteBatch = emptyList()
            } else if (pendingDeleteQueue.isNotEmpty()) {
                val song = pendingDeleteQueue.removeFirst()
                onSongsDeleted(listOf(song))
                processDeleteQueue()
            }
        } else {
            pendingDeleteBatch = emptyList()
            pendingDeleteQueue.clear()
        }
    }

    private val writePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val songs = pendingDeleteQueue.toList()
            pendingDeleteQueue.clear()
            deleteDirectly(songs)
        } else {
            pendingDeleteQueue.clear()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as RythmApp).container
        this.container = container

        // Fresh launch = new task/process launch. Rotation and system-recreated
        // activities keep saved state in a process that already created an
        // activity; returning from background never re-runs this effect.
        val firstActivityInProcess = !RythmApp.activityCreatedInProcess
        RythmApp.activityCreatedInProcess = true
        val isFreshLaunch = savedInstanceState == null || firstActivityInProcess

        // Read the saved app color synchronously before the first frame so the
        // default palette never flashes while DataStore loads asynchronously.
        val cachedAppColor = container.sortPreferences.appColorSnapshot()

        setContent {
            val appColorId: String? by container.sortPreferences.observeAppColor()
                .collectAsStateWithLifecycle<String?>(initialValue = cachedAppColor)
            LaunchedEffect(appColorId) {
                appColorId?.let(container.sortPreferences::cacheAppColor)
            }
            RythmColorRevealHost(appColorId = appColorId) {
                val dbState by container.databaseHolder.state.collectAsStateWithLifecycle()
                when (val state = dbState) {
                    is DatabaseState.Opening -> DatabaseGateScreen()
                    is DatabaseState.Failed -> DatabaseGateScreen(
                        message = state.message,
                        backupPath = state.backupPath,
                        onRetry = container.databaseHolder::retry,
                    )
                    is DatabaseState.Ready -> {
                val libraryVm: LibraryViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return LibraryViewModel(
                                repository = container.musicRepository,
                                libraryFilter = container.libraryFilterRepository,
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
                            return PlayerViewModel(
                                container.playbackController,
                                container.sortPreferences,
                                container.libraryFilterRepository,
                            ) as T
                        }
                    },
                )
                val favouriteVm: FavouriteViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return FavouriteViewModel(
                                repository = container.favouriteRepository,
                                libraryFilter = container.libraryFilterRepository,
                                sortPreferences = container.sortPreferences,
                            ) as T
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
                                libraryFilter = container.libraryFilterRepository,
                                sortPreferences = container.sortPreferences,
                                onPlay = { songs, index, shuffle, source ->
                                    playSongs(songs, index, shuffle, source)
                                },
                                alreadyInPlaylistMessage = getString(R.string.already_in_playlist),
                            ) as T
                        }
                    },
                )
                val searchVm: SearchViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return SearchViewModel(container.libraryFilterRepository) as T
                        }
                    },
                )
                val settingsVm: SettingsViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return SettingsViewModel(
                                sortPreferences = container.sortPreferences,
                                clearHistory = { container.playTracker.clearHistory() },
                            ) as T
                        }
                    },
                )
                val equalizerVm: EqualizerViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return EqualizerViewModel(
                                sortPreferences = container.sortPreferences,
                                outputMonitor = container.outputMonitor,
                                outputProfileController = container.outputProfileController,
                            ) as T
                        }
                    },
                )
                val homeVm: HomeViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return HomeViewModel(container.homeRepository) as T
                        }
                    },
                )
                libraryViewModel = libraryVm
                playerViewModel = playerVm
                favouriteViewModel = favouriteVm
                playlistViewModel = playlistVm
                searchViewModel = searchVm
                settingsViewModel = settingsVm
                equalizerViewModel = equalizerVm

                val libraryState by libraryVm.uiState.collectAsStateWithLifecycle()
                val playerState by playerVm.uiState.collectAsStateWithLifecycle()
                val positionMs = playerVm.positionMs.collectAsStateWithLifecycle(initialValue = 0L)
                val sleepTimerState by playerVm.sleepTimerState.collectAsStateWithLifecycle()
                val playerSkinName by playerVm.playerSkinName.collectAsStateWithLifecycle()
                val favouriteIds by favouriteVm.favouriteIds.collectAsStateWithLifecycle()
                val playlistState by playlistVm.uiState.collectAsStateWithLifecycle()
                val searchState by searchVm.uiState.collectAsStateWithLifecycle()
                val favouritesState by favouriteVm.uiState.collectAsStateWithLifecycle()
                val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
                val equalizerState by equalizerVm.settings.collectAsStateWithLifecycle()
                val equalizerImportPreview by equalizerVm.importPreview.collectAsStateWithLifecycle()
                val outputSnapshot by equalizerVm.outputSnapshot.collectAsStateWithLifecycle()
                val outputResolution by equalizerVm.outputResolution.collectAsStateWithLifecycle()
                val outputSettings by equalizerVm.outputSettings.collectAsStateWithLifecycle()
                val deviceProfileImport by equalizerVm.deviceProfileImport.collectAsStateWithLifecycle()
                val homeState by homeVm.state.collectAsStateWithLifecycle()
                var songToAdd by remember { mutableStateOf<Song?>(null) }
                var songPlaylistIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
                val addToPlaylistScope = rememberCoroutineScope()
                val membershipMutex = remember { Mutex() }
                val rootSnackbarHost = remember { androidx.compose.material3.SnackbarHostState() }
                val snackbar = remember(rootSnackbarHost) {
                    com.techpalle.rythm.ui.components.RythmSnackbarController(rootSnackbarHost)
                }
                LaunchedEffect(songToAdd?.id) {
                    val song = songToAdd
                    songPlaylistIds = if (song == null) {
                        emptySet()
                    } else {
                        container.playlistRepository.playlistIdsContaining(song.id)
                    }
                }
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

                // Fresh-launch resume: only on a fresh launch, once the library
                // has loaded and permission is granted. Playback starts only
                // after the media controller is connected and the player is ready.
                LaunchedEffect(isFreshLaunch, libraryState.isLoading, libraryState.permissionGranted, libraryState.songs.isNotEmpty()) {
                    android.util.Log.d(
                        "RythmRestore",
                        "launcher effect fresh=$isFreshLaunch loading=${libraryState.isLoading} " +
                            "granted=${libraryState.permissionGranted} songs=${libraryState.songs.size}",
                    )
                    if (!isFreshLaunch) return@LaunchedEffect
                    if (libraryState.isLoading || !libraryState.permissionGranted) return@LaunchedEffect
                    if (libraryState.songs.isEmpty()) return@LaunchedEffect
                    playerVm.maybeRestoreOnAppOpen(libraryState.songs)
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

                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize(),
                ) {
                RythmNavHost(
                    libraryState = libraryState,
                    playerState = playerState,
                    onLibraryEvent = libraryVm::onEvent,
                    onPlayerEvent = playerVm::onEvent,
                    onPlaySong = { songs, index, source -> playSongs(songs, index, false, source) },
                    onOpenSettings = { openAppSettings() },
                    favouriteIds = favouriteIds,
                    onToggleFavourite = { favouriteVm.onEvent(FavouriteEvent.Toggle(it)) },
                    playlistState = playlistState,
                    onPlaylistEvent = playlistVm::onEvent,
                    onAddToPlaylist = { songToAdd = it },
                    onPlayAll = { songs, source -> playSongs(songs, 0, shuffle = false, source = source) },
                    onShuffleAll = { songs, source -> playSongs(songs, 0, shuffle = true, source = source) },
                    onShuffleAllLibrary = { songs -> shuffleAllSongs(songs) },
                    onPlayNextSong = { song ->
                        playerViewModel?.onEvent(PlayerEvent.PlayNext(song))
                    },
                    onShareSong = { song -> shareSong(song) },
                    onDeleteSong = { song -> deleteSongs(listOf(song)) },
                    searchState = searchState,
                    onSearchEvent = searchVm::onEvent,
                    favouritesState = favouritesState,
                    onFavouriteEvent = favouriteVm::onEvent,
                    songById = { id -> container.musicRepository.findSong(id) },
                    positionMs = positionMs,
                    sleepTimerState = sleepTimerState,
                    playerSkinName = playerSkinName,
                    onSetPlayerSkin = { playerVm.onEvent(com.techpalle.rythm.ui.player.PlayerEvent.SetPlayerSkin(it)) },
                    settingsState = settingsState,
                    onSettingsEvent = settingsVm::onEvent,
                    equalizerState = equalizerState,
                    onEqualizerEvent = equalizerVm::onEvent,
                    equalizerImportPreview = equalizerImportPreview,
                    exportEqualizerJson = equalizerVm::exportActiveProfileJson,
                    outputSnapshot = outputSnapshot,
                    outputResolution = outputResolution,
                    outputSettings = outputSettings,
                    deviceProfileImport = deviceProfileImport,
                    exportDeviceProfileJson = equalizerVm::exportDeviceProfileJson,
                    homeState = homeState,
                )

                songToAdd?.let { song ->
                    com.techpalle.rythm.ui.components.AddToPlaylistSheet(
                        song = song,
                        playlists = playlistState.playlists,
                        alreadyInPlaylistIds = songPlaylistIds,
                        isFavourite = song.id in favouriteIds,
                        favouriteCount = favouritesState.songs.size,
                        onDismiss = { songToAdd = null },
                        onTogglePlaylist = { playlist, add ->
                            addToPlaylistScope.launch {
                                membershipMutex.withLock {
                                    if (add) {
                                        container.playlistRepository.addSongs(playlist.id, listOf(song))
                                    } else {
                                        val itemId = container.playlistRepository.itemIdInPlaylist(playlist.id, song.id)
                                        if (itemId != null) {
                                            container.playlistRepository.removeItem(playlist.id, itemId)
                                        }
                                    }
                                    // Refresh membership immediately so the tick and the row count
                                    // follow the database without waiting for a full reload.
                                    songPlaylistIds = container.playlistRepository.playlistIdsContaining(song.id)
                                }
                                val msg = if (add) R.string.added_to_playlist else R.string.removed_from_playlist
                                snackbar.show(
                                    com.techpalle.rythm.ui.components.RythmMessage(
                                        message = getString(msg),
                                    ),
                                )
                            }
                        },
                        onToggleFavourite = { add ->
                            if (add != (song.id in favouriteIds)) {
                                favouriteVm.onEvent(FavouriteEvent.Toggle(song.id))
                            }
                            val msg = if (add) R.string.added_to_favourites_message else R.string.removed_from_favourites
                            addToPlaylistScope.launch {
                                snackbar.show(
                                    com.techpalle.rythm.ui.components.RythmMessage(
                                        message = getString(msg),
                                    ),
                                )
                            }
                        },
                        onCreateAndAdd = { name ->
                            addToPlaylistScope.launch {
                                membershipMutex.withLock {
                                    val id = container.playlistRepository.create(name)
                                    container.playlistRepository.addSongs(id, listOf(song))
                                    songPlaylistIds = container.playlistRepository.playlistIdsContaining(song.id)
                                }
                                snackbar.show(
                                    com.techpalle.rythm.ui.components.RythmMessage(
                                        message = getString(R.string.added_to_playlist),
                                    ),
                                )
                            }
                            songToAdd = null
                        },
                    )
                }
                com.techpalle.rythm.ui.components.RythmSnackbarHost(
                    hostState = rootSnackbarHost,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                )
                }
                    }
                }
            }
        }
    }

    /** Notification permission is requested in context, when playback starts. */
    private fun playWithPermission(play: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingPlay = play
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            play.invoke()
        }
    }

    private fun playSongs(
        songs: List<Song>,
        index: Int,
        shuffle: Boolean = false,
        source: QueueSource = QueueSource.LIBRARY,
    ) {
        playWithPermission {
            playerViewModel?.onEvent(PlayerEvent.PlayQueue(songs, index, shuffle, source = source))
        }
    }

    private fun shuffleAllSongs(songs: List<Song>) {
        playWithPermission {
            playerViewModel?.onEvent(PlayerEvent.ShuffleAll(songs))
        }
    }

    private fun shareSong(song: Song) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = song.mimeType.ifBlank { "audio/*" }
            putExtra(Intent.EXTRA_STREAM, song.contentUri())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, null))
    }

    private fun deleteSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        pendingDeleteQueue.addAll(songs)
        processDeleteQueue()
    }

    private fun processDeleteQueue() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val batch = pendingDeleteQueue.toList()
                if (batch.isEmpty()) return
                pendingDeleteQueue.clear()
                pendingDeleteBatch = batch
                val request = MediaStore.createDeleteRequest(
                    contentResolver,
                    batch.map { it.contentUri() },
                )
                deleteRequestLauncher.launch(
                    IntentSenderRequest.Builder(request.intentSender).build(),
                )
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> deleteOneOnQ()
            else -> {
                if (ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    val songs = pendingDeleteQueue.toList()
                    pendingDeleteQueue.clear()
                    deleteDirectly(songs)
                } else {
                    writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteOneOnQ() {
        val song = pendingDeleteQueue.firstOrNull() ?: return
        try {
            contentResolver.delete(song.contentUri(), null, null)
            pendingDeleteQueue.removeFirst()
            onSongsDeleted(listOf(song))
            if (pendingDeleteQueue.isNotEmpty()) deleteOneOnQ()
        } catch (e: RecoverableSecurityException) {
            deleteRequestLauncher.launch(
                IntentSenderRequest.Builder(recoverableSender(e)).build(),
            )
        }
    }

    /**
     * getUserAction() returns a PendingIntent on API 29-30 and a RemoteAction
     * on API 31+. Reflect so both paths yield the IntentSender without
     * triggering NoSuchMethodError from the changed return type.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun recoverableSender(e: RecoverableSecurityException): android.content.IntentSender {
        val action = e.javaClass.getMethod("getUserAction").invoke(e)
        return try {
            action.javaClass.getMethod("getActionIntent").invoke(action) as android.content.IntentSender
        } catch (_: NoSuchMethodException) {
            action.javaClass.getMethod("getIntentSender").invoke(action) as android.content.IntentSender
        }
    }

    private fun deleteDirectly(songs: List<Song>) {
        val deleted = songs.filter { song ->
            runCatching { contentResolver.delete(song.contentUri(), null, null) > 0 }
                .getOrDefault(false)
        }
        if (deleted.isNotEmpty()) onSongsDeleted(deleted)
    }

    /** After files are gone: purge favourites/playlists/queue references and rescan. */
    private fun onSongsDeleted(songs: List<Song>) {
        if (songs.isEmpty()) return
        val ids = songs.map { it.id }
        deleteScope.launch {
            val c = container ?: return@launch
            ids.forEach { c.favouriteRepository.remove(it) }
            ids.forEach { c.playlistRepository.removeSongEverywhere(it) }
            playerViewModel?.onEvent(PlayerEvent.SongsDeleted(ids.toSet()))
            c.musicRepository.refresh()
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
