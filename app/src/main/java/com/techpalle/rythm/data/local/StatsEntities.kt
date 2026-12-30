package com.techpalle.rythm.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** MediaStore `song.kind` values. */
object SongKind {
    const val MUSIC = 0
    const val PODCAST = 1
    const val AUDIOBOOK = 2
    const val OTHER = 3
}

/** `song.art_state` / artist / album art state values. */
object ArtState {
    const val UNKNOWN = 0
    const val HAS_ART = 1
    const val NO_ART = 2
}

/** `play_event.end_reason` values. */
object PlayEndReason {
    const val COMPLETED = "COMPLETED"
    const val SKIPPED = "SKIPPED"
    const val STOPPED = "STOPPED"
    const val REPLACED = "REPLACED"
    const val ERROR = "ERROR"
}

/** `play_event.source_type` values. */
object PlaySourceType {
    const val ALBUM = "ALBUM"
    const val ARTIST = "ARTIST"
    const val GENRE = "GENRE"
    const val FOLDER = "FOLDER"
    const val PLAYLIST = "PLAYLIST"
    const val SMART = "SMART"
    const val SONGS = "SONGS"
    const val SEARCH = "SEARCH"
    const val FAVOURITES = "FAVOURITES"
    const val HOME = "HOME"
    const val QUEUE = "QUEUE"
}

@Entity(
    tableName = "artist",
    indices = [Index(value = ["name_sort"], unique = true)],
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "name_sort") val nameSort: String,
    @ColumnInfo(name = "name_letter") val nameLetter: String,
    @ColumnInfo(name = "song_count") val songCount: Int = 0,
    @ColumnInfo(name = "album_count") val albumCount: Int = 0,
    @ColumnInfo(name = "art_state") val artState: Int = ArtState.UNKNOWN,
)

@Entity(
    tableName = "album",
    indices = [
        Index(value = ["title", "album_artist_id", "year"]),
        Index(value = ["media_store_album_id"]),
    ],
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "title_sort") val titleSort: String,
    @ColumnInfo(name = "title_letter") val titleLetter: String,
    @ColumnInfo(name = "album_artist_id") val albumArtistId: Long? = null,
    val year: Int? = null,
    @ColumnInfo(name = "song_count") val songCount: Int = 0,
    @ColumnInfo(name = "total_duration_ms") val totalDurationMs: Long = 0L,
    @ColumnInfo(name = "art_state") val artState: Int = ArtState.UNKNOWN,
    @ColumnInfo(name = "media_store_album_id") val mediaStoreAlbumId: Long? = null,
)

@Entity(
    tableName = "folder",
    indices = [Index(value = ["relative_path"], unique = true)],
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    val name: String,
    @ColumnInfo(name = "song_count") val songCount: Int = 0,
    val excluded: Boolean = false,
)

@Entity(
    tableName = "genre",
    indices = [Index(value = ["name_sort"], unique = true)],
)
data class GenreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "name_sort") val nameSort: String,
)

@Entity(
    tableName = "song",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
        ),
        ForeignKey(
            entity = ArtistEntity::class,
            parentColumns = ["id"],
            childColumns = ["artist_id"],
        ),
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
        ),
    ],
    indices = [
        Index(value = ["volume_name", "media_store_id"], unique = true),
        Index(value = ["stable_key"]),
        Index(value = ["is_visible", "title_sort"]),
        Index(value = ["is_visible", "artist_name", "album_title", "disc_no", "track_no"]),
        Index(value = ["album_id", "disc_no", "track_no"]),
        Index(value = ["artist_id"]),
        Index(value = ["folder_id"]),
        Index(value = ["is_visible", "date_added"]),
        Index(value = ["is_visible", "title_letter", "title_sort"]),
    ],
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "media_store_id") val mediaStoreId: Long,
    @ColumnInfo(name = "volume_name") val volumeName: String,
    @ColumnInfo(name = "stable_key") val stableKey: String,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "folder_id") val folderId: Long,
    val title: String,
    @ColumnInfo(name = "title_sort") val titleSort: String,
    @ColumnInfo(name = "title_letter") val titleLetter: String,
    @ColumnInfo(name = "artist_id") val artistId: Long,
    @ColumnInfo(name = "album_id") val albumId: Long,
    @ColumnInfo(name = "album_artist_id") val albumArtistId: Long? = null,
    @ColumnInfo(name = "artist_name") val artistName: String,
    @ColumnInfo(name = "album_title") val albumTitle: String,
    @ColumnInfo(name = "track_no") val trackNo: Int = 0,
    @ColumnInfo(name = "disc_no") val discNo: Int = 1,
    val year: Int? = null,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "bitrate_kbps") val bitrateKbps: Int? = null,
    @ColumnInfo(name = "sample_rate_hz") val sampleRateHz: Int? = null,
    @ColumnInfo(name = "bit_depth") val bitDepth: Int? = null,
    @ColumnInfo(name = "tech_scanned") val techScanned: Boolean = false,
    val kind: Int = SongKind.MUSIC,
    @ColumnInfo(name = "date_added") val dateAdded: Long,
    @ColumnInfo(name = "date_modified") val dateModified: Long? = null,
    @ColumnInfo(name = "first_seen_at") val firstSeenAt: Long,
    @ColumnInfo(name = "art_state") val artState: Int = ArtState.UNKNOWN,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean = true,
    @ColumnInfo(name = "missing_since") val missingSince: Long? = null,
    @ColumnInfo(name = "is_hidden") val isHidden: Boolean = false,
    @ColumnInfo(name = "is_visible") val isVisible: Boolean = true,
)

@Entity(
    tableName = "song_genre",
    primaryKeys = ["song_id", "genre_id"],
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = GenreEntity::class,
            parentColumns = ["id"],
            childColumns = ["genre_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["genre_id"])],
)
data class SongGenreEntity(
    @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "genre_id") val genreId: Long,
)

@Entity(
    tableName = "song_stats",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["play_count"]),
        Index(value = ["last_played_at"]),
        Index(value = ["skip_count"]),
        Index(value = ["rating"]),
    ],
)
data class SongStatsEntity(
    @PrimaryKey @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "play_count") val playCount: Int = 0,
    @ColumnInfo(name = "skip_count") val skipCount: Int = 0,
    @ColumnInfo(name = "total_listened_ms") val totalListenedMs: Long = 0L,
    @ColumnInfo(name = "first_played_at") val firstPlayedAt: Long? = null,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long? = null,
    @ColumnInfo(name = "last_skipped_at") val lastSkippedAt: Long? = null,
    val rating: Int? = null,
    @ColumnInfo(name = "liked_at") val likedAt: Long? = null,
    @ColumnInfo(name = "resume_position_ms") val resumePositionMs: Long? = null,
    @ColumnInfo(name = "resume_updated_at") val resumeUpdatedAt: Long? = null,
)

@Entity(
    tableName = "play_event",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["song_id", "started_at"]),
        Index(value = ["started_at"]),
        Index(value = ["counted", "day", "song_id"]),
    ],
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long = 0L,
    @ColumnInfo(name = "song_duration_ms") val songDurationMs: Long,
    val counted: Boolean = false,
    @ColumnInfo(name = "end_reason") val endReason: String? = null,
    @ColumnInfo(name = "source_type") val sourceType: String? = null,
    @ColumnInfo(name = "source_id") val sourceId: Long? = null,
    @ColumnInfo(name = "output_category") val outputCategory: String? = null,
    val day: Int,
    val hour: Int,
    val finalized: Boolean = false,
)

@Entity(
    tableName = "daily_stats",
    primaryKeys = ["day", "song_id"],
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["song_id"])],
)
data class DailyStatsEntity(
    val day: Int,
    @ColumnInfo(name = "song_id") val songId: Long,
    val plays: Int = 0,
    val skips: Int = 0,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long = 0L,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val key: String,
    val value: String,
)
