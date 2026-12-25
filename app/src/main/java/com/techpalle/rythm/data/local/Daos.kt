package com.techpalle.rythm.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorite ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT songId FROM favorite")
    fun observeSongIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite WHERE songId = :songId)")
    suspend fun isFavorite(songId: Long): Boolean

    @Upsert
    suspend fun upsert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorite WHERE songId = :songId")
    suspend fun remove(songId: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlist ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist WHERE id = :id")
    suspend fun getById(id: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlist: PlaylistEntity)

    @Query("SELECT * FROM playlist_item ORDER BY playlistId ASC, position ASC")
    fun observeAllItems(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_item WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observeItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_item WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun items(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT DISTINCT playlistId FROM playlist_item WHERE songId = :songId")
    suspend fun playlistIdsForSong(songId: Long): List<Long>

    @Query("SELECT id FROM playlist_item WHERE playlistId = :playlistId AND songId = :songId LIMIT 1")
    suspend fun itemIdInPlaylist(playlistId: Long, songId: Long): Long?

    @Insert
    suspend fun insertItems(items: List<PlaylistItemEntity>)

    @Update
    suspend fun updateItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_item WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)

    @Query("SELECT DISTINCT playlistId FROM playlist_item WHERE songId = :songId")
    suspend fun playlistIdsContaining(songId: Long): List<Long>

    @Query("DELETE FROM playlist_item WHERE songId = :songId")
    suspend fun deleteItemsBySong(songId: Long)

    @Query("DELETE FROM playlist_item WHERE playlistId = :playlistId")
    suspend fun clearItems(playlistId: Long)

    /** Replaces the playlist's items in one transaction, preserving order. */
    @Transaction
    suspend fun replaceItems(playlistId: Long, items: List<PlaylistItemEntity>) {
        clearItems(playlistId)
        if (items.isNotEmpty()) insertItems(items)
    }

    /** Reordering only touches positions, inside one transaction. */
    @Transaction
    suspend fun reorder(playlistId: Long, orderedItemIds: List<Long>) {
        val current = items(playlistId).associateBy { it.id }
        val updated = orderedItemIds.mapIndexedNotNull { position, itemId ->
            current[itemId]?.copy(position = position)
        }
        if (updated.isNotEmpty()) updateItems(updated)
    }
}
