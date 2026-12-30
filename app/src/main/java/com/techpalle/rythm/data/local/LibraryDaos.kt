package com.techpalle.rythm.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One visible song row joined with the folder path, album art id and genre names. */
data class VisibleSongRow(
    @Embedded val song: SongEntity,
    val folderPath: String,
    val albumMediaStoreId: Long?,
    val genres: String?,
)

@Dao
interface LibraryDao {
    @Query(
        "SELECT s.*, f.relative_path AS folderPath, a.media_store_album_id AS albumMediaStoreId, " +
            "(SELECT GROUP_CONCAT(g.name, ';') FROM song_genre sg " +
            " JOIN genre g ON g.id = sg.genre_id WHERE sg.song_id = s.id) AS genres " +
            "FROM song s " +
            "JOIN folder f ON f.id = s.folder_id " +
            "JOIN album a ON a.id = s.album_id " +
            "WHERE s.is_visible = 1 AND s.is_available = 1 " +
            "ORDER BY s.title_sort ASC, s.id ASC",
    )
    fun observeVisibleSongs(): Flow<List<VisibleSongRow>>

    @Query("SELECT * FROM song ORDER BY id ASC")
    suspend fun allSongs(): List<SongEntity>

    @Query("SELECT * FROM artist")
    suspend fun allArtists(): List<ArtistEntity>

    @Query("SELECT * FROM album")
    suspend fun allAlbums(): List<AlbumEntity>

    @Query("SELECT * FROM folder")
    suspend fun allFolders(): List<FolderEntity>

    @Query("SELECT * FROM genre")
    suspend fun allGenres(): List<GenreEntity>

    @Query("SELECT * FROM song_genre")
    suspend fun allSongGenres(): List<SongGenreEntity>

    @Query("SELECT * FROM artist WHERE name_sort = :nameSort LIMIT 1")
    suspend fun artistByNameSort(nameSort: String): ArtistEntity?

    @Query("SELECT * FROM genre WHERE name_sort = :nameSort LIMIT 1")
    suspend fun genreByNameSort(nameSort: String): GenreEntity?

    @Query("SELECT * FROM folder WHERE relative_path = :path LIMIT 1")
    suspend fun folderByPath(path: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolders(folders: List<FolderEntity>): List<Long>

    @Update
    suspend fun updateFolders(folders: List<FolderEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArtist(artist: ArtistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArtists(artists: List<ArtistEntity>): List<Long>

    @Update
    suspend fun updateArtists(artists: List<ArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbums(albums: List<AlbumEntity>): List<Long>

    @Update
    suspend fun updateAlbums(albums: List<AlbumEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGenre(genre: GenreEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGenres(genres: List<GenreEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongGenres(rows: List<SongGenreEntity>)

    @Query("DELETE FROM song_genre WHERE song_id IN (:songIds)")
    suspend fun deleteSongGenresFor(songIds: List<Long>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSong(song: SongEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSongs(songs: List<SongEntity>): List<Long>

    @Update
    suspend fun updateSongs(songs: List<SongEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongStats(stats: List<SongStatsEntity>)

    // --- Legacy id backfill (DB v4). Old columns stay untouched. ---

    @Query(
        "UPDATE favorite SET song_id = " +
            "(SELECT s.id FROM song s WHERE s.media_store_id = favorite.songId ORDER BY s.id LIMIT 1) " +
            "WHERE song_id IS NULL AND " +
            "(SELECT COUNT(*) FROM song s WHERE s.media_store_id = favorite.songId) = 1",
    )
    suspend fun backfillFavorites(): Int

    @Query(
        "UPDATE playlist_item SET song_id = " +
            "(SELECT s.id FROM song s WHERE s.media_store_id = playlist_item.songId ORDER BY s.id LIMIT 1) " +
            "WHERE song_id IS NULL AND " +
            "(SELECT COUNT(*) FROM song s WHERE s.media_store_id = playlist_item.songId) = 1",
    )
    suspend fun backfillPlaylistItems(): Int

    /** Second pass: playlist snapshots whose MediaStore id no longer exists. */
    @Query(
        "UPDATE playlist_item SET song_id = " +
            "(SELECT s.id FROM song s WHERE s.display_name = playlist_item.snapshotDisplayName LIMIT 1) " +
            "WHERE song_id IS NULL AND " +
            "(SELECT COUNT(*) FROM song s WHERE s.display_name = playlist_item.snapshotDisplayName) = 1",
    )
    suspend fun backfillPlaylistItemsByDisplayName(): Int

    // A legacy row counts as unmatched when it could not be backfilled: no
    // current song carries that MediaStore id, or several do (ambiguous).
    @Query(
        "SELECT COUNT(*) FROM favorite WHERE song_id IS NULL AND " +
            "(SELECT COUNT(*) FROM song s WHERE s.media_store_id = favorite.songId) != 1",
    )
    suspend fun unmatchedFavorites(): Int

    @Query(
        "SELECT COUNT(*) FROM playlist_item WHERE song_id IS NULL AND " +
            "(SELECT COUNT(*) FROM song s WHERE s.media_store_id = playlist_item.songId) != 1",
    )
    suspend fun unmatchedPlaylistItems(): Int
}

@Dao
interface StatsDao {
    @Query("SELECT * FROM song_stats")
    fun observeAllStats(): Flow<List<SongStatsEntity>>

    @Query("SELECT * FROM song_stats WHERE song_id = :songId LIMIT 1")
    suspend fun statsFor(songId: Long): SongStatsEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongStats(stats: List<SongStatsEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: PlayEventEntity): Long

    @Query("SELECT * FROM play_event WHERE finalized = 0 ORDER BY id ASC")
    suspend fun openEvents(): List<PlayEventEntity>

    @Query("SELECT * FROM play_event ORDER BY started_at DESC LIMIT :limit")
    suspend fun recentEvents(limit: Int): List<PlayEventEntity>

    @Query("UPDATE play_event SET listened_ms = :listenedMs WHERE id = :eventId AND finalized = 0")
    suspend fun updateListened(eventId: Long, listenedMs: Long): Int

    /** Atomically flips counted 0 -> 1; returns 1 only for the single call that flipped it. */
    @Query(
        "UPDATE play_event SET counted = 1, listened_ms = :listenedMs " +
            "WHERE id = :eventId AND counted = 0 AND finalized = 0",
    )
    suspend fun markCounted(eventId: Long, listenedMs: Long): Int

    @Query(
        "UPDATE play_event SET finalized = 1, end_reason = :reason, listened_ms = :listenedMs " +
            "WHERE id = :eventId AND finalized = 0",
    )
    suspend fun finalizeEvent(eventId: Long, reason: String, listenedMs: Long): Int

    @Query("UPDATE song_stats SET total_listened_ms = total_listened_ms + :deltaMs WHERE song_id = :songId")
    suspend fun addListened(songId: Long, deltaMs: Long): Int

    @Query(
        "UPDATE song_stats SET play_count = play_count + 1, last_played_at = :atMs, " +
            "first_played_at = COALESCE(first_played_at, :atMs) WHERE song_id = :songId",
    )
    suspend fun recordCountedPlay(songId: Long, atMs: Long): Int

    @Query(
        "UPDATE song_stats SET skip_count = skip_count + 1, last_skipped_at = :atMs " +
            "WHERE song_id = :songId",
    )
    suspend fun recordSkip(songId: Long, atMs: Long): Int

    @Query(
        "UPDATE daily_stats SET plays = plays + :plays, skips = skips + :skips, " +
            "listened_ms = listened_ms + :listenedMs WHERE day = :day AND song_id = :songId",
    )
    suspend fun bumpDaily(day: Int, songId: Long, plays: Int, skips: Int, listenedMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDaily(row: DailyStatsEntity)

    @Query("DELETE FROM play_event")
    suspend fun clearEvents()

    @Query("DELETE FROM daily_stats")
    suspend fun clearDailyStats()

    @Query(
        "UPDATE song_stats SET play_count = 0, skip_count = 0, total_listened_ms = 0, " +
            "first_played_at = NULL, last_played_at = NULL, last_skipped_at = NULL",
    )
    suspend fun resetAllStats()
}

@Dao
interface SyncStateDao {
    @Query("SELECT value FROM sync_state WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: SyncStateEntity)

    @Query("SELECT * FROM sync_state")
    suspend fun getAll(): List<SyncStateEntity>
}
