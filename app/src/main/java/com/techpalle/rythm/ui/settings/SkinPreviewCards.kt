package com.techpalle.rythm.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.player.VinylDiscSwapLogic
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The four skins shown in the Settings -> Now Playing style preview deck, in HTML order. */
enum class PlayerSkin(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    @StringRes val formatRes: Int,
    val isDefault: Boolean = false,
) {
    VINYL(R.string.skin_vinyl_title, R.string.skin_vinyl_desc, R.string.skin_format_vinyl),
    CLASSIC(R.string.skin_classic_title, R.string.skin_classic_desc, R.string.skin_format_lossless),
    FULL_BLEED(R.string.skin_full_bleed_title, R.string.skin_full_bleed_desc, R.string.skin_format_lossless, isDefault = true),
    CINEMA(R.string.skin_cinema_title, R.string.skin_cinema_desc, R.string.skin_format_cinema),
}

/** Default preview page is the currently shipped skin (Full Bleed, 03 / 04 in the reference). */
val DEFAULT_SKIN_INDEX = PlayerSkin.entries.indexOf(PlayerSkin.FULL_BLEED)

private val MINI_WAVE_HEIGHTS = listOf(
    0.28f, 0.44f, 0.62f, 0.40f, 0.76f, 0.92f, 0.52f, 0.70f, 0.96f, 0.78f,
    0.48f, 0.64f, 0.86f, 0.98f, 0.68f, 0.46f, 0.74f, 0.88f, 0.56f, 0.42f,
    0.78f, 0.92f, 0.60f, 0.44f, 0.72f,
)
private const val STATIC_WAVE_RATIO = 0.46f

/**
 * One skin preview card. All controls inside are decorative; only the top-circle play/pause in
 * the screen header and the Vinyl turntable's disc-swipe gesture are interactive.
 *
 * Animations run only for the active (settled) page.
 */
@Composable
fun PlayerSkinCard(
    skin: PlayerSkin,
    song: Song?,
    playing: Boolean,
    active: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    upNextTitle: String?,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val artworkUri = song?.artworkUri
    val title = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.skin_no_track)
    val subtitle = when {
        song == null -> stringResource(R.string.skin_offline_library)
        song.artist.isNotBlank() && song.album.isNotBlank() -> "${song.artist} · ${song.album}"
        song.artist.isNotBlank() -> song.artist
        song.album.isNotBlank() -> song.album
        else -> stringResource(R.string.skin_offline_library)
    }
    val effectivePlaying = active && playing
    val accent = CinemaTokens.Coral

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(CinemaTokens.Obsidian)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) accent else CinemaTokens.DarkBorder,
                shape = RoundedCornerShape(24.dp),
            ),
    ) {
        // Backdrops: Full Bleed blurs the artwork; Cinema covers the background with the artwork
        // progressively masked into the dark wash. Classic has NO blur, Vinyl has no backdrop art.
        when (skin) {
            PlayerSkin.FULL_BLEED -> FullBleedBackdrop(artworkUri)
            PlayerSkin.CINEMA -> CinemaCoveredBackdrop(artworkUri)
            PlayerSkin.CLASSIC,
            PlayerSkin.VINYL -> Unit
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SkinMiniTopBar(skin = skin, frosted = skin != PlayerSkin.VINYL)

            when (skin) {
                PlayerSkin.VINYL -> VinylTurntable(
                    artworkUri = artworkUri,
                    playing = effectivePlaying,
                    active = active,
                    animationsEnabled = animationsEnabled,
                )
                PlayerSkin.CLASSIC -> SkinSquareCover(
                    artworkUri = artworkUri,
                    corner = 10.dp,
                    borderColor = CinemaTokens.GlassBorder,
                    framed = false,
                )
                PlayerSkin.FULL_BLEED -> SkinSquareCover(
                    artworkUri = artworkUri,
                    corner = 10.dp,
                    borderColor = CinemaTokens.GlassBorder,
                    framed = false,
                )
                PlayerSkin.CINEMA -> Spacer(Modifier.height(172.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = CinemaTokens.Ivory,
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            color = CinemaTokens.Muted,
                            fontFamily = OutfitFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DecorativeIconChip(
                            icon = Icons.Filled.Favorite,
                            tint = accent,
                            frosted = skin != PlayerSkin.VINYL,
                        )
                        if (skin != PlayerSkin.CLASSIC) {
                            DecorativeIconChip(
                                icon = Icons.Filled.MoreVert,
                                tint = CinemaTokens.Ivory,
                                frosted = skin == PlayerSkin.FULL_BLEED || skin == PlayerSkin.CINEMA,
                            )
                        }
                    }
                }

                MiniWaveform(
                    active = active,
                    progress = progress,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    playedColor = accent,
                    unplayedColor = CinemaTokens.Muted.copy(alpha = 0.5f),
                    animationsEnabled = animationsEnabled,
                )

                DecorativeTransportRow(skin = skin, playing = effectivePlaying)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            CinemaTokens.SlateHigh.copy(alpha = 0.8f),
                            RoundedCornerShape(8.dp),
                        )
                        .border(0.5.dp, CinemaTokens.DarkBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.QueueMusic,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = upNextTitle?.let { stringResource(R.string.skin_up_next_prefix, it) }
                            ?: stringResource(R.string.skin_up_next_none),
                        color = CinemaTokens.Ivory,
                        fontFamily = OutfitFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = CinemaTokens.Muted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FullBleedBackdrop(artworkUri: String?) {
    Box(Modifier.fillMaxSize()) {
        SongArtwork(
            artworkUri = artworkUri,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }
                .blur(20.dp),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to CinemaTokens.Obsidian.copy(alpha = 0.35f),
                    0.55f to CinemaTokens.Obsidian.copy(alpha = 0.55f),
                    1f to CinemaTokens.Obsidian.copy(alpha = 0.95f),
                ),
            ),
        )
    }
}

@Composable
private fun CinemaCoveredBackdrop(artworkUri: String?) {
    Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian)) {
        // Same as the Cinema Now Playing backdrop: no blur, sharp artwork covering the upper
        // ~66% with an alpha fade into the dark wash so it merges into the lower screen.
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.66f)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White,
                            0.33f to Color.White,
                            1f to Color.Transparent,
                        ),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                },
        ) {
            SongArtwork(
                artworkUri = artworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
            // Soft top scrim for header legibility.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.22f to Color.Transparent,
                    ),
                ),
            )
        }
        // Dark atmospheric wash so the lower controls stay legible.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.42f to CinemaTokens.Obsidian.copy(alpha = 0.38f),
                    0.66f to CinemaTokens.Obsidian.copy(alpha = 0.78f),
                    1f to CinemaTokens.Obsidian.copy(alpha = 0.96f),
                ),
            ),
        )
    }
}

@Composable
private fun SkinMiniTopBar(skin: PlayerSkin, frosted: Boolean) {
    val fill = if (frosted) CinemaTokens.GlassFill else CinemaTokens.Slate
    val border = if (frosted) CinemaTokens.GlassBorder else CinemaTokens.DarkBorder
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .background(fill, RoundedCornerShape(if (skin == PlayerSkin.CLASSIC) 4.dp else 8.dp))
                .border(0.5.dp, border, RoundedCornerShape(if (skin == PlayerSkin.CLASSIC) 4.dp else 8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = CinemaTokens.Ivory, modifier = Modifier.size(14.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .background(fill, if (frosted) CircleShape else RoundedCornerShape(999.dp))
                .border(0.5.dp, border, if (frosted) CircleShape else RoundedCornerShape(999.dp))
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.skin_offline_library),
                color = CinemaTokens.Muted,
                fontFamily = OutfitFamily,
                fontSize = 8.sp,
                lineHeight = 10.sp,
                maxLines = 1,
            )
            Text(
                text = stringResource(skin.formatRes),
                color = CinemaTokens.Coral,
                fontFamily = SpaceMonoFamily,
                fontSize = 8.sp,
                lineHeight = 10.sp,
                maxLines = 1,
            )
        }
        Box(
            Modifier
                .size(28.dp)
                .background(fill, RoundedCornerShape(if (skin == PlayerSkin.CLASSIC) 4.dp else 8.dp))
                .border(0.5.dp, border, RoundedCornerShape(if (skin == PlayerSkin.CLASSIC) 4.dp else 8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Bedtime, null, tint = CinemaTokens.Ivory, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun SkinSquareCover(
    artworkUri: String?,
    corner: Dp,
    borderColor: Color,
    framed: Boolean,
) {
    Box(
        modifier = Modifier
            .size(176.dp)
            .background(if (framed) CinemaTokens.Slate else Color.Transparent, RoundedCornerShape(corner))
            .border(1.dp, borderColor, RoundedCornerShape(corner))
            .padding(if (framed) 4.dp else 0.dp)
            .clip(RoundedCornerShape(corner)),
    ) {
        SongArtwork(
            artworkUri = artworkUri,
            contentDescription = stringResource(R.string.skin_default_art),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun DecorativeIconChip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, frosted: Boolean) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(
                if (frosted) CinemaTokens.SlateHigh.copy(alpha = 0.8f) else CinemaTokens.SlateHigh,
                RoundedCornerShape(6.dp),
            )
            .border(0.5.dp, CinemaTokens.DarkBorder, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun MiniWaveform(
    active: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    playedColor: Color,
    unplayedColor: Color,
    animationsEnabled: Boolean,
) {
    val safeProgress = if (active) {
        VinylDiscSwapLogic.waveformRatio(positionMs, durationMs, STATIC_WAVE_RATIO)
    } else {
        STATIC_WAVE_RATIO
    }
    val animatedProgress by animateFloatAsState(
        targetValue = safeProgress,
        animationSpec = tween(220),
        label = "skinWaveProgress",
    )
    val activeCount = (animatedProgress * MINI_WAVE_HEIGHTS.size).let {
        if (animationsEnabled) it.toInt() else it.roundToInt()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MINI_WAVE_HEIGHTS.forEachIndexed { index, height ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(height)
                    .background(
                        if (index < activeCount) playedColor else unplayedColor,
                        CircleShape,
                    ),
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = formatPreviewClock(positionMs),
            color = playedColor,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )
        Text(
            text = if (durationMs > 0L) formatPreviewClock(durationMs) else "--:--",
            color = CinemaTokens.Muted,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun DecorativeTransportRow(skin: PlayerSkin, playing: Boolean) {
    val squared = false
    val shape = if (squared) RoundedCornerShape(4.dp) else CircleShape
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Shuffle, null, tint = CinemaTokens.Muted, modifier = Modifier.size(16.dp))
        Box(
            Modifier
                .size(36.dp)
                .background(CinemaTokens.SlateHigh.copy(alpha = 0.8f), shape)
                .border(0.5.dp, CinemaTokens.DarkBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.SkipPrevious, null, tint = CinemaTokens.Ivory, modifier = Modifier.size(18.dp))
        }
        Box(
            Modifier
                .size(44.dp)
                .background(CinemaTokens.Coral, shape)
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = CinemaTokens.Obsidian,
                modifier = Modifier.size(22.dp),
            )
        }
        Box(
            Modifier
                .size(36.dp)
                .background(CinemaTokens.SlateHigh.copy(alpha = 0.8f), shape)
                .border(0.5.dp, CinemaTokens.DarkBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.SkipNext, null, tint = CinemaTokens.Ivory, modifier = Modifier.size(18.dp))
        }
        Icon(Icons.Filled.Repeat, null, tint = CinemaTokens.Muted, modifier = Modifier.size(16.dp))
    }
}

private fun formatPreviewClock(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/**
 * Vinyl turntable with the disc-change gesture.
 *
 * Quick horizontal swipe on the turntable: tonearm lifts (only while playing), current disc
 * slides in the swipe direction while a new disc enters from the opposite side, then the
 * tonearm settles back onto the disc. When paused the tonearm stays parked.
 */
@Composable
private fun VinylTurntable(
    artworkUri: String?,
    playing: Boolean,
    active: Boolean,
    animationsEnabled: Boolean,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val tonearm = remember { Animatable(VinylDiscSwapLogic.tonearmDegrees(playing, false)) }
    val swapProgress = remember { Animatable(0f) }
    var swapping by remember { mutableStateOf(false) }
    var swapDirection by remember { mutableIntStateOf(1) }
    var discVariant by remember { mutableIntStateOf(0) }

    LaunchedEffect(active, playing, animationsEnabled) {
        if (!active || !playing || !animationsEnabled) {
            rotation.stop()
            if (rotation.value != 0f) rotation.snapTo(rotation.value % 360f)
            return@LaunchedEffect
        }
        rotation.animateTo(
            targetValue = rotation.value + 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        )
    }

    LaunchedEffect(playing, active, swapping, animationsEnabled) {
        val target = VinylDiscSwapLogic.tonearmDegrees(playing && active, swapping)
        if (animationsEnabled) {
            tonearm.animateTo(target, tween(VinylDiscSwapLogic.LIFT_DURATION_MS))
        } else {
            tonearm.snapTo(target)
        }
    }

    // Reset transient swap state whenever this page stops being active.
    LaunchedEffect(active) {
        if (!active) {
            swapping = false
            swapProgress.snapTo(0f)
        }
    }

    fun triggerDiscSwap(direction: Int) {
        if (!active || swapping) return
        if (!animationsEnabled) {
            discVariant++
            swapDirection = direction
            return
        }
        scope.launch {
            swapping = true
            swapDirection = direction
            swapProgress.snapTo(0f)
            // Tonearm lift starts via the effect above; wait for it only when playing.
            if (playing) delay(VinylDiscSwapLogic.LIFT_DURATION_MS.toLong())
            swapProgress.animateTo(1f, tween(VinylDiscSwapLogic.SWAP_DURATION_MS))
            discVariant++
            swapProgress.snapTo(0f)
            swapping = false
        }
    }

    Box(
        modifier = Modifier
            .size(176.dp)
            .background(CinemaTokens.Graphite, CircleShape)
            .border(0.5.dp, CinemaTokens.DarkBorder.copy(alpha = 0.4f), CircleShape)
            .pointerInput(active, animationsEnabled) {
                if (!active) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val downX = first.position.x
                        val downY = first.position.y
                        val startTime = android.os.SystemClock.uptimeMillis()
                        var handled = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == first.id } ?: break
                            val dx = change.position.x - downX
                            val dy = change.position.y - downY
                            val elapsed = (android.os.SystemClock.uptimeMillis() - startTime).coerceAtLeast(1L)
                            val velocity = abs(dx) * 1000f / elapsed
                            if (!handled && VinylDiscSwapLogic.shouldStartSwap(dx, dy, velocity, density)) {
                                handled = true
                                change.consume()
                                triggerDiscSwap(VinylDiscSwapLogic.directionOf(dx))
                            } else if (handled) {
                                change.consume()
                            }
                            if (change.changedToUp()) break
                        } while (event.changes.any { it.pressed })
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val positions = VinylDiscSwapLogic.discPositions(swapProgress.value, swapDirection)
        VinylDisc(
            artworkUri = artworkUri,
            rotation = rotation.value,
            offsetFraction = positions.outgoingOffsetFraction,
            discAlpha = positions.outgoingAlpha,
            variant = discVariant,
            visible = true,
        )
        if (swapping) {
            VinylDisc(
                artworkUri = artworkUri,
                rotation = rotation.value,
                offsetFraction = positions.incomingOffsetFraction,
                discAlpha = positions.incomingAlpha,
                variant = discVariant + 1,
                visible = true,
            )
        }

        // Tonearm assembly (reference: anchored near top-right, pivots at base circle).
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 10.dp, y = (-10.dp))
                .size(width = 52.dp, height = 104.dp)
                .graphicsLayer {
                    rotationZ = tonearm.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(38f / 64f, 20f / 128f)
                },
        ) {
            TonearmDrawing()
        }
    }
}

@Composable
private fun VinylDisc(
    artworkUri: String?,
    rotation: Float,
    offsetFraction: Float,
    discAlpha: Float,
    variant: Int,
    visible: Boolean,
) {
    if (!visible || discAlpha <= 0.001f) return
    val labelTrim = if (variant % 2 == 0) CinemaTokens.Coral else CinemaTokens.Peach
    Box(
        modifier = Modifier
            .size(164.dp)
            .graphicsLayer {
                translationX = offsetFraction * size.width
                rotationZ = rotation
                this.alpha = discAlpha
            }
            .clip(CircleShape)
            .background(Color(0xFF111111))
            .border(1.dp, Color.Black, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        VinylGrooves()
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .border(2.dp, labelTrim.copy(alpha = 0.72f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SongArtwork(
                artworkUri = artworkUri,
                contentDescription = stringResource(R.string.skin_default_art),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .size(10.dp)
                .background(CinemaTokens.Graphite, CircleShape)
                .border(1.dp, CinemaTokens.DarkBorder, CircleShape),
        )
    }
}

@Composable
private fun VinylGrooves() {
    Canvas(Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2f
        drawCircle(color = Color(0xFF101010), radius = radius)
        // Tight grooves like the reference repeating-radial-gradient.
        var r = radius * 0.30f
        var i = 0
        while (r < radius * 0.985f) {
            val groove = when (i % 4) {
                0 -> Color(0xFF1A1A1A)
                1 -> Color(0xFF141414)
                2 -> Color(0xFF202020)
                else -> Color(0xFF121212)
            }
            drawCircle(
                color = groove,
                radius = r,
                style = Stroke(width = 0.9.dp.toPx()),
            )
            r += 2.6.dp.toPx()
            i++
        }
        // Label groove ring.
        drawCircle(
            color = Color.White.copy(alpha = 0.06f),
            radius = radius * 0.295f,
            style = Stroke(width = 1.dp.toPx()),
        )
        // Soft conic-like sheen sweeps (reflection/blur feel).
        drawArc(
            color = Color.White.copy(alpha = 0.10f),
            startAngle = 28f,
            sweepAngle = 34f,
            useCenter = true,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.05f),
            startAngle = 72f,
            sweepAngle = 18f,
            useCenter = true,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.08f),
            startAngle = 200f,
            sweepAngle = 36f,
            useCenter = true,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
        )
        // A soft radial highlight to sell the vinyl surface.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent),
                center = Offset(size.width * 0.32f, size.height * 0.28f),
                radius = radius * 0.55f,
            ),
            radius = radius * 0.55f,
            center = Offset(size.width * 0.32f, size.height * 0.28f),
        )
    }
}

@Composable
private fun TonearmDrawing() {
    Canvas(Modifier.fillMaxSize()) {
        val sx = size.width / 64f
        val sy = size.height / 128f
        val pivot = Offset(38f * sx, 20f * sy)
        // Pivot base.
        drawCircle(color = Color(0xFF2A2A2A), radius = 13f * sx, center = pivot)
        drawCircle(color = Color(0xFF5E5852), radius = 13f * sx, center = pivot, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(color = CinemaTokens.Coral, radius = 5f * sx, center = pivot)
        // Arm.
        drawLine(
            color = CinemaTokens.Muted,
            start = pivot,
            end = Offset(26f * sx, 88f * sy),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = CinemaTokens.Muted,
            start = Offset(26f * sx, 88f * sy),
            end = Offset(18f * sx, 104f * sy),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Headshell/cartridge (rotated like reference) + needle tip.
        rotate(degrees = 24f, pivot = Offset(12f * sx, 100f * sy)) {
            drawRoundRect(
                color = CinemaTokens.Coral,
                topLeft = Offset(12f * sx, 100f * sy),
                size = Size(10f * sx, 16f * sy),
                cornerRadius = CornerRadius(2f * sx, 2f * sx),
            )
            drawLine(
                color = Color(0xFFF5F1EB),
                start = Offset(17f * sx, 115f * sy),
                end = Offset(16f * sx, 122f * sy),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
