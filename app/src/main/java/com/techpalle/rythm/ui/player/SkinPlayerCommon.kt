package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode as DomainRepeatMode
import com.techpalle.rythm.playback.TrackWindow
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled

/**
 * Shared inputs and building blocks for the showcase skins (Cassette, Walkman, Boombox,
 * Compact Disc, Reel to Reel, Tube Radio, Valve Amp, Click Wheel, Phosphor) and the modern
 * screen skin Aura.
 * Both the full Now Playing pages and the Settings preview cards render through these pieces,
 * so previews and real screens stay identical.
 */
internal data class SkinTrackInfo(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String?,
    val playing: Boolean,
    val durationMs: Long,
    val shuffle: Boolean,
    val repeatOn: Boolean,
    val repeatOne: Boolean,
    val favourite: Boolean,
    val nextTitle: String?,
    val sleepTimerActive: Boolean,
)

internal data class SkinCallbacks(
    val playPause: () -> Unit = {},
    val next: () -> Unit = {},
    val previous: () -> Unit = {},
    val seek: (Long) -> Unit = {},
    val toggleShuffle: () -> Unit = {},
    val cycleRepeat: () -> Unit = {},
    val toggleFavourite: () -> Unit = {},
    val more: () -> Unit = {},
    val upNext: () -> Unit = {},
    val sleepTimer: () -> Unit = {},
    val collapse: () -> Unit = {},
)

internal data class SkinSwipe(
    val window: TrackWindow,
    val swipe: ArtworkSwipeState,
    val onSwipeNext: () -> Unit,
    val onSwipePrevious: () -> Unit,
)

internal data class SkinInsets(
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp,
    val start: Dp = 0.dp,
    val end: Dp = 0.dp,
)

internal data class SkinEnv(
    val track: SkinTrackInfo,
    val positionMs: State<Long>,
    val actions: SkinCallbacks,
    val swipe: SkinSwipe?,
    val isLandscape: Boolean,
    val insets: SkinInsets,
    val animations: Boolean,
    val showcase: Boolean = false,
    val onHeroTap: (() -> Unit)? = null,
)

internal class SkinSeek(
    val fraction: Float,
    val shownMs: Long,
    val durationMs: Long,
    val enabled: Boolean,
    val onValueChange: (Float) -> Unit,
    val onValueChangeFinished: () -> Unit,
)

/** Drag-to-scrub state for a skin seek control; commits on release like the shipped seek bars. */
@Composable
internal fun rememberSkinSeek(
    songId: Long,
    durationMs: Long,
    positionMs: State<Long>,
    onSeek: (Long) -> Unit,
): SkinSeek {
    val duration = durationMs.coerceAtLeast(0L)
    var draggingMs by remember(songId) { mutableStateOf<Long?>(null) }
    val live = positionMs.value.coerceIn(0L, duration)
    val shown = draggingMs?.coerceIn(0L, duration) ?: live
    return SkinSeek(
        fraction = if (duration > 0L) (shown.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f,
        shownMs = shown,
        durationMs = duration,
        enabled = duration > 0L,
        onValueChange = { fraction ->
            draggingMs = (fraction.coerceIn(0f, 1f) * duration.toFloat()).toLong()
        },
        onValueChangeFinished = {
            draggingMs?.let { onSeek(it) }
            draggingMs = null
        },
    )
}

/**
 * Canvas seek surface with accessible semantics and drag-to-scrub. Skins supply only the
 * drawing, so every hardware control gets the same reliable gesture behaviour.
 */
@Composable
internal fun SkinSeekCanvas(
    fraction: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    enabled: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    draw: androidx.compose.ui.graphics.drawscope.DrawScope.(fraction: Float, pressed: Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestFinished by rememberUpdatedState(onValueChangeFinished)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }

    Canvas(
        modifier
            .height(height)
            .semantics {
                contentDescription = label
                if (enabled) {
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                    setProgress { target ->
                        latestOnValueChange(target.coerceIn(0f, 1f))
                        latestFinished()
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val boxWidth = size.width.toFloat().coerceAtLeast(1f)
                    var dragging = false
                    pressed = true
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (!dragging) {
                                latestOnValueChange(fractionOf(down.position.x, boxWidth))
                            }
                            break
                        }
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        if (!dragging && (change.position - down.position).getDistance() > touchSlop) {
                            dragging = true
                        }
                        if (dragging) {
                            latestOnValueChange(fractionOf(change.position.x, width))
                        }
                        change.consume()
                    }
                    pressed = false
                    latestFinished()
                }
            },
    ) {
        draw(fraction.coerceIn(0f, 1f), pressed)
    }
}

private fun fractionOf(x: Float, width: Float): Float =
    if (width <= 0f) 0f else x.coerceIn(0f, width) / width

/** Continuous 0..360 spin; read inside draw/layer lambdas so only the drawing invalidates. */
@Composable
internal fun rememberSkinSpin(playing: Boolean, periodMs: Int = 7000): () -> Float {
    val enabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "skinSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = "skinSpinAngle",
    )
    return { if (playing && enabled) angle else 0f }
}

/** Continuous 0..1 phase for needles, speaker cones, bubbles and scope traces. */
@Composable
internal fun rememberSkinPhase(playing: Boolean, periodMs: Int = 1400): () -> Float {
    val enabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "skinPhase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = "skinPhaseValue",
    )
    return { if (playing && enabled) phase else 0f }
}

/** Deterministic pseudo VU level (0..1) for a phase value and channel seed. */
internal fun vuLevel(phase: Float, seed: Float): Float {
    val a = kotlin.math.sin(Math.toRadians((phase * 360f + seed * 137f).toDouble())).toFloat()
    val b = kotlin.math.sin(Math.toRadians((phase * 720f + seed * 71f).toDouble())).toFloat()
    val c = kotlin.math.sin(Math.toRadians((phase * 1080f + seed * 29f).toDouble())).toFloat()
    return (0.10f + 0.52f * kotlin.math.abs(a) + 0.22f * kotlin.math.abs(b) + 0.10f * kotlin.math.abs(c))
        .coerceIn(0.04f, 0.98f)
}

/** Header button used by every skin (collapse, sleep timer, more). */
@Composable
internal fun SkinTopButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CinemaTokens.Ivory,
    background: Color = Color.White.copy(alpha = 0.08f),
    border: Color = Color.White.copy(alpha = 0.16f),
    shape: Shape = CircleShape,
    showDot: Boolean = false,
    dotColor: Color = CinemaTokens.Coral,
    stateDescriptionText: String? = null,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                if (stateDescriptionText != null) stateDescription = stateDescriptionText
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

/** 44dp touch target around a single tinted icon; active state swaps tint and background. */
@Composable
internal fun SkinIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CinemaTokens.Ivory,
    active: Boolean = false,
    activeTint: Color = CinemaTokens.Coral,
    activeBackground: Color = Color.Transparent,
    shape: Shape = CircleShape,
    iconSize: Dp = 22.dp,
    stateDescriptionText: String? = null,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(shape)
            .then(
                if (active && activeBackground != Color.Transparent) {
                    Modifier.background(activeBackground, shape)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                if (stateDescriptionText != null) stateDescription = stateDescriptionText
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) activeTint else tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
internal fun SkinPlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    background: Brush = SolidColor(CinemaTokens.Coral),
    contentColor: Color = CinemaTokens.Obsidian,
    shape: Shape = CircleShape,
    border: Color = Color.Transparent,
    iconSize: Dp = 28.dp,
    elevation: Dp = 0.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = androidx.compose.animation.core.spring(stiffness = 900f, dampingRatio = 0.8f),
        label = "skinPlayScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(background, shape)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Standard shuffle/repeat bars: icons plus the same state labels as the shipped player. */
@Composable
internal fun SkinShuffleAction(
    env: SkinEnv,
    tint: Color,
    activeTint: Color = CinemaTokens.Coral,
    activeBackground: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    SkinIconAction(
        icon = Icons.Filled.Shuffle,
        contentDescription = stringResource(R.string.shuffle),
        onClick = env.actions.toggleShuffle,
        tint = tint,
        active = env.track.shuffle,
        activeTint = activeTint,
        activeBackground = activeBackground,
        modifier = modifier,
        stateDescriptionText = stringResource(if (env.track.shuffle) R.string.shuffle_on else R.string.shuffle_off),
    )
}

@Composable
internal fun SkinRepeatAction(
    env: SkinEnv,
    tint: Color,
    activeTint: Color = CinemaTokens.Coral,
    activeBackground: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    val repeatLabel = when {
        env.track.repeatOne -> R.string.repeat_one
        env.track.repeatOn -> R.string.repeat_all
        else -> R.string.repeat_off
    }
    SkinIconAction(
        icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
        contentDescription = stringResource(repeatLabel),
        onClick = env.actions.cycleRepeat,
        tint = tint,
        active = env.track.repeatOn,
        activeTint = activeTint,
        activeBackground = activeBackground,
        modifier = modifier,
        stateDescriptionText = stringResource(repeatLabel),
    )
}

@Composable
internal fun SkinFavouriteAction(
    env: SkinEnv,
    tint: Color,
    activeTint: Color = CinemaTokens.Coral,
    activeBackground: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    SkinIconAction(
        icon = if (env.track.favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        contentDescription = stringResource(
            if (env.track.favourite) R.string.remove_from_favourites else R.string.add_to_favourites,
        ),
        onClick = env.actions.toggleFavourite,
        tint = if (env.track.favourite) activeTint else tint,
        activeBackground = activeBackground,
        modifier = modifier,
        stateDescriptionText = stringResource(
            if (env.track.favourite) R.string.favourite else R.string.not_favourite,
        ),
    )
}

@Composable
internal fun SkinMoreAction(
    env: SkinEnv,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    SkinIconAction(
        icon = Icons.Filled.MoreVert,
        contentDescription = stringResource(R.string.overflow_menu),
        onClick = env.actions.more,
        tint = tint,
        modifier = modifier,
    )
}

@Composable
internal fun SkinSleepButton(
    env: SkinEnv,
    modifier: Modifier = Modifier,
    tint: Color = CinemaTokens.Ivory,
    background: Color = Color.White.copy(alpha = 0.08f),
    border: Color = Color.White.copy(alpha = 0.16f),
    shape: Shape = CircleShape,
) {
    SkinTopButton(
        icon = Icons.Filled.Bedtime,
        contentDescription = stringResource(R.string.sleep_timer),
        onClick = env.actions.sleepTimer,
        modifier = modifier,
        tint = tint,
        background = background,
        border = border,
        shape = shape,
        showDot = env.track.sleepTimerActive,
        stateDescriptionText = stringResource(
            if (env.track.sleepTimerActive) R.string.sleep_timer_on else R.string.sleep_timer_off,
        ),
    )
}

@Composable
internal fun SkinCollapseButton(
    env: SkinEnv,
    modifier: Modifier = Modifier,
    tint: Color = CinemaTokens.Ivory,
    background: Color = Color.White.copy(alpha = 0.08f),
    border: Color = Color.White.copy(alpha = 0.16f),
    shape: Shape = CircleShape,
) {
    SkinTopButton(
        icon = Icons.Filled.KeyboardArrowDown,
        contentDescription = stringResource(R.string.minimize_player),
        onClick = env.actions.collapse,
        modifier = modifier,
        tint = tint,
        background = background,
        border = border,
        shape = shape,
    )
}

/** "Up next" dock used by every realistic skin; opens the real Up Next sheet. */
@Composable
internal fun SkinUpNextBar(
    env: SkinEnv,
    modifier: Modifier = Modifier,
    background: Color = Color.White.copy(alpha = 0.07f),
    border: Color = Color.White.copy(alpha = 0.14f),
    textColor: Color = CinemaTokens.Ivory,
    labelColor: Color = CinemaTokens.Muted,
    accent: Color = CinemaTokens.Coral,
    shape: Shape = RoundedCornerShape(12.dp),
    compact: Boolean = false,
) {
    val next = env.track.nextTitle
    val label = if (next != null) {
        stringResource(R.string.skin_up_next_prefix, next)
    } else {
        stringResource(R.string.skin_up_next_none)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClick = env.actions.upNext)
            .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(if (compact) 15.dp else 17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = if (next != null) textColor else labelColor,
            fontFamily = OutfitFamily,
            fontSize = if (compact) 11.sp else 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Filled.ExpandLess,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier.size(if (compact) 15.dp else 17.dp),
        )
    }
}

/** Tap target that opens the full-screen device showcase when available. */
@Composable
internal fun skinHeroTapModifier(env: SkinEnv): Modifier {
    val onTap = env.onHeroTap
    if (onTap == null || env.showcase) return Modifier
    return Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onTap,
    )
}

/** Wraps a hero visual with the shared swipe-to-change-track gesture when available. */
@Composable
internal fun SkinHeroSwipe(
    env: SkinEnv,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.then(skinHeroTapModifier(env))) {
        content()
        val swipe = env.swipe
        if (swipe != null && !env.showcase) {
            ArtworkSwipeArea(
                modifier = Modifier.matchParentSize(),
                window = swipe.window,
                swipe = swipe.swipe,
                onSwipeNext = swipe.onSwipeNext,
                onSwipePrevious = swipe.onSwipePrevious,
            )
        }
    }
}

/** Small "NOW PLAYING" kicker shared by the hardware skins. */
@Composable
internal fun SkinKicker(text: String, color: Color, modifier: Modifier = Modifier, letterSpacing: Float = 1.6f) {
    Text(
        text = text,
        color = color,
        fontFamily = SpaceMonoFamily,
        fontSize = 9.sp,
        letterSpacing = letterSpacing.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

internal fun skinTime(ms: Long, twoDigitMinutes: Boolean = false): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val minutes = total / 60L
    val seconds = total % 60L
    val mm = if (twoDigitMinutes) minutes.toString().padStart(2, '0') else minutes.toString()
    return "$mm:${seconds.toString().padStart(2, '0')}"
}

/** Shared title/artist text block with optional favourite and more actions. */
@Composable
internal fun SkinTrackTitleRow(
    env: SkinEnv,
    titleColor: Color = CinemaTokens.Ivory,
    subtitleColor: Color = CinemaTokens.Muted,
    actionTint: Color = CinemaTokens.Ivory,
    activeTint: Color = CinemaTokens.Coral,
    titleStyle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
    ),
    subtitleStyle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    showMore: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(
                text = env.track.title,
                style = titleStyle,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = env.track.artist,
                style = subtitleStyle,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showMore) {
            SkinMoreAction(env = env, tint = actionTint)
        }
        SkinFavouriteAction(
            env = env,
            tint = actionTint,
            activeTint = activeTint,
        )
    }
}

/** Repeat icon text helper for state labels. */
internal fun repeatStateLabel(track: SkinTrackInfo): Int = when {
    track.repeatOne -> R.string.repeat_one
    track.repeatOn -> R.string.repeat_all
    else -> R.string.repeat_off
}
