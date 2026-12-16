@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.SimpleBitmapLoader
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executors

/**
 * Artwork loader for the media session. media3's default loader only understands file/http
 * URIs, so MediaStore `content://` artwork and our bundled `android.resource://` fallback
 * would otherwise leave the notification / Android Auto / Wear large icon blank.
 */
@OptIn(UnstableApi::class)
internal class RythmBitmapLoader(private val context: Context) : BitmapLoader {

    private val delegate = SimpleBitmapLoader(Executors.newCachedThreadPool())

    /** Decoded once; the fallback artwork is a small bundled drawable. */
    private val defaultArtwork: Bitmap? by lazy {
        val id = context.resources.getIdentifier(
            "default_artwork",
            "drawable",
            context.packageName,
        )
        if (id == 0) null else BitmapFactory.decodeResource(context.resources, id)
    }

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.isEmpty() || mimeType.startsWith("image/") || delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        delegate.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val bitmap = runCatching {
            when (uri.scheme) {
                ContentResolver.SCHEME_ANDROID_RESOURCE -> {
                    if (uri.lastPathSegment == "default_artwork") {
                        defaultArtwork
                    } else {
                        val id = uri.lastPathSegment?.toIntOrNull()
                        if (id != null) {
                            BitmapFactory.decodeResource(context.resources, id)
                        } else {
                            null
                        }
                    }
                }
                ContentResolver.SCHEME_CONTENT ->
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                else -> null
            }
        }.getOrNull()

        // Never hand media3 a failed future: a stale/inaccessible MediaStore artwork URI used
        // to fail notification construction on some devices. Always resolve to a picture.
        return Futures.immediateFuture(bitmap ?: defaultArtwork)
    }
}
