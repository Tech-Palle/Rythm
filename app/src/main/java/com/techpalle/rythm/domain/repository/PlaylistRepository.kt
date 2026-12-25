package com.techpalle.rythm.domain.repository

import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

data class AddSongsResult(val added: Int, val skipped: Int)

interface PlaylistRepository {
    val playlists: StateFlow<List<Playlist>>
    fun songs(playlistId: Long): StateFlow<List<PlaylistSong>>
    suspend fun playlistIdsContaining(songId: Long): Set<Long>
    suspend fun itemIdInPlaylist(playlistId: Long, songId: Long): Long?

    suspend fun create(name: String): Long
    suspend fun rename(id: Long, name: String)
    suspend fun updateDetails(id: Long, name: String, description: String)
    suspend fun setArtwork(id: Long, uri: String)
    suspend fun delete(id: Long)
    suspend fun undoLastDelete()

    suspend fun addSongs(playlistId: Long, songs: List<Song>): AddSongsResult
    suspend fun removeItem(playlistId: Long, itemId: Long)
    suspend fun removeSongEverywhere(songId: Long)
    suspend fun clear(playlistId: Long)
    suspend fun reorder(playlistId: Long, orderedItemIds: List<Long>)
    suspend fun replaceItems(playlistId: Long, items: List<PlaylistSong>)
}
