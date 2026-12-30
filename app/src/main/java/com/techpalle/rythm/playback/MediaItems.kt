package com.techpalle.rythm.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.techpalle.rythm.domain.model.Song
import java.util.UUID

/** Metadata-extra key carrying the per-queue-entry unique id. */
internal const val QUEUE_UID_KEY = "rythm_uid"

/** Metadata-extra key carrying the track duration for the stats tracker. */
internal const val DURATION_MS_KEY = "rythm_duration_ms"

/**
 * Fallback artwork exposed to every MediaController (system notification, Android Auto,
 * Wear OS, widgets). Using the bundled default keeps those surfaces from showing a blank
 * icon when a track has no stored artwork.
 */
private val DEFAULT_ARTWORK_URI: Uri = Uri.Builder()
    .scheme("android.resource")
    .authority("com.techpalle.rythm")
    .appendPath("drawable")
    .appendPath("default_artwork")
    .build()

/**
 * Volume-aware content URI for a song's playable audio file.
 *
 * [Song.id] is the app's internal Room id (DB v4) and is NOT a MediaStore id;
 * playback, sharing and deletion must always address the file through
 * [Song.mediaStoreId] on [Song.volumeName]:
 * `content://media/<volume>/audio/media/<mediaStoreId>`.
 */
fun Song.contentUri(): Uri = Uri.Builder()
    .scheme("content")
    .authority("media")
    .appendPath(volumeName.ifBlank { "external" })
    .appendPath("audio")
    .appendPath("media")
    .appendPath(mediaStoreId.toString())
    .build()

fun Song.toMediaItem(uid: String = UUID.randomUUID().toString()): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse) ?: DEFAULT_ARTWORK_URI)
        .setExtras(
            Bundle().apply {
                putString(QUEUE_UID_KEY, uid)
                putLong(DURATION_MS_KEY, durationMs)
            },
        )
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(contentUri())
        .setMediaMetadata(metadata)
        .build()
}

/** Internal song id encoded in a MediaItem's mediaId, or null for non-Rythm items. */
internal fun MediaItem.trackerSongId(): Long? = mediaId.toLongOrNull()

/** Duration stored on the MediaItem by [toMediaItem], or 0 when absent. */
internal fun MediaItem.trackerDurationMs(): Long =
    mediaMetadata.extras?.getLong(DURATION_MS_KEY, 0L) ?: 0L
