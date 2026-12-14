package com.techpalle.rythm.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private object PlayerColorCache {
    private val cache = object : LruCache<Long, PlayerColors>(64) {}
    fun get(songId: Long): PlayerColors? = cache.get(songId)
    fun put(songId: Long, colors: PlayerColors) {
        cache.put(songId, colors)
    }
}

fun defaultPlayerColors(colorScheme: ColorScheme): PlayerColors = defaultPlayerColors(
    primary = colorScheme.primary,
    surface = colorScheme.surface,
    onSurface = colorScheme.onSurface,
    onSurfaceVariant = colorScheme.onSurfaceVariant,
)

@Composable
fun rememberPlayerArtworkColors(
    songId: Long,
    artworkUri: String?,
    isDark: Boolean,
    colorScheme: ColorScheme,
): PlayerColors {
    val context = LocalContext.current
    val fallback = remember(colorScheme, isDark) { defaultPlayerColors(colorScheme) }
    var colors by remember(songId, artworkUri, isDark, colorScheme) {
        mutableStateOf(PlayerColorCache.get(songId) ?: fallback)
    }
    LaunchedEffect(songId, artworkUri, isDark) {
        val cached = PlayerColorCache.get(songId)
        if (cached != null) {
            colors = cached
            return@LaunchedEffect
        }
        if (artworkUri.isNullOrBlank()) {
            colors = fallback
            return@LaunchedEffect
        }
        val resolved = withContext(Dispatchers.Default) {
            extractArtworkColors(context, artworkUri, isDark, fallback)
        }
        PlayerColorCache.put(songId, resolved)
        colors = resolved
    }
    return colors
}

private suspend fun extractArtworkColors(
    context: Context,
    artworkUri: String,
    isDark: Boolean,
    fallback: PlayerColors,
): PlayerColors {
    return runCatching {
        val loader = ImageLoader(context)
        val request = ImageRequest.Builder(context)
            .data(artworkUri)
            .size(Size(128, 128))
            .allowHardware(false)
            .build()
        val result = loader.execute(request)
        val drawable = (result as? SuccessResult)?.drawable ?: return fallback
        val bitmap = drawable.toBitmapSafe(128) ?: return fallback
        val palette = Palette.from(bitmap).maximumColorCount(16).clearFilters().generate()
        resolvePlayerColors(palette.toPlayerPaletteSwatches(), isDark, fallback)
    }.getOrElse { fallback }
}

fun Palette.toPlayerPaletteSwatches(): PlayerPaletteSwatches = PlayerPaletteSwatches(
    vibrant = vibrantSwatch?.rgb,
    darkVibrant = darkVibrantSwatch?.rgb,
    lightVibrant = lightVibrantSwatch?.rgb,
    muted = mutedSwatch?.rgb,
    darkMuted = darkMutedSwatch?.rgb,
    lightMuted = lightMutedSwatch?.rgb,
    dominant = dominantSwatch?.rgb,
)

private fun android.graphics.drawable.Drawable.toBitmapSafe(maxSize: Int): Bitmap? = runCatching {
    val width = intrinsicWidth.takeIf { it > 0 } ?: maxSize
    val height = intrinsicHeight.takeIf { it > 0 } ?: maxSize
    val scale = min(1f, maxSize.toFloat() / max(width, height).toFloat())
    val w = max(1, (width * scale).toInt())
    val h = max(1, (height * scale).toInt())
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    setBounds(0, 0, w, h)
    draw(canvas)
    bitmap
}.getOrNull()
