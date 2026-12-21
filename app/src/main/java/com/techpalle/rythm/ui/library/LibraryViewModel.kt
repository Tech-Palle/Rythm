package com.techpalle.rythm.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Folder
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.data.SortPreferences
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
    data class FolderDetail(val path: String) : LibraryDetail
}

data class LibraryUiState(
    val permissionGranted: Boolean = false,
    val isLoading: Boolean = false,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tab: Int = 0,
    val detail: LibraryDetail? = null,
    val detailTitle: String = "",
    val detailSongs: List<Song> = emptyList(),
    val detailAlbums: List<Album> = emptyList(),
    val sortChoices: Map<LibraryTab, SortChoice> =
        LibraryTab.entries.associateWith { SortChoice.defaultFor(it) },
    val albumViewMode: LibraryViewMode = LibraryViewMode.GRID,
)

sealed interface LibraryEvent {
    data object Refresh : LibraryEvent
    data class SelectTab(val tab: Int) : LibraryEvent
    data class OpenAlbum(val id: Long) : LibraryEvent
    data class OpenArtist(val id: Long) : LibraryEvent
    data class OpenGenre(val id: Long) : LibraryEvent
        data class OpenFolder(val path: String) : LibraryEvent
        data object Back : LibraryEvent
    data object ToggleAlbumView : LibraryEvent
    data class PermissionResult(val granted: Boolean) : LibraryEvent
    data class SortKeySelected(val tab: LibraryTab, val key: String) : LibraryEvent
    data class SortDirectionSelected(val tab: LibraryTab, val ascending: Boolean) : LibraryEvent
    /** One-shot commit of a staged sort choice: re-sorts once and persists once. */
    data class SortApplied(val tab: LibraryTab, val choice: SortChoice) : LibraryEvent
}

class LibraryViewModel(
    private val repository: MusicRepository,
    private val sortPreferences: SortPreferences,
    private val hasPermission: () -> Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(permissionGranted = hasPermission()))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
            viewModelScope.launch { repository.isLoading.collect { loading -> _uiState.update { it.copy(isLoading = loading) } } }
            viewModelScope.launch {
                repository.songs.collect { songs ->
                    _uiState.update { state ->
                        applySorts(
                            state.copy(
                                songs = songs,
                                folders = LibrarySort.FolderLogic.fromSongs(songs),
                                detailSongs = songsForDetail(state.detail, songs),
                            ),
                        )
                    }
                }
            }
            viewModelScope.launch {
                repository.albums.collect { albums ->
                _uiState.update { state ->
                    applySorts(
                        state.copy(
                            albums = albums,
                            detailAlbums = if (state.detail is LibraryDetail.ArtistDetail) {
                                repository.albumsForArtist(state.detail.id)
                            } else {
                                state.detailAlbums
                            },
                        ),
                    )
                }
            }
        }
        viewModelScope.launch { repository.artists.collect { artists -> _uiState.update { applySorts(it.copy(artists = artists)) } } }
        viewModelScope.launch { repository.genres.collect { genres -> _uiState.update { applySorts(it.copy(genres = genres)) } } }
        viewModelScope.launch {
            sortPreferences.observe().collect { choices ->
                _uiState.update { applySorts(it.copy(sortChoices = choices)) }
            }
        }
        viewModelScope.launch {
            sortPreferences.observeAlbumView().collect { mode ->
                _uiState.update { it.copy(albumViewMode = mode) }
            }
        }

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
                        is LibraryEvent.OpenFolder -> openDetail(LibraryDetail.FolderDetail(event.path))
                        LibraryEvent.Back -> _uiState.update {
                it.copy(detail = null, detailTitle = "", detailSongs = emptyList(), detailAlbums = emptyList())
            }
            is LibraryEvent.PermissionResult -> {
                _uiState.update { it.copy(permissionGranted = event.granted) }
                if (event.granted) viewModelScope.launch { repository.refresh() }
            }

            is LibraryEvent.SortKeySelected ->
                updateSort(event.tab) { it.copy(key = event.key) }
            is LibraryEvent.SortDirectionSelected ->
                updateSort(event.tab) { it.copy(ascending = event.ascending) }
            is LibraryEvent.SortApplied -> {
                _uiState.update { state ->
                    applySorts(state.copy(sortChoices = state.sortChoices + (event.tab to event.choice)))
                }
                viewModelScope.launch { sortPreferences.save(event.tab, event.choice) }
            }
            LibraryEvent.ToggleAlbumView -> {
                val mode = if (_uiState.value.albumViewMode == LibraryViewMode.GRID) {
                    LibraryViewMode.LIST
                } else {
                    LibraryViewMode.GRID
                }
                _uiState.update { it.copy(albumViewMode = mode) }
                viewModelScope.launch { sortPreferences.saveAlbumView(mode) }
            }
        }
    }

    private fun updateSort(tab: LibraryTab, transform: (SortChoice) -> SortChoice) {
        val choice = transform(_uiState.value.sortChoices.getValue(tab))
        _uiState.update { state ->
            applySorts(state.copy(sortChoices = state.sortChoices + (tab to choice)))
        }
        viewModelScope.launch { sortPreferences.save(tab, choice) }
    }

    /** Re-sorts every tab list from the raw lists held in [state]. */
    private fun applySorts(state: LibraryUiState): LibraryUiState {
        val choices = state.sortChoices
        val songs = LibrarySort.sortSongs(state.songs, choices.getValue(LibraryTab.SONGS))
        return state.copy(
            songs = songs,
            albums = LibrarySort.sortAlbums(state.albums, songs, choices.getValue(LibraryTab.ALBUMS)),
            artists = LibrarySort.sortArtists(state.artists, choices.getValue(LibraryTab.ARTISTS)),
                        genres = LibrarySort.sortGenres(state.genres, choices.getValue(LibraryTab.GENRES)),
                        folders = LibrarySort.FolderLogic.sort(state.folders, choices.getValue(LibraryTab.FOLDERS)),
                    )
    }

    private fun openDetail(detail: LibraryDetail) {
        val state = _uiState.value
        val title = when (detail) {
            is LibraryDetail.AlbumDetail -> state.albums.firstOrNull { it.id == detail.id }?.title.orEmpty()
            is LibraryDetail.ArtistDetail -> state.artists.firstOrNull { it.id == detail.id }?.name.orEmpty()
            is LibraryDetail.GenreDetail -> state.genres.firstOrNull { it.id == detail.id }?.name.orEmpty()
                        is LibraryDetail.FolderDetail ->
                            state.folders.firstOrNull { it.path == detail.path }?.name ?: detail.path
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
                        is LibraryDetail.FolderDetail -> songs.filter { it.folder == detail.path }
                        null -> emptyList()
        }
}
