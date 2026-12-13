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

internal fun Song.toMediaItem(uid: String = UUID.randomUUID().toString()): MediaItem {
    val sourceUri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        id,
    )
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse))
        .setExtras(Bundle().apply { putString(QUEUE_UID_KEY, uid) })
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(sourceUri)
        .setMediaMetadata(metadata)
        .build()
}
