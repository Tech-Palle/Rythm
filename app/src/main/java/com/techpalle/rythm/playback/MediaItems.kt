package com.techpalle.rythm.playback

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.techpalle.rythm.domain.model.Song

internal fun Song.toMediaItem(): MediaItem {
    val sourceUri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        id,
    )
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse))
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(sourceUri)
        .setMediaMetadata(metadata)
        .build()
}
