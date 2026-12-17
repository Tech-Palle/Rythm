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
    data class AddAll(val playlistId: Long, val songs: List<Song>) : PlaylistEvent
    data class RemoveItem(val playlistId: Long, val itemId: Long) : PlaylistEvent
    data class MoveItem(val playlistId: Long, val from: Int, val to: Int) : PlaylistEvent
    data class Play(val playlistId: Long, val shuffle: Boolean) : PlaylistEvent
    data object ClearSnackbar : PlaylistEvent
    data object ToggleView : PlaylistEvent
    data class RemoveDuplicates(val playlistId: Long) : PlaylistEvent
    data class SortSongs(val playlistId: Long) : PlaylistEvent
    data class SetArtwork(val playlistId: Long, val uri: String) : PlaylistEvent
    data class SortKeySelected(val key: String) : PlaylistEvent
    data class SortDirectionSelected(val ascending: Boolean) : PlaylistEvent
}

class PlaylistViewModel(
    private val repository: PlaylistRepository,
    private val musicRepository: MusicRepository,
    private val sortPreferences: SortPreferences,
    private val onPlay: (List<Song>, Int, QueueSource) -> Unit,
    private val alreadyInPlaylistMessage: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistUiState())
    val uiState: StateFlow<PlaylistUiState> = _uiState.asStateFlow()

    private var currentSongs: StateFlow<List<PlaylistSong>>? = null
    private var songsJob: kotlinx.coroutines.Job? = null

    /** One collector per playlist keeps list/grid artwork live without using global songs. */
    private val playlistArtworkJobs = mutableMapOf<Long, kotlinx.coroutines.Job>()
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

    private fun updatePlaylistSort(transform: (SortChoice) -> SortChoice) {
        val choice = transform(_uiState.value.playlistSort)
        _uiState.update { applyPlaylistSort(it.copy(playlistSort = choice)) }
        viewModelScope.launch { sortPreferences.savePlaylist(choice) }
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
                currentSongs = null
                _uiState.update {
                    it.copy(selectedId = null, songs = emptyList(), editingId = null)
                }
            }

            is PlaylistEvent.AddSong -> add(event.playlistId, listOf(event.song))
            is PlaylistEvent.AddAll -> add(event.playlistId, event.songs)

            is PlaylistEvent.RemoveItem -> viewModelScope.launch {
                repository.removeItem(event.playlistId, event.itemId)
            }

            is PlaylistEvent.MoveItem -> viewModelScope.launch {
                val ids = _uiState.value.songs.map { it.itemId }.toMutableList()
                if (event.from in ids.indices && event.to in ids.indices) {
                    val moved = ids.removeAt(event.from)
                    ids.add(event.to, moved)
                    repository.reorder(event.playlistId, ids)
                }
            }

            is PlaylistEvent.Play -> viewModelScope.launch {
                val queue = repository.songs(event.playlistId).value
                    .filter { it.available }
                    .mapNotNull { musicRepository.findSong(it.songId) }
                val ordered = if (event.shuffle) queue.shuffled() else queue
                if (ordered.isNotEmpty()) onPlay(ordered, 0, QueueSource.PLAYLIST)
            }

            PlaylistEvent.ClearSnackbar -> _uiState.update { it.copy(snackbar = null) }
            PlaylistEvent.ToggleView -> {
                val gridView = !_uiState.value.gridView
                _uiState.update { it.copy(gridView = gridView) }
                viewModelScope.launch { sortPreferences.savePlaylistViewMode(gridView) }
            }
            is PlaylistEvent.RemoveDuplicates -> viewModelScope.launch {
                val items = repository.songs(event.playlistId).value
                val seen = linkedSetOf<Long>()
                items.forEach { item ->
                    if (!seen.add(item.songId)) {
                        repository.removeItem(event.playlistId, item.itemId)
                    }
                }
            }
            is PlaylistEvent.SortSongs -> viewModelScope.launch {
                val sorted = repository.songs(event.playlistId).value.sortedBy { it.title.lowercase() }
                repository.reorder(event.playlistId, sorted.map { it.itemId })
            }
            is PlaylistEvent.SetArtwork -> viewModelScope.launch {
                repository.setArtwork(event.playlistId, event.uri)
            }
            is PlaylistEvent.SortKeySelected -> updatePlaylistSort { it.copy(key = event.key) }
            is PlaylistEvent.SortDirectionSelected ->
                updatePlaylistSort { it.copy(ascending = event.ascending) }
        }
    }

    private fun open(id: Long) {
        songsJob?.cancel()
        currentSongs = repository.songs(id)
        _uiState.update { it.copy(selectedId = id) }
        songsJob = viewModelScope.launch {
            currentSongs?.collect { songs -> _uiState.update { it.copy(songs = songs) } }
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
        playlistArtworkJobs.values.forEach { it.cancel() }
        playlistArtworkJobs.clear()
        super.onCleared()
    }
}
