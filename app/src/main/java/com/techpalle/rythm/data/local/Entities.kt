package com.techpalle.rythm.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "favorite", indices = [Index(value = ["song_id"])])
data class FavoriteEntity(
    /** Legacy key: the MediaStore `_ID` the row was originally saved with. */
    @PrimaryKey val songId: Long,
    val addedAt: Long,
    /**
     * Internal `song.id` added in DB v4. NULL until the background backfill
     * matches this legacy MediaStore id; the `songId` column stays untouched.
     */
    @ColumnInfo(name = "song_id") val songIdNew: Long? = null,
)

@Entity(tableName = "playlist")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val artworkUri: String? = null,
    val description: String = "",
)

@Entity(
    tableName = "playlist_item",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index(value = ["playlistId", "position"]), Index(value = ["song_id"])],
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    /** Legacy MediaStore `_ID` (or, before backfill, the only stored id). */
    val songId: Long,
    val position: Int,
    val addedAt: Long,
    val snapshotTitle: String,
    val snapshotArtist: String,
    val snapshotDurationMs: Long,
    val snapshotDisplayName: String,
    /** Internal `song.id` added in DB v4; NULL until backfilled. */
    @ColumnInfo(name = "song_id") val songIdNew: Long? = null,
)
