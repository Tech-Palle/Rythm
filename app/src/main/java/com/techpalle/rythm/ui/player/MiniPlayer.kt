package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.PlayerUiState

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = state.currentSong ?: return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.medium),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen),
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            AsyncImage(
                model = song.artworkUri,
                contentDescription = stringResource(R.string.album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    song.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = { onEvent(PlayerEvent.TogglePlayPause) }) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.pause else R.string.play,
                    ),
                )
            }
            IconButton(onClick = { onEvent(PlayerEvent.Next) }) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.next),
                )
            }
            }
        }
        MiniProgressBar(
            positionMs = positionMs,
            durationMs = state.durationMs,
            songId = song.id,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )
    }
}

/**
 * 3 dp progress line overlaid on the mini-player's bottom edge (no layout
 * height change, draw-only so it never intercepts touches). The fraction is
 * animated from the shared position flow; a new track snaps back to 0.
 */
@Composable
private fun MiniProgressBar(
    positionMs: State<Long>,
    durationMs: Long,
    songId: Long,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val progress = remember(songId) { Animatable(0f) }

    LaunchedEffect(songId, durationMs) {
        snapshotFlow { positionMs.value }.collect { pos ->
            val fraction = if (durationMs > 0) {
                (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            progress.animateTo(fraction, tween(durationMillis = 350, easing = LinearEasing))
        }
    }

    Box(
        modifier
            .height(3.dp)
            .drawBehind {
                drawRect(trackColor, size = size)
                val width = size.width * progress.value
                if (width > 0f) {
                    drawRect(accent, size = Size(width, size.height))
                }
            },
    )
}
