package com.techpalle.rythm.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import kotlinx.coroutines.isActive

/**
 * "Aura" - a modern, screen-native player skin: a living aurora
 * light field, a glass-framed artwork plate with a rotating light ring, kinetic waveform seeking
 * and a floating glass transport capsule. Everything responds smoothly to playback and track
 * changes; the whole composition rests into a still frame when paused or at the queue's end.
 */
@Composable
internal fun AuraSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val playing = env.track.playing && env.animations
    val ringTurns = rememberAuraTurns(playing, env.animations, periodMs = 11_000)
    val ambientTurns = rememberAuraTurns(playing, env.animations, periodMs = 30_000)
    val motionState = animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = if (env.animations) {
            spring(dampingRatio = 0.95f, stiffness = 85f, visibilityThreshold = 0.002f)
        } else {
            tween(0)
        },
        label = "auraMotion",
    )
    val motion: () -> Float = { motionState.value }

    // Artwork-reactive palette: the extracted hue is lifted to a luminous tone so noisy or
    // desaturated cover art stays vivid, while achromatic art falls back to the app palette.
    val fallbackColors = PlayerColors(
        accent = CinemaTokens.Coral,
        container = CinemaTokens.Obsidian,
        onContainer = CinemaTokens.Ivory,
        onContainerMuted = CinemaTokens.Muted,
    )
    val artworkColors = if (env.track.artworkUri.isNullOrBlank()) {
        fallbackColors
    } else {
        rememberPlayerArtworkColors(
            songId = env.track.songId,
            artworkUri = env.track.artworkUri,
            isDark = true,
            colorScheme = MaterialTheme.colorScheme,
        )
    }
    val colorSpec = tween<Color>(
        durationMillis = if (env.animations) 720 else 0,
        easing = FastOutSlowInEasing,
    )
    val baseAccent = CinemaTokens.Coral
    val accentTarget = remember(artworkColors.accent, baseAccent) {
        AuraSkinLogic.vividAccent(artworkColors.accent, baseAccent)
    }
    val warmTarget = remember(accentTarget) { AuraSkinLogic.warmCompanion(accentTarget) }
    val coolTarget = remember(accentTarget) { AuraSkinLogic.coolCompanion(accentTarget) }
    val accent by animateColorAsState(accentTarget, animationSpec = colorSpec, label = "auraAccent")
    val warm by animateColorAsState(warmTarget, animationSpec = colorSpec, label = "auraWarm")
    val cool by animateColorAsState(coolTarget, animationSpec = colorSpec, label = "auraCool")

    val ivory = CinemaTokens.Ivory
    val muted = CinemaTokens.Muted
    val gap = if (compact) 6.dp else 12.dp
    val innerGap = if (compact) 5.dp else 8.dp

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(
                icon = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.minimize_player),
                onClick = env.actions.collapse,
                size = 40.dp,
                iconSize = 22.dp,
                tint = ivory,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                AuraStatusPill(
                    playing = playing,
                    animations = env.animations,
                    ringTurns = ringTurns,
                    motion = motion,
                    accent = accent,
                    ivory = ivory,
                )
            }
            AuraIconButton(
                icon = Icons.Filled.Bedtime,
                contentDescription = stringResource(R.string.sleep_timer),
                onClick = env.actions.sleepTimer,
                size = 40.dp,
                iconSize = 18.dp,
                tint = ivory,
                showDot = env.track.sleepTimerActive,
                dotColor = accent,
                stateDescriptionText = stringResource(
                    if (env.track.sleepTimerActive) R.string.sleep_timer_on else R.string.sleep_timer_off,
                ),
            )
        }
    }

    val info: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                AuraTrackTextBlock(env, compact, ivory, muted, animations = env.animations)
            }
            Spacer(Modifier.width(6.dp))
            AuraIconButton(
                icon = if (env.track.favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (env.track.favourite) R.string.remove_from_favourites else R.string.add_to_favourites,
                ),
                onClick = env.actions.toggleFavourite,
                size = if (compact) 38.dp else 42.dp,
                iconSize = if (compact) 18.dp else 20.dp,
                tint = ivory.copy(alpha = 0.86f),
                active = env.track.favourite,
                activeTint = accent,
                activeBackground = accent.copy(alpha = 0.18f),
                stateDescriptionText = stringResource(
                    if (env.track.favourite) R.string.favourite else R.string.not_favourite,
                ),
            )
            Spacer(Modifier.width(if (compact) 5.dp else 8.dp))
            AuraIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.overflow_menu),
                onClick = env.actions.more,
                size = if (compact) 38.dp else 42.dp,
                iconSize = if (compact) 18.dp else 20.dp,
                tint = ivory.copy(alpha = 0.86f),
            )
        }
    }

    val seekBlock: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            AuraWaveSeek(
                songId = env.track.songId,
                seek = seek,
                accent = accent,
                warm = warm,
                ringTurns = ringTurns,
                motion = motion,
                compact = compact,
                animations = env.animations,
                ivory = ivory,
                muted = muted,
            )
            Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = skinTime(seek.shownMs),
                    color = ivory.copy(alpha = 0.9f),
                    fontFamily = SpaceMonoFamily,
                    fontSize = if (compact) 10.sp else 11.sp,
                )
                Text(
                    text = if (seek.durationMs > 0L) skinTime(seek.durationMs) else "--:--",
                    color = muted,
                    fontFamily = SpaceMonoFamily,
                    fontSize = if (compact) 10.sp else 11.sp,
                )
            }
        }
    }

    val transport: @Composable () -> Unit = {
        val capsule = RoundedCornerShape(if (compact) 28.dp else 34.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(capsule)
                .background(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.045f)),
                    ),
                    shape = capsule,
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)),
                    ),
                    shape = capsule,
                )
                .padding(
                    horizontal = if (compact) 4.dp else 8.dp,
                    vertical = if (compact) 6.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val transportSize = if (compact) 42.dp else 44.dp
            val transportIcon = if (compact) 18.dp else 20.dp
            AuraIconButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                onClick = env.actions.toggleShuffle,
                size = transportSize,
                iconSize = transportIcon,
                tint = ivory.copy(alpha = 0.74f),
                active = env.track.shuffle,
                activeTint = accent,
                activeBackground = accent.copy(alpha = 0.16f),
                fill = Color.Transparent,
                border = Color.Transparent,
                stateDescriptionText = stringResource(
                    if (env.track.shuffle) R.string.shuffle_on else R.string.shuffle_off,
                ),
            )
            AuraIconButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                size = transportSize,
                iconSize = transportIcon + 2.dp,
                tint = ivory,
                fill = Color.Transparent,
                border = Color.Transparent,
            )
            AuraPlayButton(
                playing = env.track.playing,
                onClick = env.actions.playPause,
                accent = accent,
                warm = warm,
                compact = compact,
                animations = env.animations,
                motion = motion,
                ringTurns = ringTurns,
            )
            AuraIconButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                size = transportSize,
                iconSize = transportIcon + 2.dp,
                tint = ivory,
                fill = Color.Transparent,
                border = Color.Transparent,
            )
            AuraIconButton(
                icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(repeatStateLabel(env.track)),
                onClick = env.actions.cycleRepeat,
                size = transportSize,
                iconSize = transportIcon,
                tint = ivory.copy(alpha = 0.74f),
                active = env.track.repeatOn,
                activeTint = accent,
                activeBackground = accent.copy(alpha = 0.16f),
                fill = Color.Transparent,
                border = Color.Transparent,
                stateDescriptionText = stringResource(repeatStateLabel(env.track)),
            )
        }
    }

    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color.White.copy(alpha = 0.06f),
            border = Color.White.copy(alpha = 0.13f),
            textColor = ivory,
            labelColor = muted,
            accent = accent,
            shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
            compact = compact,
        )
    }

    val hero: @Composable (Modifier) -> Unit = { heroModifier ->
        SkinHeroSwipe(env, heroModifier) {
            AuraHero(
                env = env,
                accent = accent,
                warm = warm,
                ringTurns = ringTurns,
                motion = motion,
                compact = compact,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    Box(modifier.fillMaxSize()) {
        AuraBackdrop(
            modifier = Modifier.fillMaxSize(),
            accent = accent,
            warm = warm,
            cool = cool,
            ambientTurns = ambientTurns,
            motion = motion,
            animations = env.animations,
        )
        if (env.isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = env.insets.start + 22.dp,
                        end = env.insets.end + 22.dp,
                        top = env.insets.top + 8.dp,
                        bottom = env.insets.bottom + 8.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                hero(Modifier.weight(1.1f).fillMaxHeight())
                Spacer(Modifier.width(18.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    info()
                    Spacer(Modifier.height(innerGap))
                    seekBlock()
                    Spacer(Modifier.height(gap))
                    transport()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = env.insets.start + if (compact) 14.dp else 22.dp,
                        end = env.insets.end + if (compact) 14.dp else 22.dp,
                        top = env.insets.top + if (compact) 8.dp else 14.dp,
                        bottom = env.insets.bottom + if (compact) 8.dp else 12.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                hero(Modifier.weight(1f).fillMaxWidth())
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(innerGap))
                seekBlock()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

private data class AuraArtKey(val songId: Long, val uri: String?)

private data class AuraTrackText(val songId: Long, val title: String, val artist: String)

@Composable
private fun rememberAuraTurns(
    playing: Boolean,
    animations: Boolean,
    periodMs: Int,
): () -> Float {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing, animations, periodMs) {
        if (!playing || !animations) return@LaunchedEffect
        while (isActive) {
            angle.animateTo(
                targetValue = angle.value + 360f,
                animationSpec = tween(durationMillis = periodMs, easing = LinearEasing),
            )
        }
    }
    return { if (animations) angle.value / 360f else 0f }
}

@Composable
private fun AuraBackdrop(
    modifier: Modifier,
    accent: Color,
    warm: Color,
    cool: Color,
    ambientTurns: () -> Float,
    motion: () -> Float,
    animations: Boolean,
) {
    val baseTop = CinemaTokens.Obsidian
    val baseMid = lerp(CinemaTokens.Obsidian, accent, 0.10f)
    val baseBottom = CinemaTokens.Obsidian
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to baseTop, 0.55f to baseMid, 1f to baseBottom))
        val w = size.width
        val h = size.height
        val t = if (animations) ambientTurns() else 0f
        val m = if (animations) motion() else 0f
        drawAuraOrb(
            center = Offset(
                w * (0.26f + 0.10f * m * sinTurns(t + 0.05f)),
                h * (0.24f + 0.06f * m * cosTurns(t * 0.8f + 0.20f)),
            ),
            radius = w * 0.80f,
            color = accent,
            alpha = 0.42f + 0.10f * m,
        )
        drawAuraOrb(
            center = Offset(
                w * (0.82f + 0.08f * m * sinTurns(t + 0.42f)),
                h * (0.38f + 0.07f * m * cosTurns(t * 0.75f + 0.34f)),
            ),
            radius = w * 0.68f,
            color = warm,
            alpha = 0.30f + 0.09f * m,
        )
        drawAuraOrb(
            center = Offset(
                w * (0.48f + 0.14f * m * sinTurns(t * 0.6f + 0.70f)),
                h * (0.78f + 0.05f * m * cosTurns(t * 0.85f + 0.11f)),
            ),
            radius = w * 0.74f,
            color = cool,
            alpha = 0.26f + 0.07f * m,
        )
        // Glass sheen across the upper-left corner.
        drawRect(
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.Transparent),
                start = Offset.Zero,
                end = Offset(w * 0.95f, h * 0.6f),
            ),
        )
        // Soft vignette keeps text and controls crisp over the glow.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.44f)),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = maxOf(w, h) * 0.74f,
            ),
        )
    }
}

private fun DrawScope.drawAuraOrb(center: Offset, radius: Float, color: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = a), color.copy(alpha = a * 0.40f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

@Composable
private fun AuraStatusPill(
    playing: Boolean,
    animations: Boolean,
    ringTurns: () -> Float,
    motion: () -> Float,
    accent: Color,
    ivory: Color,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(10.dp)) {
            val m = if (animations) motion() else 0f
            val pulse = if (playing) 0.5f + 0.5f * sinTurns(ringTurns() * 2f) else 0f
            drawCircle(
                color = accent.copy(alpha = 0.30f * m * (0.45f + 0.55f * pulse)),
                radius = size.minDimension * (0.42f + 0.14f * pulse),
                center = center,
            )
            drawCircle(
                color = if (playing) accent else accent.copy(alpha = 0.55f),
                radius = size.minDimension * 0.23f,
                center = center,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(if (playing) R.string.skin_aura_live else R.string.skin_aura_paused),
            color = ivory.copy(alpha = 0.86f),
            fontFamily = SpaceMonoFamily,
            fontSize = 9.sp,
            letterSpacing = 1.3.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AuraTrackTextBlock(
    env: SkinEnv,
    compact: Boolean,
    ivory: Color,
    muted: Color,
    animations: Boolean,
) {
    val titleSize = if (compact) 19.sp else 24.sp
    val titleLine = if (compact) 23.sp else 29.sp
    val artistSize = if (compact) 12.sp else 14.sp
    val artistLine = if (compact) 16.sp else 19.sp
    val state = AuraTrackText(env.track.songId, env.track.title, env.track.artist)
    if (animations) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                (fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 4 })
                    .togetherWith(
                        fadeOut(tween(160)) +
                            slideOutVertically(tween(200)) { -it / 5 },
                    )
            },
            contentAlignment = Alignment.CenterStart,
            label = "auraTrackText",
        ) { text ->
            Column {
                Text(
                    text = text.title,
                    color = ivory,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleSize,
                    lineHeight = titleLine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = text.artist,
                    color = muted,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = artistSize,
                    lineHeight = artistLine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else {
        Column {
            Text(
                text = state.title,
                color = ivory,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = titleSize,
                lineHeight = titleLine,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.artist,
                color = muted,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Normal,
                fontSize = artistSize,
                lineHeight = artistLine,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AuraWaveSeek(
    songId: Long,
    seek: SkinSeek,
    accent: Color,
    warm: Color,
    ringTurns: () -> Float,
    motion: () -> Float,
    compact: Boolean,
    animations: Boolean,
    ivory: Color,
    muted: Color,
) {
    val barCount = if (compact) 30 else 42
    SkinSeekCanvas(
        fraction = seek.fraction,
        onValueChange = seek.onValueChange,
        onValueChangeFinished = seek.onValueChangeFinished,
        enabled = seek.enabled,
        label = stringResource(R.string.seek_track_position),
        modifier = Modifier.fillMaxWidth(),
        height = if (compact) 38.dp else 48.dp,
    ) { fraction, pressed ->
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val turns = if (animations) ringTurns() else 0f
        val m = if (animations) motion() else 0f
        val slot = w / barCount
        val barWidth = (slot * 0.52f).coerceAtLeast(1.6.dp.toPx())
        val maxBar = h * 0.72f
        val headIndex = fraction.coerceIn(0f, 1f) * barCount
        val remainingColor = ivory.copy(alpha = if (pressed) 0.32f else 0.18f)
        for (i in 0 until barCount) {
            val amp = AuraSkinLogic.waveAmplitude(songId, i, barCount, turns, m)
            val distanceToHead = kotlin.math.abs(i + 0.5f - headIndex)
            val scrubLift = if (pressed) {
                1f + 0.24f * (1f - (distanceToHead / 2.5f)).coerceIn(0f, 1f)
            } else {
                1f
            }
            val barHeight = (maxBar * amp * scrubLift).coerceIn(2.5.dp.toPx(), maxBar * 1.25f)
            val x = slot * (i + 0.5f)
            val played = i + 0.5f <= headIndex
            drawRoundRect(
                color = if (played) {
                    lerp(accent, warm, ((i + 0.5f) / barCount).coerceIn(0f, 1f))
                } else {
                    remainingColor
                },
                topLeft = Offset(x - barWidth / 2f, cy - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
        if (seek.enabled) {
            val headX = w * fraction.coerceIn(0f, 1f)
            val glowRadius = if (pressed) 15.dp.toPx() else 10.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (pressed) 0.58f else 0.32f),
                        Color.Transparent,
                    ),
                    center = Offset(headX, cy),
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = Offset(headX, cy),
            )
            val knobWidth = if (pressed) 3.6.dp.toPx() else 2.6.dp.toPx()
            val knobHeight = h * if (pressed) 0.80f else 0.62f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.95f),
                topLeft = Offset(headX - knobWidth / 2f, cy - knobHeight / 2f),
                size = Size(knobWidth, knobHeight),
                cornerRadius = CornerRadius(knobWidth, knobWidth),
            )
            drawCircle(
                color = accent,
                radius = if (pressed) 3.2.dp.toPx() else 2.2.dp.toPx(),
                center = Offset(headX, cy),
            )
        }
    }
}

@Composable
private fun AuraHero(
    env: SkinEnv,
    accent: Color,
    warm: Color,
    ringTurns: () -> Float,
    motion: () -> Float,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val swipeState = env.swipe?.swipe
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val artSize = minOf(maxWidth * 0.88f, maxHeight * 0.98f)
        val plateShape = RoundedCornerShape(if (compact) 24.dp else 28.dp)
        val artKey = AuraArtKey(env.track.songId, env.track.artworkUri)
        Box(
            modifier = Modifier
                .size(artSize)
                .graphicsLayer {
                    val drag = if (swipeState != null) {
                        (swipeState.offsetPx / size.width.coerceAtLeast(1f)).coerceIn(-1f, 1f)
                    } else {
                        0f
                    }
                    translationX = drag * size.width * 0.10f
                    rotationZ = drag * 4f
                    val m = if (env.animations) motion() else 0f
                    val breathe = 1f + 0.010f * m * sinTurns(ringTurns() * 2f)
                    scaleX = breathe
                    scaleY = breathe
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension / 2f
                val m = if (env.animations) motion() else 0f
                val pulse = 0.5f + 0.5f * sinTurns(ringTurns() * 2f)
                val glowRadius = r * 1.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.34f + 0.12f * m),
                            warm.copy(alpha = 0.16f + 0.08f * m),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.16f + 0.12f * m * pulse),
                    radius = r * (0.96f + 0.02f * m * pulse),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
                val inset = 5.dp.toPx()
                val corner = CornerRadius(r * 0.25f, r * 0.25f)
                val ringSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                rotate(degrees = if (env.animations) ringTurns() * 360f else 0f, pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.82f),
                                warm.copy(alpha = 0.96f),
                                Color.Transparent,
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                        ),
                        topLeft = Offset(inset, inset),
                        size = ringSize,
                        cornerRadius = corner,
                        style = Stroke(width = (if (compact) 2.dp else 2.4.dp).toPx()),
                    )
                }
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(inset, inset),
                    size = ringSize,
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(9.dp)
                    .clip(plateShape)
                    .background(Color(0xFF0C0C10))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), plateShape),
            ) {
                if (env.animations) {
                    AnimatedContent(
                        targetState = artKey,
                        transitionSpec = {
                            (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                                scaleIn(
                                    initialScale = 0.92f,
                                    animationSpec = tween(520, easing = FastOutSlowInEasing),
                                ))
                                .togetherWith(
                                    fadeOut(tween(240)) +
                                        scaleOut(
                                            targetScale = 1.06f,
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        ),
                                )
                        },
                        label = "auraArtwork",
                    ) { key ->
                        SongArtwork(
                            artworkUri = key.uri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    SongArtwork(
                        artworkUri = artKey.uri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Glass reflection and a soft bottom scrim for depth.
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.20f),
                                Color.Transparent,
                                Color.Transparent,
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width * 0.85f, size.height * 0.85f),
                        ),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.26f)),
                            startY = 0f,
                            endY = size.height,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuraIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    tint: Color = CinemaTokens.Ivory,
    active: Boolean = false,
    activeTint: Color = CinemaTokens.Coral,
    activeBackground: Color = Color.Transparent,
    fill: Color = Color.White.copy(alpha = 0.07f),
    border: Color = Color.White.copy(alpha = 0.16f),
    showDot: Boolean = false,
    dotColor: Color = CinemaTokens.Coral,
    stateDescriptionText: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 700f),
        label = "auraIconPress",
    )
    val resolvedFill by animateColorAsState(
        targetValue = if (active) activeBackground else fill,
        animationSpec = tween(220),
        label = "auraIconFill",
    )
    val resolvedTint by animateColorAsState(
        targetValue = if (active) activeTint else tint,
        animationSpec = tween(220),
        label = "auraIconTint",
    )
    val resolvedBorder by animateColorAsState(
        targetValue = when {
            active && activeBackground != Color.Transparent -> activeTint.copy(alpha = 0.50f)
            active -> activeTint.copy(alpha = 0.30f)
            else -> border
        },
        animationSpec = tween(220),
        label = "auraIconBorder",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(resolvedFill, CircleShape)
            .border(1.dp, resolvedBorder, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (stateDescriptionText != null) {
                    Modifier.semantics { stateDescription = stateDescriptionText }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize),
        )
        if (showDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun AuraPlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    accent: Color,
    warm: Color,
    compact: Boolean,
    animations: Boolean,
    motion: () -> Float,
    ringTurns: () -> Float,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 650f),
        label = "auraPlayPress",
    )
    val buttonSize = if (compact) 56.dp else 64.dp
    Box(
        modifier = Modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .drawBehind {
                val m = if (animations) motion() else 0f
                val pulse = 0.5f + 0.5f * sinTurns(ringTurns() * 2f)
                val haloRadius = size.minDimension * (0.66f + 0.08f * m * pulse)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.30f + 0.16f * m * pulse),
                            accent.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = haloRadius,
                    ),
                    radius = haloRadius,
                    center = center,
                )
            }
            .shadow(
                elevation = if (playing) 10.dp else 4.dp,
                shape = CircleShape,
                ambientColor = accent,
                spotColor = accent,
            )
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(
                    listOf(lerp(accent, Color.White, 0.24f), accent, warm),
                ),
                shape = CircleShape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = playing,
            transitionSpec = {
                if (!animations) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(180)) +
                        scaleIn(
                            initialScale = 0.55f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                        ))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.55f))
                }
            },
            label = "auraPlayIcon",
        ) { isPlaying ->
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                tint = CinemaTokens.Obsidian,
                modifier = Modifier.size(if (compact) 26.dp else 30.dp),
            )
        }
    }
}

private fun sinTurns(turns: Float): Float =
    kotlin.math.sin(turns.toDouble() * 2.0 * Math.PI).toFloat()

private fun cosTurns(turns: Float): Float =
    kotlin.math.cos(turns.toDouble() * 2.0 * Math.PI).toFloat()
