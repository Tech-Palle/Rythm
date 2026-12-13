package com.techpalle.rythm.ui.library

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

sealed interface LibraryDetail {
    data class AlbumDetail(val id: Long) : LibraryDetail
    data class ArtistDetail(val id: Long) : LibraryDetail
    data class GenreDetail(val id: Long) : LibraryDetail
}

data class LibraryUiState(
    val permissionGranted: Boolean = false,
    val isLoading: Boolean = false,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val tab: Int = 0,
    val detail: LibraryDetail? = null,
    val detailTitle: String = "",
    val detailSongs: List<Song> = emptyList(),
    val detailAlbums: List<Album> = emptyList(),
    val query: String = "",
    val searchActive: Boolean = false,
)

sealed interface LibraryEvent {
    data object Refresh : LibraryEvent
    data class SelectTab(val tab: Int) : LibraryEvent
    data class OpenAlbum(val id: Long) : LibraryEvent
    data class OpenArtist(val id: Long) : LibraryEvent
    data class OpenGenre(val id: Long) : LibraryEvent
    data object Back : LibraryEvent
    data class PermissionResult(val granted: Boolean) : LibraryEvent
    data class QueryChanged(val query: String) : LibraryEvent
    data object ToggleSearch : LibraryEvent
}

class LibraryViewModel(
    private val repository: MusicRepository,
    private val hasPermission: () -> Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(permissionGranted = hasPermission()))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { repository.isLoading.collect { loading -> _uiState.update { it.copy(isLoading = loading) } } }
        viewModelScope.launch {
            repository.songs.collect { songs ->
                _uiState.update { state ->
                    state.copy(songs = songs, detailSongs = songsForDetail(state.detail, songs))
                }
            }
        }
        viewModelScope.launch {
            repository.albums.collect { albums ->
                _uiState.update { state ->
                    state.copy(
                        albums = albums,
                        detailAlbums = if (state.detail is LibraryDetail.ArtistDetail) {
                            repository.albumsForArtist(state.detail.id)
                        } else {
                            state.detailAlbums
                        },
                    )
                }
            }
        }
        viewModelScope.launch { repository.artists.collect { artists -> _uiState.update { it.copy(artists = artists) } } }
        viewModelScope.launch { repository.genres.collect { genres -> _uiState.update { it.copy(genres = genres) } } }

        if (_uiState.value.permissionGranted) {
            viewModelScope.launch { repository.refresh() }
        }
    }

    fun onEvent(event: LibraryEvent) {
        when (event) {
            LibraryEvent.Refresh -> viewModelScope.launch { repository.refresh() }
            is LibraryEvent.SelectTab -> _uiState.update { it.copy(tab = event.tab) }
            is LibraryEvent.OpenAlbum -> openDetail(LibraryDetail.AlbumDetail(event.id))
            is LibraryEvent.OpenArtist -> openDetail(LibraryDetail.ArtistDetail(event.id))
            is LibraryEvent.OpenGenre -> openDetail(LibraryDetail.GenreDetail(event.id))
            LibraryEvent.Back -> _uiState.update {
                it.copy(detail = null, detailTitle = "", detailSongs = emptyList(), detailAlbums = emptyList())
            }
            is LibraryEvent.PermissionResult -> {
                _uiState.update { it.copy(permissionGranted = event.granted) }
                if (event.granted) viewModelScope.launch { repository.refresh() }
            }

            is LibraryEvent.QueryChanged -> _uiState.update { it.copy(query = event.query) }
            LibraryEvent.ToggleSearch -> _uiState.update {
                val next = !it.searchActive
                it.copy(searchActive = next, query = if (next) it.query else "")
            }
        }
    }

    private fun openDetail(detail: LibraryDetail) {
        val state = _uiState.value
        val title = when (detail) {
            is LibraryDetail.AlbumDetail -> state.albums.firstOrNull { it.id == detail.id }?.title.orEmpty()
            is LibraryDetail.ArtistDetail -> state.artists.firstOrNull { it.id == detail.id }?.name.orEmpty()
            is LibraryDetail.GenreDetail -> state.genres.firstOrNull { it.id == detail.id }?.name.orEmpty()
        }
        _uiState.update {
            it.copy(
                detail = detail,
                detailTitle = title,
                detailSongs = songsForDetail(detail, it.songs),
                detailAlbums = if (detail is LibraryDetail.ArtistDetail) {
                    repository.albumsForArtist(detail.id)
                } else {
                    emptyList()
                },
            )
        }
    }

    private fun songsForDetail(detail: LibraryDetail?, songs: List<Song>): List<Song> =
        when (detail) {
            is LibraryDetail.AlbumDetail -> songs.filter { it.albumId == detail.id }
            is LibraryDetail.ArtistDetail -> songs.filter { it.artistId == detail.id }
            is LibraryDetail.GenreDetail -> songs.filter { it.genre.hashCode().toLong() == detail.id }
            null -> emptyList()
        }
}
