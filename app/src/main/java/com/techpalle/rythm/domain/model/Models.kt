package com.techpalle.rythm.domain.model

/**
 * Plain library models. These are intentionally independent of Android and Room so
 * the UI can be replaced without touching data or playback.
 */

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val genre: String,
    val durationMs: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val mimeType: String,
    val displayName: String,
    val artworkUri: String?,
    val bitrateKbps: Int = 0,
    val sizeBytes: Long = 0,
    val folder: String = "",
    /** MediaStore `_ID` used only to build playable content URIs. */
    val mediaStoreId: Long = id,
    /** MediaStore volume name (`external_primary` or a removable volume). */
    val volumeName: String = "external_primary",
) {
    val isAvailable: Boolean get() = id >= 0
}

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val songCount: Int,
    val artworkUri: String?,
)

data class Artist(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val artworkUri: String? = null,
)

data class Genre(
    val id: Long,
    val name: String,
    val songCount: Int,
)

/** A MediaStore audio folder, with the number of indexed songs in it. */
data class Folder(
    val path: String,
    val name: String,
    val songCount: Int,
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val songCount: Int,
        val totalDurationMs: Long,
        val artworkUri: String? = null,
        val description: String = "",
    )

data class PlaylistSong(
    val itemId: Long,
    val songId: Long,
    val position: Int,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val displayName: String,
    val available: Boolean,
)

object Unknown {
    const val ARTIST = "Unknown artist"
    const val ALBUM = "Unknown album"
    const val GENRE = "Unknown genre"
}
