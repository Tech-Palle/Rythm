package com.techpalle.rythm.data

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.techpalle.rythm.R
import com.techpalle.rythm.data.local.SongKind
import java.io.File

/** One row read from MediaStore, before it is mirrored into Room. */
data class ScannedTrack(
    val mediaStoreId: Long,
    val volumeName: String,
    val title: String,
    val artist: String,
    val mediaStoreArtistId: Long,
    val album: String,
    val mediaStoreAlbumId: Long,
    val genre: String,
    val durationMs: Long,
    val trackNo: Int,
    val discNo: Int,
    val year: Int?,
    val dateAdded: Long, // seconds
    val dateModified: Long?, // seconds
    val mimeType: String,
    val displayName: String,
    val bitrateKbps: Int?,
    val sizeBytes: Long,
    val relativePath: String,
    val kind: Int,
)

/**
 * Reads the current audio rows from MediaStore. Pure MediaStore access: no
 * filtering by duration/call-recording happens here; visibility lives in Room.
 */
class MediaStoreScanner(private val context: Context) {

    private val unknownSong: String = context.getString(R.string.unknown_song)
    private val unknownArtist: String = context.getString(R.string.unknown_artist)
    private val unknownAlbum: String = context.getString(R.string.unknown_album)
    private val unknownGenre: String = context.getString(R.string.unknown_genre)

    fun scan(): List<ScannedTrack> {
        val resolver = context.contentResolver
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ARTIST_ID)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.BITRATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.MediaColumns.VOLUME_NAME)
            } else {
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.IS_PODCAST)
                add(MediaStore.Audio.Media.IS_AUDIOBOOK)
            }
        }.toTypedArray()

        val selection = buildList {
            add("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            add("${MediaStore.Audio.Media.IS_RINGTONE} = 0")
            add("${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
            add("${MediaStore.Audio.Media.IS_ALARM} = 0")
        }.joinToString(" AND ")

        val legacyGenres = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            queryLegacyGenreMembers(resolver)
        } else {
            emptyMap()
        }

        val result = mutableListOf<ScannedTrack>()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            val folderCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            }
            val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
            } else {
                -1
            }
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else {
                -1
            }
            val podcastCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.IS_PODCAST)
            } else {
                -1
            }
            val audiobookCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.IS_AUDIOBOOK)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol).orEmpty()
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.').ifBlank { unknownSong }
                val genre = when {
                    genreCol >= 0 -> cursor.getString(genreCol)?.takeIf { it.isNotBlank() }
                    else -> legacyGenres[id]
                } ?: unknownGenre
                val volume = if (volumeCol >= 0) {
                    cursor.getString(volumeCol)?.takeIf { it.isNotBlank() } ?: "external_primary"
                } else {
                    "external_primary"
                }
                val kind = when {
                    podcastCol >= 0 && cursor.getInt(podcastCol) != 0 -> SongKind.PODCAST
                    audiobookCol >= 0 && cursor.getInt(audiobookCol) != 0 -> SongKind.AUDIOBOOK
                    else -> SongKind.MUSIC
                }
                @Suppress("DEPRECATION")
                val rawTrack = cursor.getInt(trackCol)
                val discNo = if (rawTrack > 1000) rawTrack / 1000 else 1
                val trackNo = if (rawTrack > 1000) rawTrack % 1000 else rawTrack
                val year = cursor.getInt(yearCol).takeIf { it > 0 }
                val bitrate = if (bitrateCol >= 0) {
                    cursor.getLong(bitrateCol).takeIf { it > 0 }?.let { (it / 1000).toInt() }
                } else {
                    null
                }
                val dateModified = cursor.getLong(modifiedCol).takeIf { it > 0 }

                result.add(
                    ScannedTrack(
                        mediaStoreId = id,
                        volumeName = volume,
                        title = title,
                        artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() } ?: unknownArtist,
                        mediaStoreArtistId = cursor.getLong(artistIdCol),
                        album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: unknownAlbum,
                        mediaStoreAlbumId = cursor.getLong(albumIdCol),
                        genre = genre,
                        durationMs = cursor.getLong(durationCol),
                        trackNo = trackNo,
                        discNo = discNo,
                        year = year,
                        dateAdded = cursor.getLong(addedCol),
                        dateModified = dateModified,
                        mimeType = cursor.getString(mimeCol).orEmpty(),
                        displayName = displayName,
                        bitrateKbps = bitrate,
                        sizeBytes = cursor.getLong(sizeCol),
                        relativePath = folderPath(cursor, folderCol),
                        kind = kind,
                    ),
                )
            }
        }
        return result
    }

    /** Below API 30 there is no GENRE column, so join Genres -> Members manually. */
    private fun queryLegacyGenreMembers(resolver: ContentResolver): Map<Long, String> {
        val members = HashMap<Long, String>()
        resolver.query(
            MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
            null,
            null,
            null,
        )?.use { genres ->
            val idCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
            val nameCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
            while (genres.moveToNext()) {
                val genreId = genres.getLong(idCol)
                val name = genres.getString(nameCol) ?: continue
                val uri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                resolver.query(uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { songs ->
                    val songCol = songs.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    while (songs.moveToNext()) members[songs.getLong(songCol)] = name
                }
            }
        }
        return members
    }

    /**
     * RELATIVE_PATH (API 29+) already is the folder, e.g. "Music/Downloads/".
     * Below that, derive the parent folder from the absolute DATA path.
     */
    private fun folderPath(cursor: Cursor, folderCol: Int): String {
        if (folderCol < 0) return ""
        val raw = cursor.getString(folderCol).orEmpty()
        if (raw.isEmpty()) return ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            raw.trimEnd('/')
        } else {
            File(raw).parent?.trimEnd('/').orEmpty()
        }
    }

    companion object {
        fun artworkUri(mediaStoreAlbumId: Long?): String? {
            if (mediaStoreAlbumId == null || mediaStoreAlbumId <= 0) return null
            return runCatching {
                android.content.ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    mediaStoreAlbumId,
                ).toString()
            }.getOrNull()
        }
    }
}
