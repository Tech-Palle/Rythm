package com.techpalle.rythm.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val genres: List<Genre> = emptyList(),
)

sealed interface SearchEvent {
    data class QueryChanged(val query: String) : SearchEvent
    data object ClearQuery : SearchEvent
}

/**
 * Filters the live library for the search screen. Matching is
 * case-insensitive substring: songs by title/artist/album/genre, albums by
 * title/artist, artists and genres by name. A blank query yields no results.
 */
class SearchViewModel(
    private val repository: MusicRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var allSongs: List<Song> = emptyList()
    private var allAlbums: List<Album> = emptyList()
    private var allArtists: List<Artist> = emptyList()
    private var allGenres: List<Genre> = emptyList()

    init {
        viewModelScope.launch { repository.songs.collect { allSongs = it; applyQuery() } }
        viewModelScope.launch { repository.albums.collect { allAlbums = it; applyQuery() } }
        viewModelScope.launch { repository.artists.collect { allArtists = it; applyQuery() } }
        viewModelScope.launch { repository.genres.collect { allGenres = it; applyQuery() } }
    }

    fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.QueryChanged -> {
                _uiState.update { it.copy(query = event.query) }
                applyQuery()
            }
            SearchEvent.ClearQuery -> {
                _uiState.update { it.copy(query = "") }
                applyQuery()
            }
        }
    }

    private fun applyQuery() {
        val q = _uiState.value.query.trim().lowercase()
        if (q.isEmpty()) {
            _uiState.update {
                it.copy(songs = emptyList(), albums = emptyList(), artists = emptyList(), genres = emptyList())
            }
            return
        }
        _uiState.update {
            it.copy(
                songs = allSongs.filter { song ->
                    song.title.lowercase().contains(q) ||
                        song.artist.lowercase().contains(q) ||
                        song.album.lowercase().contains(q) ||
                        song.genre.lowercase().contains(q)
                },
                albums = allAlbums.filter { album ->
                    album.title.lowercase().contains(q) || album.artist.lowercase().contains(q)
                },
                artists = allArtists.filter { it.name.lowercase().contains(q) },
                genres = allGenres.filter { it.name.lowercase().contains(q) },
            )
        }
    }
}
