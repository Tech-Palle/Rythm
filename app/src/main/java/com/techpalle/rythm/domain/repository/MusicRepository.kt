package com.techpalle.rythm.domain.repository

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * The library is read live from MediaStore and held in memory. Room never stores songs.
 */
interface MusicRepository {
    val songs: StateFlow<List<Song>>
    val albums: StateFlow<List<Album>>
    val artists: StateFlow<List<Artist>>
    val genres: StateFlow<List<Genre>>
    val isLoading: StateFlow<Boolean>

    /** Debounced ContentObserver calls and the manual refresh action both use this. */
    suspend fun refresh()

    fun songsForAlbum(albumId: Long): List<Song>
    fun songsForArtist(artistId: Long): List<Song>
    fun songsForGenre(genreId: Long): List<Song>
    fun albumsForArtist(artistId: Long): List<Album>
    fun findSong(songId: Long): Song?
}
