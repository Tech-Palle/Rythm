package com.techpalle.rythm.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.techpalle.rythm.domain.model.Song
import java.util.UUID

/** Metadata-extra key carrying the per-queue-entry unique id. */
internal const val QUEUE_UID_KEY = "rythm_uid"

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

internal fun Song.toMediaItem(uid: String = UUID.randomUUID().toString()): MediaItem {
    val sourceUri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        id,
    )
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse) ?: DEFAULT_ARTWORK_URI)
        .setExtras(Bundle().apply { putString(QUEUE_UID_KEY, uid) })
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(sourceUri)
        .setMediaMetadata(metadata)
        .build()
}
