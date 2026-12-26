package com.techpalle.rythm.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.data.SortPreferences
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
    val songs: List<PlaylistSong> = emptyList(),
    val showUndo: Boolean = false,
    val snackbar: String? = null,
    val allSongs: List<Song> = emptyList(),
    /** Artwork URLs for each playlist's own first four available songs. */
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
    private val sortPreferences: SortPreferences,
    /** [shuffle] is forwarded to the player so its shuffle state matches the queue. */
    private val onPlay: (List<Song>, Int, Boolean, QueueSource) -> Unit,
    private val alreadyInPlaylistMessage: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistUiState())
    val uiState: StateFlow<PlaylistUiState> = _uiState.asStateFlow()

    private var currentSongs: StateFlow<List<PlaylistSong>>? = null
    private var songsJob: Job? = null
    private var songSortJob: Job? = null

    /** One collector per playlist keeps list/grid artwork live without using global songs. */
    private val playlistArtworkJobs = mutableMapOf<Long, Job>()
    private val playlistItems = mutableMapOf<Long, List<PlaylistSong>>()

    init {
        viewModelScope.launch {
            repository.playlists.collect { list ->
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
                                updatePlaylistArtwork(id, items)
                            }
                        }
                    }
                }
                _uiState.update { state ->
                    applyPlaylistSort(
                        state.copy(
                            playlists = list,
                            playlistArtworkUris = state.playlistArtworkUris.filterKeys(ids::contains),
                        ),
                    )
                }
            }
        }
        viewModelScope.launch { musicRepository.songs.collect { list ->
            playlistItems.forEach { (id, items) -> updatePlaylistArtwork(id, items) }
            _uiState.update { it.copy(allSongs = list) }
        } }
        viewModelScope.launch {
            sortPreferences.observePlaylists().collect { choice ->
                _uiState.update { applyPlaylistSort(it.copy(playlistSort = choice)) }
            }
        }
        viewModelScope.launch {
            sortPreferences.observePlaylistViewMode().collect { gridView ->
                _uiState.update { it.copy(gridView = gridView) }
            }
        }
    }

    private fun updatePlaylistArtwork(playlistId: Long, items: List<PlaylistSong>) {
        val uris = playlistCollageUris(items, musicRepository::findSong)
        _uiState.update { state ->
            if (state.playlistArtworkUris[playlistId] == uris) state
            else state.copy(playlistArtworkUris = state.playlistArtworkUris + (playlistId to uris))
        }
    }

    private fun applyPlaylistSort(state: PlaylistUiState): PlaylistUiState =
        state.copy(playlists = PlaylistSort.sort(state.playlists, state.playlistSort))

    /** Re-derives the displayed song order from stored items plus the active song sort. */
    private fun applySongSort(state: PlaylistUiState): PlaylistUiState = state.copy(
        songs = PlaylistSort.sortSongs(state.songs, state.songSort, musicRepository::findSong),
    )

    private fun updatePlaylistSort(transform: (SortChoice) -> SortChoice) {
        val choice = transform(_uiState.value.playlistSort)
        _uiState.update { applyPlaylistSort(it.copy(playlistSort = choice)) }
        viewModelScope.launch { sortPreferences.savePlaylist(choice) }
    }

    private fun updateSongSort(transform: (SortChoice) -> SortChoice) {
        val playlistId = _uiState.value.selectedId ?: return
        val choice = transform(_uiState.value.songSort)
        _uiState.update { applySongSort(it.copy(songSort = choice)) }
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

            is PlaylistEvent.EnterEdit -> _uiState.update {
                it.copy(editingId = event.id, selectedId = event.id)
            }

            PlaylistEvent.ExitEdit -> _uiState.update { it.copy(editingId = null) }

            is PlaylistEvent.SavePlaylist -> viewModelScope.launch {
                repository.updateDetails(event.id, event.name, event.description)
                event.artworkUri?.let { repository.setArtwork(event.id, it) }
                repository.replaceItems(event.id, event.items)
                _uiState.update { it.copy(editingId = null) }
            }

            is PlaylistEvent.Delete -> viewModelScope.launch {
                repository.delete(event.id)
                _uiState.update {
                    it.copy(showUndo = true, selectedId = null, editingId = null)
                }
            }

            PlaylistEvent.UndoDelete -> viewModelScope.launch {
                repository.undoLastDelete()
                _uiState.update { it.copy(showUndo = false) }
            }

            PlaylistEvent.DismissUndo -> _uiState.update { it.copy(showUndo = false) }

            is PlaylistEvent.Open -> {
                open(event.id)
                _uiState.update { it.copy(editingId = null) }
            }

            PlaylistEvent.Back -> {
                songsJob?.cancel()
                songsJob = null
                songSortJob?.cancel()
                songSortJob = null
                currentSongs = null
                _uiState.update {
                    it.copy(selectedId = null, songs = emptyList(), editingId = null)
                }
            }

            is PlaylistEvent.AddSong -> add(event.playlistId, listOf(event.song))
            is PlaylistEvent.AddSongs -> add(event.playlistId, event.songs)

            is PlaylistEvent.RemoveItem -> viewModelScope.launch {
                repository.removeItem(event.playlistId, event.itemId)
            }

            is PlaylistEvent.MoveItem -> viewModelScope.launch {
                // Indices arrive from the displayed list; drag/move are only
                // enabled in custom order, where display order == stored order.
                val ids = repository.songs(event.playlistId).value.map { it.itemId }.toMutableList()
                if (event.from in ids.indices && event.to in ids.indices) {
                    val moved = ids.removeAt(event.from)
                    ids.add(event.to, moved)
                    repository.reorder(event.playlistId, ids)
                }
            }

            is PlaylistEvent.Play -> viewModelScope.launch {
                val stored = if (_uiState.value.selectedId == event.playlistId) {
                    _uiState.value.songs
                } else {
                    repository.songs(event.playlistId).value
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

    private fun open(id: Long) {
        songsJob?.cancel()
        songSortJob?.cancel()
        currentSongs = repository.songs(id)
        _uiState.update { it.copy(selectedId = id) }
        songSortJob = viewModelScope.launch {
            sortPreferences.observePlaylistSongs(id).collect { choice ->
                _uiState.update { state ->
                    if (state.selectedId == id) applySongSort(state.copy(songSort = choice))
                    else state
                }
            }
        }
        songsJob = viewModelScope.launch {
            currentSongs?.collect { songs ->
                _uiState.update { applySongSort(it.copy(songs = songs)) }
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
        songsJob?.cancel()
        songSortJob?.cancel()
        playlistArtworkJobs.values.forEach { it.cancel() }
        playlistArtworkJobs.clear()
        super.onCleared()
    }
}
