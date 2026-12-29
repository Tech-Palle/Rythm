package com.techpalle.rythm.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode as DomainRepeatMode
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.player.PlayerEvent
import com.techpalle.rythm.ui.player.PlayerSkin
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.ManropeFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled

/**
 * Full Now Playing for non-default skins (Vinyl / Classic / Cinema).
 * Uses real playback state/controls; Full Bleed remains the existing NowPlayingContent.
 */
@Composable
fun SkinnedNowPlayingContent(
    skinName: String,
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: (Long) -> Unit,
    onMoreOptions: (() -> Unit)? = null,
    onCollapse: () -> Unit,
) {
    val song = state.currentSong ?: return
    val skin = runCatching { PlayerSkin.valueOf(skinName) }.getOrDefault(PlayerSkin.FULL_BLEED)
    if (skin == PlayerSkin.FULL_BLEED) return

    val currentPosition by positionMs
    val duration = state.durationMs.coerceAtLeast(0L)
    val progress = if (duration > 0L) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Box(modifier = Modifier.fillMaxSize().background(CinemaTokens.Obsidian)) {
        when (skin) {
            PlayerSkin.CINEMA, PlayerSkin.VINYL -> {
                // Same Cinema backdrop for Vinyl; only the hero artwork differs.
                SongArtwork(
                    artworkUri = song.artworkUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(28.dp),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.10f), Color.Transparent, CinemaTokens.Obsidian.copy(alpha = 0.92f))
                        )
                    )
                )
            }
            PlayerSkin.CLASSIC -> {
                Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian))
            }
            PlayerSkin.FULL_BLEED -> Unit
            else -> Unit
        }

        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(onClick = onCollapse) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.skins_back), tint = CinemaTokens.Ivory)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("RYTHM · OFFLINE LIBRARY", color = CinemaTokens.Muted, fontFamily = SpaceMonoFamily, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(stringResource(skin.formatRes), color = CinemaTokens.Coral, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
                }
                CircleIconButton(onClick = { }) {
                    Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = CinemaTokens.Ivory)
                }
            }

            Spacer(Modifier.height(18.dp))

            when (skin) {
                PlayerSkin.VINYL -> {
                    // Same slot as Cinema artwork, but vinyl disc replaces the artwork.
                    Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
                        VinylNowPlayingHero(artworkUri = song.artworkUri, playing = state.isPlaying)
                    }
                }
                PlayerSkin.CINEMA -> Box(Modifier.size(280.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, CinemaTokens.GlassBorder, RoundedCornerShape(18.dp))) {
                    SongArtwork(song.artworkUri, contentDescription = song.title, modifier = Modifier.fillMaxSize())
                }
                PlayerSkin.CLASSIC -> Box(Modifier.size(280.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, CinemaTokens.DarkBorder, RoundedCornerShape(10.dp))) {
                    SongArtwork(song.artworkUri, contentDescription = song.title, modifier = Modifier.fillMaxSize())
                }
                PlayerSkin.FULL_BLEED -> Unit
                else -> Unit
            }

            Spacer(Modifier.height(20.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, color = CinemaTokens.Ivory, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = CinemaTokens.Muted, fontFamily = ManropeFamily, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(
                    imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavourite) CinemaTokens.Coral else CinemaTokens.Ivory,
                    modifier = Modifier.size(28.dp).clickable { onToggleFavourite(song.id) }
                )
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.overflow_menu), tint = CinemaTokens.Ivory, modifier = Modifier.size(28.dp).clickable { onMoreOptions?.invoke() })
            }

            Spacer(Modifier.height(18.dp))

            // Simple progress (display only).
            Box(Modifier.fillMaxWidth().height(4.dp).background(CinemaTokens.Muted.copy(alpha = 0.25f), RoundedCornerShape(2.dp))) {
                Box(Modifier.fillMaxWidth(progress).height(4.dp).background(CinemaTokens.Coral, RoundedCornerShape(2.dp)))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(currentPosition), color = CinemaTokens.Coral, fontFamily = SpaceMonoFamily, fontSize = 11.sp)
                Text(formatMs(duration), color = CinemaTokens.Muted, fontFamily = SpaceMonoFamily, fontSize = 11.sp)
            }

            Spacer(Modifier.height(18.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Shuffle, contentDescription = stringResource(R.string.shuffle), tint = if (state.shuffle) CinemaTokens.Coral else CinemaTokens.Muted, modifier = Modifier.size(22.dp).clickable { onEvent(PlayerEvent.ToggleShuffle) })
                CircleIconButton(onClick = { onEvent(PlayerEvent.Previous) }, size = 48.dp) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.previous), tint = CinemaTokens.Ivory)
                }
                Box(
                    modifier = Modifier.size(72.dp).background(CinemaTokens.Coral, CircleShape).clickable { onEvent(PlayerEvent.TogglePlayPause) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, tint = CinemaTokens.Obsidian, modifier = Modifier.size(34.dp))
                }
                CircleIconButton(onClick = { onEvent(PlayerEvent.Next) }, size = 48.dp) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.next), tint = CinemaTokens.Ivory)
                }
                Icon(Icons.Filled.Repeat, contentDescription = stringResource(R.string.repeat), tint = if (state.repeat != DomainRepeatMode.OFF) CinemaTokens.Coral else CinemaTokens.Muted, modifier = Modifier.size(22.dp).clickable { onEvent(PlayerEvent.CycleRepeat) })
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CinemaTokens.Slate.copy(alpha = 0.75f)).border(1.dp, CinemaTokens.DarkBorder, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = CinemaTokens.Coral, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                val nextIndex = state.playbackOrder.indexOf(state.currentIndex).let { if (it >= 0) it + 1 else -1 }
                val next = state.playbackOrder.getOrNull(nextIndex)?.let { state.queue.getOrNull(it) }
                Text(
                    text = if (next != null) "Up next · ${next.title}" else "Up next · —",
                    color = CinemaTokens.Ivory,
                    fontFamily = ManropeFamily,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CircleIconButton(onClick: () -> Unit, size: Dp = 40.dp, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(size).background(CinemaTokens.Slate.copy(alpha = 0.6f), CircleShape).border(1.dp, CinemaTokens.DarkBorder, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun VinylNowPlayingHero(artworkUri: String?, playing: Boolean) {
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "vinylHero")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), AnimRepeatMode.Restart),
        label = "vinylHeroRot",
    )
    val angle = if (playing && animationsEnabled) rotation else 0f
    Box(modifier = Modifier.size(280.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(272.dp).background(CinemaTokens.Graphite, CircleShape).border(1.dp, CinemaTokens.DarkBorder.copy(alpha = 0.4f), CircleShape))
        Box(
            modifier = Modifier.size(252.dp).graphicsLayer { rotationZ = angle }.clip(CircleShape).background(Color(0xFF111111)).border(1.dp, Color.Black, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            VinylGroovesStatic()
            Box(Modifier.size(96.dp).clip(CircleShape).border(2.dp, CinemaTokens.Coral.copy(alpha = 0.72f), CircleShape)) {
                SongArtwork(artworkUri, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            Box(Modifier.size(12.dp).background(CinemaTokens.Graphite, CircleShape).border(1.dp, CinemaTokens.DarkBorder, CircleShape))
        }
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 8.dp).size(width = 68.dp, height = 140.dp).graphicsLayer {
            rotationZ = if (playing) 16f else -4f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.6f, 0.15f)
        }) {
            TonearmStatic()
        }
    }
}

@Composable
private fun VinylGroovesStatic() {
    Canvas(Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2f
        drawCircle(color = Color(0xFF101010), radius = radius)
        var r = radius * 0.30f
        var i = 0
        while (r < radius * 0.985f) {
            val groove = when (i % 4) { 0 -> Color(0xFF1A1A1A); 1 -> Color(0xFF141414); 2 -> Color(0xFF202020); else -> Color(0xFF121212) }
            drawCircle(color = groove, radius = r, style = Stroke(width = 1.dp.toPx()))
            r += 3.dp.toPx(); i++
        }
        drawCircle(color = Color.White.copy(alpha = 0.06f), radius = radius * 0.295f, style = Stroke(width = 1.dp.toPx()))
        drawArc(color = Color.White.copy(alpha = 0.10f), startAngle = 28f, sweepAngle = 34f, useCenter = true, topLeft = Offset.Zero, size = size)
        drawArc(color = Color.White.copy(alpha = 0.08f), startAngle = 200f, sweepAngle = 36f, useCenter = true, topLeft = Offset.Zero, size = size)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), center = Offset(size.width * 0.32f, size.height * 0.28f), radius = radius * 0.55f),
            radius = radius * 0.55f,
            center = Offset(size.width * 0.32f, size.height * 0.28f),
        )
    }
}

@Composable
private fun TonearmStatic() {
    Canvas(Modifier.fillMaxSize()) {
        val sx = size.width / 64f; val sy = size.height / 128f
        val pivot = Offset(38f * sx, 20f * sy)
        drawCircle(color = Color(0xFF2A2A2A), radius = 13f * sx, center = pivot)
        drawCircle(color = Color(0xFF5E5852), radius = 13f * sx, center = pivot, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(color = CinemaTokens.Coral, radius = 5f * sx, center = pivot)
        drawLine(color = CinemaTokens.Muted, start = pivot, end = Offset(26f * sx, 88f * sy), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = CinemaTokens.Muted, start = Offset(26f * sx, 88f * sy), end = Offset(18f * sx, 104f * sy), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
        rotate(degrees = 24f, pivot = Offset(12f * sx, 100f * sy)) {
            drawRoundRect(color = CinemaTokens.Coral, topLeft = Offset(12f * sx, 100f * sy), size = Size(10f * sx, 16f * sy), cornerRadius = CornerRadius(2f * sx, 2f * sy))
            drawLine(color = Color(0xFFF5F1EB), start = Offset(17f * sx, 115f * sy), end = Offset(16f * sx, 122f * sy), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
