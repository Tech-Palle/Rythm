package com.techpalle.rythm.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.techpalle.rythm.R

/**
 * The one artwork image used across the app.
 *
 * Always shows a picture: when a song/album/artist has no artwork, or its stored URI fails to
 * load (stale MediaStore entry, removed file, etc.), the bundled [R.drawable.default_artwork]
 * is shown instead of an empty or grey box. Sizing and corner radius are owned by the caller's
 * [modifier], so every existing design slot keeps its own shape (mini thumbnail, rounded cover,
 * list row, header, etc.).
 */
@Composable
fun SongArtwork(
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    AsyncImage(
        model = artworkUri ?: R.drawable.default_artwork,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        placeholder = painterResource(R.drawable.default_artwork),
        error = painterResource(R.drawable.default_artwork),
        fallback = painterResource(R.drawable.default_artwork),
    )
}
