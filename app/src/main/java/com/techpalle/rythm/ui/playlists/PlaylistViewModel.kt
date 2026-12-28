package com.techpalle.rythm.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.LibraryFilterRepository
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.FilteredLibrary
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.MusicRepository
import com.techpalle.rythm.domain.repository.PlaylistRepository
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaylistUiState(
    val playlists: List<Playlist> = emptyList(),
    val selectedId: Long? = null,
    /** Visible songs of the selected playlist in the active song sort order. */
    val songs: List<PlaylistSong> = emptyList(),
    /** Full stored item list (including filter-hidden entries) while editing. */
    val editSongs: List<PlaylistSong> = emptyList(),
    /** True once the stored items for the editing playlist have arrived. */
    val editingReady: Boolean = false,
    /** Every stored song id of the selected playlist (blocks Add Songs duplicates). */
    val existingSongIds: Set<Long> = emptySet(),
    val showUndo: Boolean = false,
    val snackbar: String? = null,
    /** Library songs surviving the shared Settings filters (for Add Songs). */
    val allSongs: List<Song> = emptyList(),
    /** Artwork URLs for each playlist's own first four visible available songs. */
    val playlistArtworkUris: Map<Long, List<String?>> = emptyMap(),
    val gridView: Boolean = false,
    val playlistSort: SortChoice = SortChoice(LibrarySort.KEY_NAME, ascending = true),
    /** Sort for the songs of the selected playlist; [PlaylistSort.KEY_CUSTOM_ORDER] = stored order. */
    val songSort: SortChoice = SortChoice(PlaylistSort.KEY_CUSTOM_ORDER),
    val editingId: Long? = null,
)

sealed interface PlaylistEvent {
    data class Create(val name: String) : PlaylistEvent
    data class Rename(val id: Long, val name: String) : PlaylistEvent
    data class EnterEdit(val id: Long) : PlaylistEvent
    data object ExitEdit : PlaylistEvent
    data class SavePlaylist(
        val id: Long,
        val name: String,
        val description: String,
        val artworkUri: String?,
        val items: List<PlaylistSong>,
    ) : PlaylistEvent
    data class Delete(val id: Long) : PlaylistEvent
    data object UndoDelete : PlaylistEvent
    data object DismissUndo : PlaylistEvent
    data class Open(val id: Long) : PlaylistEvent
    data object Back : PlaylistEvent
    data class AddSong(val playlistId: Long, val song: Song) : PlaylistEvent
    data class AddSongs(val playlistId: Long, val songs: List<Song>) : PlaylistEvent
    data class RemoveItem(val playlistId: Long, val itemId: Long) : PlaylistEvent
    data class MoveItem(val playlistId: Long, val from: Int, val to: Int) : PlaylistEvent
    data class Play(val playlistId: Long, val shuffle: Boolean) : PlaylistEvent
    data object ClearSnackbar : PlaylistEvent
    data object ToggleView : PlaylistEvent
    data class SetArtwork(val playlistId: Long, val uri: String) : PlaylistEvent
    /** Playlist-list sort (the Playlists screen sheet). */
    data class SortKeySelected(val key: String) : PlaylistEvent
    data class SortDirectionSelected(val ascending: Boolean) : PlaylistEvent
    /** Song sort inside the selected playlist (Playlist Details sheet). */
    data class SongSortKeySelected(val key: String) : PlaylistEvent
    data class SongSortDirectionSelected(val ascending: Boolean) : PlaylistEvent
}

class PlaylistViewModel(
    private val repository: PlaylistRepository,
    private val musicRepository: MusicRepository,
    private val libraryFilter: LibraryFilterRepository,
    private val sortPreferences: SortPreferences,
    /** [shuffle] is forwarded to the player so its shuffle state matches the queue. */
    private val onPlay: (List<Song>, Int, Boolean, QueueSource) -> Unit,
    private val alreadyInPlaylistMessage: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistUiState())
    val uiState: StateFlow<PlaylistUiState> = _uiState.asStateFlow()

    private var songSortJob: Job? = null

    /** Raw repository playlists; displayed counts/durations are derived from the filter. */
    private var rawPlaylists: List<Playlist> = emptyList()
    private var filteredLibrary: FilteredLibrary = libraryFilter.state.value
    private var selectedRawSongs: List<PlaylistSong> = emptyList()

    /** One collector per playlist keeps list/grid artwork live without using global songs. */
    private val playlistArtworkJobs = mutableMapOf<Long, Job>()
    private val playlistItems = mutableMapOf<Long, List<PlaylistSong>>()

    init {
        viewModelScope.launch {
            repository.playlists.collect { list ->
                rawPlaylists = list
                val ids = list.map { it.id }.toSet()
                (playlistArtworkJobs.keys - ids).forEach { id ->
                    playlistArtworkJobs.remove(id)?.cancel()
                    playlistItems.remove(id)
                }
                ids.forEach { id ->
                    if (id !in playlistArtworkJobs) {
                        playlistArtworkJobs[id] = viewModelScope.launch {
                            repository.songs(id).collect { items ->
                                playlistItems[id] = items
                                if (_uiState.value.selectedId == id) {
                                    selectedRawSongs = items
                                }
                                refreshDerived()
                            }
                        }
                    }
                }
                refreshDerived()
            }
        }
        viewModelScope.launch {
            libraryFilter.state.collect { filtered ->
                filteredLibrary = filtered
                refreshDerived()
            }
        }
        viewModelScope.launch {
            sortPreferences.observePlaylists().collect { choice ->
                _uiState.update { state -> derive(state.copy(playlistSort = choice)) }
            }
        }
        viewModelScope.launch {
            sortPreferences.observePlaylistViewMode().collect { gridView ->
                _uiState.update { it.copy(gridView = gridView) }
            }
        }
    }

    /**
     * Single derivation for every filter-dependent playlist field: saved rows
     * stay stored, while visible songs, artwork, counts and durations all follow
     * the shared [libraryFilter] snapshot.
     */
    private fun derive(state: PlaylistUiState): PlaylistUiState {
        val visibleIds = filteredLibrary.visibleIds
        val visiblePlaylists = rawPlaylists.map { raw ->
            PlaylistFilterLogic.withSummary(raw, playlistItems[raw.id].orEmpty(), visibleIds)
        }
        val targetId = state.selectedId
        val shownSelected = if (targetId != null) {
            PlaylistFilterLogic.visibleSongs(selectedRawSongs, visibleIds)
        } else {
            emptyList()
        }
        val rawTarget = targetId?.let { id -> rawPlaylists.firstOrNull { it.id == id } }
        val ready = rawTarget != null && (rawTarget.songCount == 0 || selectedRawSongs.isNotEmpty())
        val editSongs = if (state.editingId != null && targetId == state.editingId) {
            selectedRawSongs
        } else {
            emptyList()
        }
        val artwork = visiblePlaylists.associate { playlist ->
            val shown = PlaylistFilterLogic
                .visibleSongs(playlistItems[playlist.id].orEmpty(), visibleIds)
                .filter { it.available }
            playlist.id to playlistCollageUris(shown, musicRepository::findSong)
        }
        return state.copy(
            playlists = PlaylistSort.sort(visiblePlaylists, state.playlistSort),
            allSongs = filteredLibrary.songs,
            songs = PlaylistSort.sortSongs(shownSelected, state.songSort, musicRepository::findSong),
            editSongs = editSongs,
            editingReady = ready,
            existingSongIds = if (targetId != null) {
                selectedRawSongs.mapTo(HashSet()) { it.songId }
            } else {
                emptySet()
            },
            playlistArtworkUris = artwork,
        )
    }

    private fun refreshDerived() {
        _uiState.update { state -> derive(state) }
    }

    private fun updatePlaylistSort(transform: (SortChoice) -> SortChoice) {
        val choice = transform(_uiState.value.playlistSort)
        _uiState.update { state -> derive(state.copy(playlistSort = choice)) }
        viewModelScope.launch { sortPreferences.savePlaylist(choice) }
    }

    private fun updateSongSort(transform: (SortChoice) -> SortChoice) {
        val playlistId = _uiState.value.selectedId ?: return
        val choice = transform(_uiState.value.songSort)
        _uiState.update { state ->
            if (state.selectedId == playlistId) derive(state.copy(songSort = choice)) else state
        }
        viewModelScope.launch { sortPreferences.savePlaylistSongs(playlistId, choice) }
    }

    fun onEvent(event: PlaylistEvent) {
        when (event) {
            is PlaylistEvent.Create -> viewModelScope.launch {
                if (event.name.isNotBlank()) repository.create(event.name)
            }

            is PlaylistEvent.Rename -> viewModelScope.launch {
                if (event.name.isNotBlank()) repository.rename(event.id, event.name)
            }

            is PlaylistEvent.EnterEdit -> {
                open(event.id)
                _uiState.update { state -> derive(state.copy(editingId = event.id)) }
            }

            PlaylistEvent.ExitEdit -> _uiState.update { state ->
                derive(state.copy(editingId = null))
            }

            is PlaylistEvent.SavePlaylist -> viewModelScope.launch {
                repository.updateDetails(event.id, event.name, event.description)
                event.artworkUri?.let { repository.setArtwork(event.id, it) }
                // editSongs contains every stored row (including filter-hidden
                // ones), so saving an unrelated edit never strips hidden entries.
                repository.replaceItems(event.id, event.items)
                _uiState.update { state -> derive(state.copy(editingId = null)) }
            }

            is PlaylistEvent.Delete -> viewModelScope.launch {
                repository.delete(event.id)
                _uiState.update { state ->
                    derive(
                        state.copy(
                            showUndo = true,
                            selectedId = null,
                            editingId = null,
                        ),
                    )
                }
            }

            PlaylistEvent.UndoDelete -> viewModelScope.launch {
                repository.undoLastDelete()
                _uiState.update { it.copy(showUndo = false) }
            }

            PlaylistEvent.DismissUndo -> _uiState.update { it.copy(showUndo = false) }

            is PlaylistEvent.Open -> {
                open(event.id)
                _uiState.update { state -> derive(state.copy(editingId = null)) }
            }

            PlaylistEvent.Back -> {
                songSortJob?.cancel()
                songSortJob = null
                selectedRawSongs = emptyList()
                _uiState.update { state ->
                    derive(
                        state.copy(
                            selectedId = null,
                            editingId = null,
                        ),
                    )
                }
            }

            is PlaylistEvent.AddSong -> add(event.playlistId, listOf(event.song))
            is PlaylistEvent.AddSongs -> add(event.playlistId, event.songs)

            is PlaylistEvent.RemoveItem -> viewModelScope.launch {
                repository.removeItem(event.playlistId, event.itemId)
            }

            is PlaylistEvent.MoveItem -> viewModelScope.launch {
                // Indices arrive from the displayed (filtered) list; drag/move
                // are only enabled in custom order. Rebuild the raw order so
                // filter-hidden rows keep their place and are never dropped.
                val raw = rawItemsFor(event.playlistId)
                val moved = PlaylistFilterLogic.moveDisplayed(
                    rawItems = raw,
                    visibleSongIds = filteredLibrary.visibleIds,
                    from = event.from,
                    to = event.to,
                )
                if (moved !== raw) {
                    repository.reorder(event.playlistId, moved.map { it.itemId })
                }
            }

            is PlaylistEvent.Play -> viewModelScope.launch {
                val stored = if (_uiState.value.selectedId == event.playlistId) {
                    _uiState.value.songs
                } else {
                    PlaylistFilterLogic.visibleSongs(
                        rawItemsFor(event.playlistId),
                        filteredLibrary.visibleIds,
                    )
                }
                val queue = stored.filter { it.available }
                    .mapNotNull { musicRepository.findSong(it.songId) }
                if (queue.isEmpty()) return@launch
                // Preserve the displayed (current sort) order for Play All; shuffle
                // the same list for Shuffle All and turn player shuffle state on.
                val ordered = if (event.shuffle) queue.shuffled() else queue
                onPlay(ordered, 0, event.shuffle, QueueSource.PLAYLIST)
            }

            PlaylistEvent.ClearSnackbar -> _uiState.update { it.copy(snackbar = null) }
            PlaylistEvent.ToggleView -> {
                val gridView = !_uiState.value.gridView
                _uiState.update { it.copy(gridView = gridView) }
                viewModelScope.launch { sortPreferences.savePlaylistViewMode(gridView) }
            }
            is PlaylistEvent.SetArtwork -> viewModelScope.launch {
                repository.setArtwork(event.playlistId, event.uri)
            }
            is PlaylistEvent.SortKeySelected -> updatePlaylistSort { it.copy(key = event.key) }
            is PlaylistEvent.SortDirectionSelected ->
                updatePlaylistSort { it.copy(ascending = event.ascending) }
            is PlaylistEvent.SongSortKeySelected -> updateSongSort { it.copy(key = event.key) }
            is PlaylistEvent.SongSortDirectionSelected ->
                updateSongSort { it.copy(ascending = event.ascending) }
        }
    }

    private fun rawItemsFor(playlistId: Long): List<PlaylistSong> =
        if (_uiState.value.selectedId == playlistId) {
            selectedRawSongs
        } else {
            playlistItems[playlistId].orEmpty()
        }

    private fun open(id: Long) {
        songSortJob?.cancel()
        // Playlist artwork collectors already mirror every playlist's raw rows
        // into [playlistItems], so opening a playlist needs no extra DB flow.
        selectedRawSongs = playlistItems[id].orEmpty()
        _uiState.update { state -> derive(state.copy(selectedId = id)) }
        songSortJob = viewModelScope.launch {
            sortPreferences.observePlaylistSongs(id).collect { choice ->
                _uiState.update { state ->
                    if (state.selectedId == id) derive(state.copy(songSort = choice))
                    else state
                }
            }
        }
    }

    private fun add(playlistId: Long, songs: List<Song>) = viewModelScope.launch {
        val result = repository.addSongs(playlistId, songs)
        _uiState.update {
            it.copy(
                snackbar = if (result.skipped > 0) alreadyInPlaylistMessage else null,
            )
        }
    }

    override fun onCleared() {
        songSortJob?.cancel()
        playlistArtworkJobs.values.forEach { it.cancel() }
        playlistArtworkJobs.clear()
    }
}
