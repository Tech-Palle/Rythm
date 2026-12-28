package com.techpalle.rythm.ui.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.LibraryFilterRepository
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.FavouriteRepository
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FavouritesUiState(
    val songs: List<Song> = emptyList(),
    val sortChoice: SortChoice = SortChoice(LibrarySort.KEY_DATE_ADDED, ascending = false),
)

sealed interface FavouriteEvent {
    data class Toggle(val songId: Long) : FavouriteEvent
    data class SortKeySelected(val key: String) : FavouriteEvent
    data class SortDirectionSelected(val ascending: Boolean) : FavouriteEvent
}

/**
 * Favourite songs resolved against the live library and sorted by the saved
 * choice. The "date added" key means when the song was favourited.
 */
class FavouriteViewModel(
    private val repository: FavouriteRepository,
    private val libraryFilter: LibraryFilterRepository,
    private val sortPreferences: SortPreferences,
) : ViewModel() {

    val favouriteIds: StateFlow<Set<Long>> = repository.favouriteIds

    private val _uiState = MutableStateFlow(FavouritesUiState())
    val uiState: StateFlow<FavouritesUiState> = _uiState.asStateFlow()

    private var favouriteSongList: List<Song> = emptyList()
    private var visibleSongIds: Set<Long> = emptySet()
    private var addedAtById: Map<Long, Long> = emptyMap()
    private var sortChoice: SortChoice = SortChoice(LibrarySort.KEY_DATE_ADDED, ascending = false)

    init {
        viewModelScope.launch { repository.favouriteSongs.collect { favouriteSongList = it; publish() } }
        viewModelScope.launch {
            libraryFilter.state.collect { visibleSongIds = it.visibleIds; publish() }
        }
        viewModelScope.launch { repository.favourites.collect { addedAtById = it; publish() } }
        viewModelScope.launch {
            sortPreferences.observeFavourites().collect { sortChoice = it; publish() }
        }
    }

    fun onEvent(event: FavouriteEvent) {
        when (event) {
            is FavouriteEvent.Toggle -> viewModelScope.launch { repository.toggle(event.songId) }
            is FavouriteEvent.SortKeySelected -> updateSort { it.copy(key = event.key) }
            is FavouriteEvent.SortDirectionSelected -> updateSort { it.copy(ascending = event.ascending) }
        }
    }

    private fun updateSort(transform: (SortChoice) -> SortChoice) {
        sortChoice = transform(sortChoice)
        publish()
        viewModelScope.launch { sortPreferences.saveFavourites(sortChoice) }
    }

    private fun publish() {
        // Saved favourite rows stay untouched; only songs surviving the shared
        // library filter are shown, counted and played here.
        val favourites = favouriteSongList.filter { it.id in visibleSongIds }
        val sorted = if (sortChoice.key == LibrarySort.KEY_DATE_ADDED) {
            val byAdded = compareBy<Song> { addedAtById[it.id] ?: 0L }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id }
            val ordered = favourites.sortedWith(byAdded)
            if (sortChoice.ascending) ordered else ordered.reversed()
        } else {
            LibrarySort.sortSongs(favourites, sortChoice)
        }
        _uiState.update { it.copy(songs = sorted, sortChoice = sortChoice) }
    }
}
