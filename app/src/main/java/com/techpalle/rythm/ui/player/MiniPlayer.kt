package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.TrackWindow

/**
 * Bottom content inset contributed by the floating mini player, provided by
 * the host in `RythmNavHost`. Scrollable screens apply it via
 * `contentPadding` so the last item stays reachable; 0 when hidden.
 */
val LocalMiniPlayerInset = compositionLocalOf { 0.dp }

internal const val MINI_CARD_HEIGHT_DP = 60f
/** Tight, consistent gap between the mini card and the navigation bar. */
internal const val MINI_BOTTOM_MARGIN_DP = 4f
internal const val MINI_TOP_MARGIN_DP = 4f

/** Pure inset math: card height + vertical margins when visible, else 0. */
internal fun miniPlayerInsetDp(visible: Boolean, collapse: Float = 0f): Float {
    if (!visible) return 0f
    val fraction = collapse.coerceIn(0f, 1f)
    val height = MINI_CARD_HEIGHT_DP + (MINI_COLLAPSED_HEIGHT_DP - MINI_CARD_HEIGHT_DP) * fraction
    return height + MINI_BOTTOM_MARGIN_DP + MINI_TOP_MARGIN_DP
}

/**
 * Collapsed player content. The card surface and the artwork are drawn by [PlayerSheet] (the
 * artwork is one shared element for both states), so this only lays out the reserved artwork
 * slot, the swipeable title/artist and the transport buttons. [alpha] is read in the draw phase.
 */
@Composable
internal fun MiniPlayerContent(
    state: PlayerUiState,
    window: TrackWindow,
    onEvent: (PlayerEvent) -> Unit,
    alpha: () -> Float,
    cardHeightDp: Float = MINI_CARD_HEIGHT_DP,
    artSizeDp: Float = MINI_ART_SIZE_DP,
    artInsetDp: Float = MINI_ART_INSET_DP,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeightDp.dp)
            .graphicsLayer { this.alpha = alpha() }
            .padding(start = artInsetDp.dp, end = MINI_END_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The shared artwork is drawn over this slot by PlayerSheet.
        Spacer(Modifier.width((artSizeDp + MINI_ART_TO_TEXT_DP).dp))
        TrackSwipeWindow(
            window = window,
            onSwipeNext = { onEvent(PlayerEvent.Next) },
            onSwipePrevious = { onEvent(PlayerEvent.Previous) },
            modifier = Modifier.weight(1f),
        ) { entry, _ ->
            Column(Modifier.padding(end = 8.dp)) {
                Text(
                    text = entry.title,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                )
                Text(
                    text = entry.artist,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                )
            }
        }
        // Visible play/pause circle is slightly larger than the next icon, but both keep a
        // 48dp touch target so the mini player height and gestures stay unchanged.
        // Next is pulled closer (4dp spacer removed; hit areas touch, do not overlap) and
        // its icon is reduced 28dp -> 24dp (~14%) for visual balance.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { onEvent(PlayerEvent.TogglePlayPause) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(accentColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.pause else R.string.play,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(0.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { onEvent(PlayerEvent.Next) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                tint = iconColor,
                modifier = Modifier.size(24.dp).offset(x = (-4).dp),
            )
        }
    }
}

/**
 * 3 dp progress line overlaid on the sheet's bottom edge (no layout height change, draw-only so
 * it never intercepts touches). The fraction is animated from the shared position flow; a new
 * track snaps back to 0. [alpha] fades it out as the card starts expanding.
 */
@Composable
internal fun MiniProgressBar(
    positionMs: State<Long>,
    durationMs: Long,
    songId: Long,
    alpha: () -> Float,
    trackColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant,
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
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
            .graphicsLayer { this.alpha = alpha() }
            .drawBehind {
                drawRect(trackColor, size = size)
                val width = size.width * progress.value
                if (width > 0f) {
                    drawRect(accentColor, size = Size(width, size.height))
                }
            },
    )
}
