package com.techpalle.rythm.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily

// ---------------------------------------------------------------------------------------------
// Shared hardware controls
// ---------------------------------------------------------------------------------------------

/** Mechanical piano key used by Cassette, Walkman, Boombox and Reel to Reel. */
@Composable
internal fun HardwareKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accent: Color = CinemaTokens.Coral,
    faceTop: Color = Color(0xFF3B352E),
    faceBottom: Color = Color(0xFF26221E),
    ink: Color = Color(0xFFEDE4D4),
    iconSize: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp),
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(
                brush = if (active) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.66f)))
                } else {
                    Brush.verticalGradient(listOf(faceTop, faceBottom))
                },
                shape = shape,
            )
            .border(1.dp, Color.Black.copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF17120E) else ink,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Five mechanical transport keys with shuffle and repeat on the ends. */
@Composable
internal fun HardwareTransport(
    env: SkinEnv,
    accent: Color = CinemaTokens.Coral,
    modifier: Modifier = Modifier,
    faceTop: Color = Color(0xFF3B352E),
    faceBottom: Color = Color(0xFF26221E),
    ink: Color = Color(0xFFEDE4D4),
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HardwareKey(
            icon = Icons.Filled.Shuffle,
            contentDescription = stringResource(R.string.shuffle),
            onClick = env.actions.toggleShuffle,
            modifier = Modifier.weight(1f),
            active = env.track.shuffle,
            accent = accent,
            faceTop = faceTop,
            faceBottom = faceBottom,
            ink = ink,
        )
        HardwareKey(
            icon = Icons.Filled.SkipPrevious,
            contentDescription = stringResource(R.string.previous),
            onClick = env.actions.previous,
            modifier = Modifier.weight(1f),
            accent = accent,
            faceTop = faceTop,
            faceBottom = faceBottom,
            ink = ink,
        )
        HardwareKey(
            icon = if (env.track.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = stringResource(if (env.track.playing) R.string.pause else R.string.play),
            onClick = env.actions.playPause,
            modifier = Modifier.weight(1f),
            active = env.track.playing,
            accent = accent,
            faceTop = faceTop,
            faceBottom = faceBottom,
            ink = ink,
        )
        HardwareKey(
            icon = Icons.Filled.SkipNext,
            contentDescription = stringResource(R.string.next),
            onClick = env.actions.next,
            modifier = Modifier.weight(1f),
            accent = accent,
            faceTop = faceTop,
            faceBottom = faceBottom,
            ink = ink,
        )
        HardwareKey(
            icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            contentDescription = stringResource(repeatStateLabel(env.track)),
            onClick = env.actions.cycleRepeat,
            modifier = Modifier.weight(1f),
            active = env.track.repeatOn,
            accent = accent,
            faceTop = faceTop,
            faceBottom = faceBottom,
            ink = ink,
        )
    }
}

/** Thin seek line with an optional tick ruler; shared by Cassette, Walkman and Boombox. */
@Composable
internal fun HardwareSeekRow(
    env: SkinEnv,
    seek: SkinSeek,
    accent: Color,
    trackColor: Color,
    thumbColor: Color,
    ticks: Boolean = false,
    modifier: Modifier = Modifier,
) {
    SkinSeekCanvas(
        fraction = seek.fraction,
        onValueChange = seek.onValueChange,
        onValueChangeFinished = seek.onValueChangeFinished,
        enabled = seek.enabled,
        label = stringResource(R.string.seek_track_position),
        modifier = modifier.fillMaxWidth(),
        height = 26.dp,
    ) { fraction, pressed ->
        val y = size.height / 2f
        val barHeight = if (pressed) 5.dp.toPx() else 3.dp.toPx()
        if (ticks) {
            for (i in 1..9) {
                val x = size.width * i / 10f
                drawLine(trackColor.copy(alpha = 0.85f), Offset(x, y - 4.dp.toPx()), Offset(x, y + 4.dp.toPx()), 1.dp.toPx())
            }
        }
        drawRoundRect(trackColor, Offset(0f, y - barHeight / 2f), Size(size.width, barHeight), CornerRadius(barHeight / 2f))
        drawRoundRect(accent, Offset(0f, y - barHeight / 2f), Size(size.width * fraction, barHeight), CornerRadius(barHeight / 2f))
        drawCircle(thumbColor, radius = if (pressed) 7.dp.toPx() else 5.dp.toPx(), center = Offset(size.width * fraction, y))
    }
}

@Composable
internal fun HardwareTimeRow(
    seek: SkinSeek,
    accent: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = skinTime(seek.shownMs),
            color = accent,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )
        Text(
            text = if (seek.durationMs > 0L) skinTime(seek.durationMs) else "--:--",
            color = muted,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )
    }
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

// ---------------------------------------------------------------------------------------------
// 1. Cassette deck
// ---------------------------------------------------------------------------------------------

@Composable
internal fun CassetteSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 5200)
    val amber = CinemaTokens.Coral
    val gap = if (compact) 8.dp else 14.dp
    val titleStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 19.sp else 23.sp,
        lineHeight = if (compact) 23.sp else 28.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF231F1B), border = Color(0xFF40382F))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("SIDE A · STEREO", Color(0xFF9C9488))
                SkinKicker("TYPE II · HIGH BIAS", amber)
            }
            SkinSleepButton(env, background = Color(0xFF231F1B), border = Color(0xFF40382F))
        }
    }
    val info: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFF4EEE3),
                subtitleColor = Color(0xFF9C9488),
                actionTint = Color(0xFFE6DDD0),
                activeTint = amber,
                titleStyle = titleStyle,
            )
            Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
            HardwareSeekRow(
                env = env,
                seek = seek,
                accent = amber,
                trackColor = Color(0xFF35302A),
                thumbColor = Color(0xFFFFF4E2),
                ticks = true,
            )
            HardwareTimeRow(seek = seek, accent = amber, muted = Color(0xFF9C9488))
        }
    }
    val transport: @Composable () -> Unit = { HardwareTransport(env = env, accent = amber) }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF171513),
            border = Color(0xFF322C25),
            accent = amber,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1A1714), Color(0xFF0A0908))))) {
        if (env.isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 18.dp,
                    end = env.insets.end + 18.dp,
                    top = env.insets.top + 6.dp,
                    bottom = env.insets.bottom + 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinHeroSwipe(env, Modifier.weight(1.15f).fillMaxHeight()) {
                    CassetteDeck(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    info()
                    Spacer(Modifier.height(gap))
                    transport()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 16.dp,
                    end = env.insets.end + 16.dp,
                    top = env.insets.top + 8.dp,
                    bottom = env.insets.bottom + 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxWidth()) {
                    CassetteDeck(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun CassetteDeck(
    env: SkinEnv,
    modifier: Modifier,
    fraction: Float,
    spin: () -> Float,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.58f, 360.dp)
        val h = w / 1.58f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawCassetteShell(fraction, spin()) }
            // Album art printed on the cassette label.
            Box(
                Modifier
                    .offset(x = w * 0.055f, y = h * 0.145f)
                    .size(w * 0.165f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Black),
            ) {
                SongArtwork(
                    artworkUri = env.track.artworkUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                Modifier
                    .offset(x = w * 0.245f, y = h * 0.12f)
                    .width(w * 0.70f),
            ) {
                Text(
                    text = env.track.title,
                    color = Color(0xFF2B241C),
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = env.track.artist,
                    color = Color(0xFF5B5045),
                    fontFamily = OutfitFamily,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "SIDE A  ·  STEREO",
                    color = Color(0xFF8A5A2B),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 7.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Cream shell, paper label, twin-reel window with progress-driven tape packs and screws. */
private fun DrawScope.drawCassetteShell(fraction: Float, angle: Float) {
    val w = size.width
    val h = size.height
    val shellTopLeft = Offset(w * 0.04f, h * 0.07f)
    val shellSize = Size(w * 0.92f, h * 0.86f)
    val shellCorner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

    // Drop shadow and shell.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = shellTopLeft + Offset(0f, 3.dp.toPx()),
        size = shellSize,
        cornerRadius = shellCorner,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFF0E8D5), Color(0xFFDCD0B7), Color(0xFFBFB195)),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = shellCorner,
    )
    drawRoundRect(
        color = Color(0xFF3A3228),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = shellCorner,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.35f),
        topLeft = shellTopLeft + Offset(2.dp.toPx(), 2.dp.toPx()),
        size = Size(shellSize.width - 4.dp.toPx(), shellSize.height - 4.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 0.7.dp.toPx()),
    )

    // Paper label.
    val labelTopLeft = Offset(w * 0.055f, h * 0.095f)
    val labelSize = Size(w * 0.89f, h * 0.335f)
    drawRoundRect(
        color = Color(0xFFF8F2E5),
        topLeft = labelTopLeft,
        size = labelSize,
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    drawRect(
        color = Color(0xFFD7663E),
        topLeft = labelTopLeft,
        size = Size(labelSize.width, 3.dp.toPx()),
    )
    drawLine(
        color = Color(0xFFD9CEB9),
        start = Offset(labelTopLeft.x + 4.dp.toPx(), labelTopLeft.y + labelSize.height - 5.dp.toPx()),
        end = Offset(labelTopLeft.x + labelSize.width - 4.dp.toPx(), labelTopLeft.y + labelSize.height - 5.dp.toPx()),
        strokeWidth = 0.7.dp.toPx(),
    )

    // Window with glass bevel.
    val winLeft = w * 0.215f
    val winTop = h * 0.47f
    val winWidth = w * 0.57f
    val winHeight = h * 0.315f
    drawRoundRect(
        color = Color(0xFF15110E),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.25f))),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF5A4F40),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )

    // Twin reels: tape packs move from the left reel to the right reel as the song plays.
    val reelY = winTop + winHeight * 0.5f
    val leftCenter = Offset(w * 0.345f, reelY)
    val rightCenter = Offset(w * 0.655f, reelY)
    val maxPack = w * 0.095f
    val minPack = w * 0.040f
    val leftPack = lerpF(maxPack, minPack, fraction)
    val rightPack = lerpF(minPack, maxPack, fraction)

    // Tape ribbon along the bottom of the window.
    drawLine(
        color = Color(0xFF3A2819),
        start = Offset(leftCenter.x, reelY + winHeight * 0.30f),
        end = Offset(rightCenter.x, reelY + winHeight * 0.30f),
        strokeWidth = 2.dp.toPx(),
    )
    drawCircle(Color(0xFF2E1E12), radius = leftPack, center = leftCenter)
    drawCircle(Color(0xFF3E2A1A), radius = leftPack * 0.78f, center = leftCenter, style = Stroke(width = 0.8.dp.toPx()))
    drawCircle(Color(0xFF2E1E12), radius = rightPack, center = rightCenter)
    drawCircle(Color(0xFF3E2A1A), radius = rightPack * 0.78f, center = rightCenter, style = Stroke(width = 0.8.dp.toPx()))

    // Spinning white hubs with six teeth.
    for (center in listOf(leftCenter, rightCenter)) {
        drawCircle(Color(0xFFF1EADC), radius = w * 0.032f, center = center)
        drawCircle(Color(0xFF9C9284), radius = w * 0.032f, center = center, style = Stroke(width = 0.8.dp.toPx()))
        rotate(degrees = angle, pivot = center) {
            for (i in 0 until 6) {
                val a = Math.toRadians((i * 60.0))
                val dx = kotlin.math.cos(a).toFloat()
                val dy = kotlin.math.sin(a).toFloat()
                drawLine(
                    color = Color(0xFF5A4F40),
                    start = Offset(center.x + dx * w * 0.010f, center.y + dy * w * 0.010f),
                    end = Offset(center.x + dx * w * 0.026f, center.y + dy * w * 0.026f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(Color(0xFF2B241C), radius = w * 0.008f, center = center)
    }

    // Bottom trapezoid with the head opening and holes.
    val trapTop = h * 0.81f
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * 0.30f, trapTop)
        lineTo(w * 0.70f, trapTop)
        lineTo(w * 0.655f, h * 0.915f)
        lineTo(w * 0.345f, h * 0.915f)
        close()
    }
    drawPath(path, color = Color(0xFF9B8E77), style = Stroke(width = 1.2.dp.toPx()))
    for (x in listOf(0.40f, 0.50f, 0.60f)) {
        drawCircle(Color(0xFF6A5F4F), radius = 2.dp.toPx(), center = Offset(w * x, h * 0.87f))
        drawCircle(Color(0xFF2B241C), radius = 1.dp.toPx(), center = Offset(w * x, h * 0.87f))
    }

    // Screws.
    for ((i, pos) in listOf(
        Offset(w * 0.075f, h * 0.145f),
        Offset(w * 0.925f, h * 0.145f),
        Offset(w * 0.075f, h * 0.865f),
        Offset(w * 0.925f, h * 0.865f),
        Offset(w * 0.5f, h * 0.94f),
    ).withIndex()) {
        drawScrewHead(pos, radius = 3.dp.toPx(), slotAngleRad = 0.5f + i * 0.7f, tint = Color(0xFFA79A85))
    }

    // Side "A" marker.
    drawRoundRect(
        color = Color(0xFFB9AC94),
        topLeft = Offset(w * 0.07f, h * 0.585f),
        size = Size(w * 0.035f, h * 0.14f),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    drawLine(
        color = Color(0xFF2B241C),
        start = Offset(w * 0.0875f, h * 0.61f),
        end = Offset(w * 0.0875f, h * 0.70f),
        strokeWidth = 1.2.dp.toPx(),
    )

    // Realism pass: moulded plastic grain, label paper tooth, lacquer sheen and depth shading.
    drawSkinSpeckle(11, 320, 0.06f, androidx.compose.ui.geometry.Rect(shellTopLeft, shellSize))
    drawSkinSpeckle(23, 110, 0.045f, androidx.compose.ui.geometry.Rect(labelTopLeft, labelSize))
    drawSkinGloss(shellTopLeft, shellSize, shellCorner, alpha = 0.16f)
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(shellTopLeft.x + 1.dp.toPx(), shellTopLeft.y + shellSize.height - 3.dp.toPx()),
        size = Size(shellSize.width - 2.dp.toPx(), 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )
    drawSkinVignette(0.26f)
}

// ---------------------------------------------------------------------------------------------
// 2. Walkman (portable cassette player)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun WalkmanSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 5200)
    val orange = Color(0xFFFF7A2E)
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 19.sp else 23.sp,
        lineHeight = if (compact) 23.sp else 28.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF102534), border = Color(0xFF24465F))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("PORTABLE CASSETTE", Color(0xFF8FB4CE))
                SkinKicker("STEREO · SIDE A", orange)
            }
            SkinSleepButton(env, background = Color(0xFF102534), border = Color(0xFF24465F))
        }
    }
    val info: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFF2F6FA),
                subtitleColor = Color(0xFF8FB4CE),
                actionTint = Color(0xFFD8E6F2),
                activeTint = orange,
                titleStyle = titleStyle,
            )
            Spacer(Modifier.height(2.dp))
            HardwareSeekRow(
                env = env,
                seek = seek,
                accent = orange,
                trackColor = Color(0xFF27394A),
                thumbColor = Color(0xFFFFF1E2),
            )
            HardwareTimeRow(seek = seek, accent = orange, muted = Color(0xFF8FB4CE))
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF0E1B25),
            border = Color(0xFF21394C),
            accent = orange,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E1B26), Color(0xFF060B10))))) {
        if (env.isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 18.dp,
                    end = env.insets.end + 18.dp,
                    top = env.insets.top + 6.dp,
                    bottom = env.insets.bottom + 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxHeight()) {
                    WalkmanDevice(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    info()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 16.dp,
                    end = env.insets.end + 16.dp,
                    top = env.insets.top + 8.dp,
                    bottom = env.insets.bottom + 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxWidth()) {
                    WalkmanDevice(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun WalkmanDevice(
    env: SkinEnv,
    modifier: Modifier,
    fraction: Float,
    spin: () -> Float,
) {
    val orange = Color(0xFFFF7A2E)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 0.68f, 280.dp)
        val h = w / 0.68f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawWalkmanBody(fraction, spin()) }
            // Cassette label art seen through the tinted window.
            Box(
                Modifier
                    .offset(x = w * 0.39f, y = h * 0.27f)
                    .size(w * 0.22f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF101820)),
            ) {
                SongArtwork(
                    artworkUri = env.track.artworkUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            SkinKicker(
                text = "RYTHM · PORTABLE",
                color = Color(0xFFDCE8F2),
                letterSpacing = 1.2f,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = h * 0.145f),
            )
            // Physical transport keys on the lower body.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = h * 0.70f)
                    .width(w * 0.78f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WalkmanKey(
                    icon = Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.shuffle),
                    onClick = env.actions.toggleShuffle,
                    active = env.track.shuffle,
                    accent = orange,
                    modifier = Modifier.weight(1f),
                )
                WalkmanKey(
                    icon = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.previous),
                    onClick = env.actions.previous,
                    accent = orange,
                    modifier = Modifier.weight(1f),
                )
                WalkmanKey(
                    icon = if (env.track.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (env.track.playing) R.string.pause else R.string.play),
                    onClick = env.actions.playPause,
                    active = env.track.playing,
                    accent = orange,
                    modifier = Modifier.weight(1f),
                )
                WalkmanKey(
                    icon = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.next),
                    onClick = env.actions.next,
                    accent = orange,
                    modifier = Modifier.weight(1f),
                )
                WalkmanKey(
                    icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    contentDescription = stringResource(repeatStateLabel(env.track)),
                    onClick = env.actions.cycleRepeat,
                    active = env.track.repeatOn,
                    accent = orange,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WalkmanKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accent: Color,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(
                brush = if (active) {
                    Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.72f)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFD9DFE5), Color(0xFF8B96A0)))
                },
            )
            .border(0.8.dp, Color(0xFF26313A), RoundedCornerShape(5.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF16110D) else Color(0xFF1E2B36),
            modifier = Modifier.size(17.dp),
        )
    }
}

private fun DrawScope.drawWalkmanBody(fraction: Float, angle: Float) {
    val w = size.width
    val h = size.height

    // Shadow.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.5f),
        topLeft = Offset(w * 0.06f, h * 0.045f),
        size = Size(w * 0.88f, h * 0.93f),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
    )
    // Anodised blue body.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF3B82BC), Color(0xFF1E5A8C), Color(0xFF0F3657)),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        topLeft = Offset(w * 0.05f, h * 0.025f),
        size = Size(w * 0.90f, h * 0.93f),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
    )
    // Brushed metal sheen and rim.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.25f)),
            startY = 0f,
            endY = h,
        ),
        topLeft = Offset(w * 0.05f, h * 0.025f),
        size = Size(w * 0.90f, h * 0.93f),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFFB8C8D6).copy(alpha = 0.55f),
        topLeft = Offset(w * 0.05f, h * 0.025f),
        size = Size(w * 0.90f, h * 0.93f),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx()),
    )

    // Chrome top strip.
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFE7EDF2), Color(0xFF9BA6B0), Color(0xFF5E6A74))),
        topLeft = Offset(w * 0.14f, h * 0.085f),
        size = Size(w * 0.72f, h * 0.05f),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawCircle(Color(0xFF26323C), radius = w * 0.018f, center = Offset(w * 0.20f, h * 0.11f))
    drawCircle(Color(0xFF26323C), radius = w * 0.018f, center = Offset(w * 0.80f, h * 0.11f))

    // Tinted cassette window.
    val winLeft = w * 0.11f
    val winTop = h * 0.20f
    val winWidth = w * 0.78f
    val winHeight = h * 0.365f
    drawRoundRect(
        color = Color(0xFF07111A),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color(0xFF2A6FA8).copy(alpha = 0.16f)),
        ),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF9FB8CC).copy(alpha = 0.6f),
        topLeft = Offset(winLeft, winTop),
        size = Size(winWidth, winHeight),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )
    // Cassette shell inside the window.
    drawRoundRect(
        color = Color(0xFFE9E2D2).copy(alpha = 0.92f),
        topLeft = Offset(w * 0.16f, h * 0.235f),
        size = Size(w * 0.68f, h * 0.29f),
        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF5E5548).copy(alpha = 0.6f),
        topLeft = Offset(w * 0.16f, h * 0.235f),
        size = Size(w * 0.68f, h * 0.29f),
        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )

    // Reels.
    val reelY = h * 0.38f
    val leftCenter = Offset(w * 0.265f, reelY)
    val rightCenter = Offset(w * 0.735f, reelY)
    val maxPack = w * 0.085f
    val minPack = w * 0.036f
    val leftPack = lerpF(maxPack, minPack, fraction)
    val rightPack = lerpF(minPack, maxPack, fraction)
    drawCircle(Color(0xFF2C1D11), radius = leftPack, center = leftCenter)
    drawCircle(Color(0xFF2C1D11), radius = rightPack, center = rightCenter)
    for (center in listOf(leftCenter, rightCenter)) {
        drawCircle(Color(0xFFF4EDDD), radius = w * 0.028f, center = center)
        rotate(degrees = angle, pivot = center) {
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0)
                val dx = kotlin.math.cos(a).toFloat()
                val dy = kotlin.math.sin(a).toFloat()
                drawLine(
                    color = Color(0xFF6A5F4F),
                    start = Offset(center.x + dx * w * 0.009f, center.y + dy * w * 0.009f),
                    end = Offset(center.x + dx * w * 0.024f, center.y + dy * w * 0.024f),
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(Color(0xFF2B241C), radius = w * 0.007f, center = center)
    }

    // Orange accent line under the window.
    drawRoundRect(
        color = Color(0xFFFF7A2E),
        topLeft = Offset(w * 0.11f, h * 0.605f),
        size = Size(w * 0.78f, 2.5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )

    // Speaker slits on the bottom.
    for (i in 0 until 5) {
        val x = w * (0.26f + i * 0.12f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(x, h * 0.90f),
            size = Size(w * 0.06f, 2.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }

    // Realism pass: anodised vertical brushing, powder grain, glass-hard clear coat and screws.
    val walkTopLeft = Offset(w * 0.05f, h * 0.025f)
    val walkSize = Size(w * 0.90f, h * 0.93f)
    val walkCorner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
    drawSkinSoftShadow(walkTopLeft, walkSize, walkCorner, spread = 8.dp.toPx(), offsetY = 4.dp.toPx(), alpha = 0.5f)
    drawSkinBrushed(
        bounds = androidx.compose.ui.geometry.Rect(walkTopLeft, walkSize),
        seed = 5, vertical = true, lines = 110, alpha = 0.085f,
    )
    drawSkinSpeckle(7, 260, 0.055f, androidx.compose.ui.geometry.Rect(walkTopLeft, walkSize))
    drawSkinGloss(walkTopLeft, walkSize, walkCorner, alpha = 0.18f)
    for ((i, pos) in listOf(
        Offset(w * 0.09f, h * 0.06f),
        Offset(w * 0.91f, h * 0.06f),
        Offset(w * 0.09f, h * 0.925f),
        Offset(w * 0.91f, h * 0.925f),
    ).withIndex()) {
        drawScrewHead(pos, radius = 2.6.dp.toPx(), slotAngleRad = 0.4f + i * 0.9f, tint = Color(0xFFC7D3DD))
    }
    drawSkinVignette(0.24f)
}

// ---------------------------------------------------------------------------------------------
// 3. Boombox
// ---------------------------------------------------------------------------------------------

@Composable
internal fun BoomboxSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 5200)
    val phase = rememberSkinPhase(env.track.playing, 1100)
    val red = Color(0xFFFF4D3D)
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 19.sp else 23.sp,
        lineHeight = if (compact) 23.sp else 28.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF222427), border = Color(0xFF3B3E42))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("BOOMBOX · STEREO", Color(0xFF9AA0A6))
                SkinKicker("DUAL SPEAKER · 80 W", red)
            }
            SkinSleepButton(env, background = Color(0xFF222427), border = Color(0xFF3B3E42))
        }
    }
    val info: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFF3F4F5),
                subtitleColor = Color(0xFF9AA0A6),
                actionTint = Color(0xFFE6E8EA),
                activeTint = red,
                titleStyle = titleStyle,
            )
            Spacer(Modifier.height(2.dp))
            HardwareSeekRow(
                env = env,
                seek = seek,
                accent = red,
                trackColor = Color(0xFF2D3034),
                thumbColor = Color(0xFFF3F4F5),
                ticks = true,
            )
            HardwareTimeRow(seek = seek, accent = red, muted = Color(0xFF9AA0A6))
        }
    }
    val transport: @Composable () -> Unit = {
        HardwareTransport(
            env = env,
            accent = red,
            faceTop = Color(0xFF3A3D41),
            faceBottom = Color(0xFF1D1F22),
            ink = Color(0xFFEDEFF1),
        )
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF1B1D20),
            border = Color(0xFF33363A),
            accent = red,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17181A), Color(0xFF070808))))) {
        if (env.isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 18.dp,
                    end = env.insets.end + 18.dp,
                    top = env.insets.top + 6.dp,
                    bottom = env.insets.bottom + 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinHeroSwipe(env, Modifier.weight(1.25f).fillMaxHeight()) {
                    BoomboxDeck(env, Modifier.fillMaxSize(), seek.fraction, spin, phase)
                }
                Spacer(Modifier.width(16.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    info()
                    Spacer(Modifier.height(gap))
                    transport()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 14.dp,
                    end = env.insets.end + 14.dp,
                    top = env.insets.top + 8.dp,
                    bottom = env.insets.bottom + 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxWidth()) {
                    BoomboxDeck(env, Modifier.fillMaxSize(), seek.fraction, spin, phase)
                }
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun BoomboxDeck(
    env: SkinEnv,
    modifier: Modifier,
    fraction: Float,
    spin: () -> Float,
    phase: () -> Float,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.95f, 420.dp)
        val h = w / 1.95f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawBoomboxBody(spin(), phase()) }
            // Album art inside the cassette window label.
            Box(
                Modifier
                    .offset(x = w * 0.385f, y = h * 0.375f)
                    .size(w * 0.23f, h * 0.19f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF101010)),
            ) {
                SongArtwork(
                    artworkUri = env.track.artworkUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Canvas(Modifier.fillMaxSize()) { drawBoomboxWindowGlass(fraction, spin()) }
            SkinKicker(
                text = "RYTHM",
                color = Color(0xFFE8EAEC),
                letterSpacing = 2.4f,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = h * 0.235f),
            )
        }
    }
}

private fun DrawScope.drawBoomboxBody(angle: Float, phase: Float) {
    val w = size.width
    val h = size.height

    // Carrying handle behind the body.
    val handlePath = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * 0.27f, h * 0.20f)
        cubicTo(w * 0.29f, h * 0.02f, w * 0.71f, h * 0.02f, w * 0.73f, h * 0.20f)
    }
    drawPath(
        handlePath,
        color = Color(0xFF0C0D0E),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        handlePath,
        color = Color(0xFF4B4F53),
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Body shadow + shell.
    val bodyLeft = w * 0.035f
    val bodyTop = h * 0.16f
    val bodyWidth = w * 0.93f
    val bodyHeight = h * 0.80f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.5f),
        topLeft = Offset(bodyLeft, bodyTop + 3.dp.toPx()),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3A3D41), Color(0xFF1C1E21), Color(0xFF0D0E10))),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF6C7177).copy(alpha = 0.65f),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.28f),
        start = Offset(bodyLeft + 6.dp.toPx(), bodyTop + 2.dp.toPx()),
        end = Offset(bodyLeft + bodyWidth - 6.dp.toPx(), bodyTop + 2.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
    )

    // Dual speakers with bass-reactive dust caps.
    for ((index, xFraction) in listOf(0.185f, 0.815f).withIndex()) {
        val center = Offset(w * xFraction, bodyTop + bodyHeight * 0.56f)
        val radius = h * 0.27f
        val pulse = 1f + 0.035f * kotlin.math.sin(Math.toRadians((phase * 360.0 + index * 40.0))).toFloat() +
            0.015f * kotlin.math.sin(Math.toRadians((phase * 720.0).toDouble())).toFloat()
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFF4C5055), Color(0xFF1E2023), Color(0xFF0A0B0C))),
            radius = radius,
            center = center,
        )
        drawCircle(color = Color(0xFF80868C), radius = radius, center = center, style = Stroke(width = 2.4.dp.toPx()))
        drawCircle(color = Color(0xFF232528), radius = radius * 0.88f, center = center)
        // Grille concentric rings.
        for (i in 1..4) {
            drawCircle(
                color = Color(0xFF3B3F43),
                radius = radius * (0.88f - i * 0.14f),
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        // Pulsing cone + dust cap.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF3A3D40), Color(0xFF141517)),
                center = center,
                radius = radius * 0.42f * pulse,
            ),
            radius = radius * 0.42f * pulse,
            center = center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF8E9499), Color(0xFF2E3134), Color(0xFF101112)),
                center = Offset(center.x - radius * 0.08f, center.y - radius * 0.10f),
                radius = radius * 0.20f,
            ),
            radius = radius * 0.17f * pulse,
            center = center,
        )
        drawCircle(color = Color(0xFF5E6368), radius = radius * 0.88f, center = center, style = Stroke(width = 0.6.dp.toPx()))
    }

    // Centre cassette bay.
    val bayLeft = w * 0.34f
    val bayTop = h * 0.34f
    val bayWidth = w * 0.32f
    val bayHeight = h * 0.30f
    drawRoundRect(
        color = Color(0xFF08090A),
        topLeft = Offset(bayLeft, bayTop),
        size = Size(bayWidth, bayHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF6C7177),
        topLeft = Offset(bayLeft, bayTop),
        size = Size(bayWidth, bayHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )

    // Small red LED strip above the bay.
    drawRoundRect(
        color = Color(0xFF1C0B09),
        topLeft = Offset(w * 0.395f, h * 0.265f),
        size = Size(w * 0.21f, h * 0.045f),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    for (i in 0 until 8) {
        drawRoundRect(
            color = Color(0xFFFF4D3D).copy(alpha = if (i % 2 == 0) 0.85f else 0.35f),
            topLeft = Offset(w * 0.405f + i * w * 0.023f, h * 0.278f),
            size = Size(w * 0.014f, h * 0.018f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }

    // Corner screws.
    for (pos in listOf(
        Offset(bodyLeft + 8.dp.toPx(), bodyTop + 8.dp.toPx()),
        Offset(bodyLeft + bodyWidth - 8.dp.toPx(), bodyTop + 8.dp.toPx()),
        Offset(bodyLeft + 8.dp.toPx(), bodyTop + bodyHeight - 8.dp.toPx()),
        Offset(bodyLeft + bodyWidth - 8.dp.toPx(), bodyTop + bodyHeight - 8.dp.toPx()),
    )) {
        drawCircle(Color(0xFF6D7176), radius = 2.dp.toPx(), center = pos)
        drawCircle(Color(0xFF232528), radius = 2.dp.toPx(), center = pos, style = Stroke(width = 0.6.dp.toPx()))
    }
}

private fun DrawScope.drawBoomboxWindowGlass(fraction: Float, angle: Float) {
    val w = size.width
    val h = size.height
    val bayLeft = w * 0.34f
    val bayTop = h * 0.34f
    val bayWidth = w * 0.32f
    val bayHeight = h * 0.30f

    // Glass reflection.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Transparent),
            start = Offset(bayLeft, bayTop),
            end = Offset(bayLeft + bayWidth, bayTop + bayHeight),
        ),
        topLeft = Offset(bayLeft, bayTop),
        size = Size(bayWidth, bayHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    // Reels over the label art.
    val reelY = h * 0.485f
    val leftCenter = Offset(w * 0.405f, reelY)
    val rightCenter = Offset(w * 0.595f, reelY)
    val maxPack = w * 0.032f
    val minPack = w * 0.014f
    drawCircle(Color(0xFF241710).copy(alpha = 0.85f), radius = lerpF(maxPack, minPack, fraction), center = leftCenter)
    drawCircle(Color(0xFF241710).copy(alpha = 0.85f), radius = lerpF(minPack, maxPack, fraction), center = rightCenter)
    for (center in listOf(leftCenter, rightCenter)) {
        drawCircle(Color(0xFFF1EADC), radius = w * 0.013f, center = center)
        rotate(degrees = angle, pivot = center) {
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0)
                val dx = kotlin.math.cos(a).toFloat()
                val dy = kotlin.math.sin(a).toFloat()
                drawLine(
                    color = Color(0xFF6A5F4F),
                    start = Offset(center.x + dx * w * 0.004f, center.y + dy * w * 0.004f),
                    end = Offset(center.x + dx * w * 0.011f, center.y + dy * w * 0.011f),
                    strokeWidth = 0.9.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(Color(0xFF231C15), radius = w * 0.004f, center = center)
    }
}

// ---------------------------------------------------------------------------------------------
// 4. Compact Disc (Discman)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun DiscSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 4200)
    val lcdBg = Color(0xFF0D1A15)
    val lcdInk = Color(0xFF9EF0B8)
    val lcdDim = Color(0xFF5F9E75)
    val silver = Color(0xFFC9D2D9)
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (compact) 16.sp else 19.sp,
        lineHeight = if (compact) 20.sp else 24.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF152026), border = Color(0xFF2B3A43))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("COMPACT DISC · 1 BIT", Color(0xFF8AA0AC))
                SkinKicker("44.1 kHz · STEREO", lcdInk)
            }
            SkinSleepButton(env, background = Color(0xFF152026), border = Color(0xFF2B3A43))
        }
    }
    val lcd: @Composable () -> Unit = {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(lcdBg)
                .border(1.dp, Color(0xFF45535C), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            SkinTrackTitleRow(
                env = env,
                titleColor = lcdInk,
                subtitleColor = lcdDim,
                actionTint = lcdInk,
                activeTint = CinemaTokens.Coral,
                titleStyle = titleStyle,
                subtitleStyle = TextStyle(
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                ),
            )
            SkinSeekCanvas(
                fraction = seek.fraction,
                onValueChange = seek.onValueChange,
                onValueChangeFinished = seek.onValueChangeFinished,
                enabled = seek.enabled,
                label = stringResource(R.string.seek_track_position),
                modifier = Modifier.fillMaxWidth(),
                height = 18.dp,
            ) { fraction, pressed ->
                val y = size.height / 2f
                val h = (if (pressed) 4.dp else 3.dp).toPx()
                drawRect(Color(0xFF24392F), Offset(0f, y - h / 2f), Size(size.width, h))
                drawRect(lcdInk, Offset(0f, y - h / 2f), Size(size.width * fraction, h))
                drawRect(lcdInk, Offset(size.width * fraction - 1.dp.toPx(), y - 6.dp.toPx()), Size(2.dp.toPx(), 12.dp.toPx()))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(skinTime(seek.shownMs, true), color = lcdInk, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
                Text(if (seek.durationMs > 0L) skinTime(seek.durationMs, true) else "--:--", color = lcdDim, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
            }
        }
    }
    val transport: @Composable () -> Unit = {
                Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiscRoundButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                onClick = env.actions.toggleShuffle,
                active = env.track.shuffle,
                accent = CinemaTokens.Coral,
            )
            DiscRoundButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                accent = CinemaTokens.Coral,
            )
            SkinPlayButton(
                playing = env.track.playing,
                onClick = env.actions.playPause,
                size = if (compact) 44.dp else 52.dp,
                background = androidx.compose.ui.graphics.SolidColor(silver),
                contentColor = Color(0xFF122028),
                border = Color.White.copy(alpha = 0.6f),
                iconSize = if (compact) 22.dp else 26.dp,
                elevation = 4.dp,
            )
            DiscRoundButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                accent = CinemaTokens.Coral,
            )
            DiscRoundButton(
                icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(repeatStateLabel(env.track)),
                onClick = env.actions.cycleRepeat,
                active = env.track.repeatOn,
                accent = CinemaTokens.Coral,
            )
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF101B21),
            border = Color(0xFF25343D),
            accent = lcdInk,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0C161C), Color(0xFF05090C))))) {
        if (env.isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 18.dp,
                    end = env.insets.end + 18.dp,
                    top = env.insets.top + 6.dp,
                    bottom = env.insets.bottom + 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxHeight()) {
                    DiscHero(env, Modifier.fillMaxSize(), spin)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    lcd()
                    Spacer(Modifier.height(gap))
                    transport()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 16.dp,
                    end = env.insets.end + 16.dp,
                    top = env.insets.top + 8.dp,
                    bottom = env.insets.bottom + 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxWidth()) {
                    DiscHero(env, Modifier.fillMaxSize(), spin)
                }
                Spacer(Modifier.height(gap))
                lcd()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun DiscRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                brush = Brush.verticalGradient(
                    if (active) {
                        listOf(accent, accent.copy(alpha = 0.72f))
                    } else {
                        listOf(Color(0xFFD5DDE3), Color(0xFF8C98A1))
                    },
                ),
                shape = CircleShape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF142027) else Color(0xFF17232B),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun DiscHero(env: SkinEnv, modifier: Modifier, spin: () -> Float) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth * 0.86f, maxHeight * 0.94f, 300.dp)
        Box(Modifier.size(d), contentAlignment = Alignment.Center) {
            // Ambient glow under the disc.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(CinemaTokens.Coral.copy(alpha = 0.18f), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.62f,
                    ),
                    radius = size.minDimension * 0.62f,
                    center = center,
                )
            }
            // The spinning disc (lacquer, rainbow, label art, spindle hole).
            Box(
                Modifier
                    .size(d)
                    .graphicsLayer { rotationZ = spin() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) { drawCompactDisc() }
                Box(
                    Modifier
                        .size(d * 0.31f)
                        .clip(CircleShape)
                        .background(Color(0xFFDDE4E9)),
                ) {
                    SongArtwork(
                        artworkUri = env.track.artworkUri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    Modifier
                        .size(d * 0.31f)
                        .clip(CircleShape)
                        .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape),
                )
                Box(
                    Modifier
                        .size(d * 0.075f)
                        .clip(CircleShape)
                        .background(Color(0xFF10161A))
                        .border(1.5.dp, Color(0xFFB9C4CC), CircleShape),
                )
            }
            // Fixed studio highlight, stays still while the disc turns.
            Canvas(Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.White.copy(alpha = 0.35f),
                    startAngle = 205f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.025f, size.height * 0.025f),
                    size = Size(size.width * 0.95f, size.height * 0.95f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun DrawScope.drawCompactDisc() {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)

    // Soft contact shadow.
    drawCircle(Color.Black.copy(alpha = 0.40f), radius = radius * 0.99f, center = center + Offset(0f, radius * 0.035f))
    // Silver polycarbonate base.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF4F8FA), Color(0xFFD3DBE1), Color(0xFFA5B0B9), Color(0xFF727E88)),
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.38f),
            radius = radius * 1.5f,
        ),
        radius = radius,
        center = center,
    )
    // Iridescent rainbow sweep.
    drawCircle(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFFF7AB6).copy(alpha = 0.42f),
                Color(0xFFFFD36E).copy(alpha = 0.36f),
                Color(0xFF7DFFB2).copy(alpha = 0.36f),
                Color(0xFF6EC8FF).copy(alpha = 0.42f),
                Color(0xFFB48CFF).copy(alpha = 0.36f),
                Color.Transparent,
            ),
            center = center,
        ),
        radius = radius,
        center = center,
    )
    // Soften the outer edge and add the clear rim.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0xFFBFC9D1).copy(alpha = 0.35f), Color(0xFF46515A).copy(alpha = 0.55f)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(color = Color.White.copy(alpha = 0.70f), radius = radius * 0.992f, center = center, style = Stroke(width = 1.4.dp.toPx()))
    drawCircle(color = Color(0xFF5B6771).copy(alpha = 0.8f), radius = radius * 0.978f, center = center, style = Stroke(width = 0.8.dp.toPx()))
    // Track rings.
    for (i in 0 until 7) {
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = radius * (0.40f + i * 0.08f),
            center = center,
            style = Stroke(width = 0.6.dp.toPx()),
        )
    }
    // Mirror band and hub ring.
    drawCircle(color = Color.White.copy(alpha = 0.22f), radius = radius * 0.36f, center = center, style = Stroke(width = radius * 0.035f))
    drawCircle(color = Color(0xFF5A6670).copy(alpha = 0.8f), radius = radius * 0.335f, center = center, style = Stroke(width = 1.dp.toPx()))
}

// ---------------------------------------------------------------------------------------------
// 5. Reel to Reel
// ---------------------------------------------------------------------------------------------

@Composable
internal fun ReelSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 6400)
    val amber = CinemaTokens.Coral
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 19.sp else 23.sp,
        lineHeight = if (compact) 23.sp else 28.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF231E19), border = Color(0xFF3E352C))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("REEL TO REEL · 1/4 TAPE", Color(0xFFA29688))
                SkinKicker("7.5 IPS · HALF TRACK", amber)
            }
            SkinSleepButton(env, background = Color(0xFF231E19), border = Color(0xFF3E352C))
        }
    }
    val info: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFF3ECE1),
                subtitleColor = Color(0xFFA29688),
                actionTint = Color(0xFFE8DFD2),
                activeTint = amber,
                titleStyle = titleStyle,
            )
            Spacer(Modifier.height(2.dp))
            HardwareSeekRow(
                env = env,
                seek = seek,
                accent = amber,
                trackColor = Color(0xFF332C25),
                thumbColor = Color(0xFFFFF3E0),
                ticks = true,
            )
            HardwareTimeRow(seek = seek, accent = amber, muted = Color(0xFFA29688))
        }
    }
    val transport: @Composable () -> Unit = {
        HardwareTransport(
            env = env,
            accent = amber,
            faceTop = Color(0xFF3D352D),
            faceBottom = Color(0xFF211C17),
            ink = Color(0xFFEDE3D4),
        )
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF17130F),
            border = Color(0xFF322A22),
            accent = amber,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF16110D), Color(0xFF080605))))) {
        if (env.isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 18.dp,
                    end = env.insets.end + 18.dp,
                    top = env.insets.top + 6.dp,
                    bottom = env.insets.bottom + 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinHeroSwipe(env, Modifier.weight(1.2f).fillMaxHeight()) {
                    ReelDeck(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    info()
                    Spacer(Modifier.height(gap))
                    transport()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(
                    start = env.insets.start + 16.dp,
                    end = env.insets.end + 16.dp,
                    top = env.insets.top + 8.dp,
                    bottom = env.insets.bottom + 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                Spacer(Modifier.height(gap))
                SkinHeroSwipe(env, Modifier.weight(1f).fillMaxWidth()) {
                    ReelDeck(env, Modifier.fillMaxSize(), seek.fraction, spin)
                }
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun ReelDeck(
    env: SkinEnv,
    modifier: Modifier,
    fraction: Float,
    spin: () -> Float,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.42f, 380.dp)
        val h = w / 1.42f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawReelDeck(fraction, spin()) }
            // Counter display between the reels.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = h * 0.10f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF0C0907))
                    .border(1.dp, Color(0xFF453B30), RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "% 04d".format((env.track.songId % 10000L).toInt()),
                    color = CinemaTokens.Coral,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

private fun DrawScope.drawReelDeck(fraction: Float, angle: Float) {
    val w = size.width
    val h = size.height

    // Deck plate.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.5f),
        topLeft = Offset(w * 0.03f, h * 0.04f),
        size = Size(w * 0.94f, h * 0.90f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF332D26), Color(0xFF1D1814), Color(0xFF120E0B))),
        topLeft = Offset(w * 0.03f, h * 0.04f),
        size = Size(w * 0.94f, h * 0.90f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    // Brushed panel lines.
    var y = h * 0.08f
    while (y < h * 0.92f) {
        drawLine(
            color = Color.White.copy(alpha = 0.025f),
            start = Offset(w * 0.05f, y),
            end = Offset(w * 0.95f, y),
            strokeWidth = 0.7.dp.toPx(),
        )
        y += 3.dp.toPx()
    }
    drawRoundRect(
        color = Color(0xFF54493D).copy(alpha = 0.7f),
        topLeft = Offset(w * 0.03f, h * 0.04f),
        size = Size(w * 0.94f, h * 0.90f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )

    val leftCenter = Offset(w * 0.275f, h * 0.43f)
    val rightCenter = Offset(w * 0.725f, h * 0.43f)
    val reelRadius = h * 0.29f

    // Tape path: reel -> guide rollers -> head block.
    val tapeColor = Color(0xFF3A2516)
    val leftRoller = Offset(w * 0.36f, h * 0.80f)
    val rightRoller = Offset(w * 0.64f, h * 0.80f)
    drawLine(tapeColor, Offset(leftCenter.x - reelRadius * 0.15f, leftCenter.y + reelRadius * 0.96f), leftRoller, 2.4.dp.toPx(), cap = StrokeCap.Round)
    drawLine(tapeColor, leftRoller, Offset(w * 0.455f, h * 0.865f), 2.4.dp.toPx(), cap = StrokeCap.Round)
    drawLine(tapeColor, Offset(w * 0.545f, h * 0.865f), rightRoller, 2.4.dp.toPx(), cap = StrokeCap.Round)
    drawLine(tapeColor, rightRoller, Offset(rightCenter.x + reelRadius * 0.15f, rightCenter.y + reelRadius * 0.96f), 2.4.dp.toPx(), cap = StrokeCap.Round)

    // Guide rollers.
    for (roller in listOf(leftRoller, rightRoller)) {
        drawCircle(Color(0xFF1A1512), radius = 6.dp.toPx(), center = roller)
        drawCircle(Color(0xFFB8AB9B), radius = 6.dp.toPx(), center = roller, style = Stroke(width = 1.2.dp.toPx()))
        drawCircle(Color(0xFF6E6357), radius = 2.dp.toPx(), center = roller)
    }
    // Head block.
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFB9B0A4), Color(0xFF6A6157))),
        topLeft = Offset(w * 0.455f, h * 0.835f),
        size = Size(w * 0.09f, h * 0.115f),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF2E2822),
        topLeft = Offset(w * 0.472f, h * 0.855f),
        size = Size(w * 0.056f, h * 0.04f),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
    )

    drawReel(leftCenter, reelRadius, angle, lerpF(0.92f, 0.36f, fraction))
    drawReel(rightCenter, reelRadius, angle * 0.82f, lerpF(0.36f, 0.92f, fraction))

    // Corner screws.
    for ((i, pos) in listOf(
        Offset(w * 0.07f, h * 0.10f),
        Offset(w * 0.93f, h * 0.10f),
        Offset(w * 0.07f, h * 0.88f),
        Offset(w * 0.93f, h * 0.88f),
    ).withIndex()) {
        drawScrewHead(pos, radius = 3.dp.toPx(), slotAngleRad = 0.9f + i * 0.8f, tint = Color(0xFFA99F92))
    }

    // Realism pass: anodised deck brushing, powder grain, plate gloss and depth shading.
    val reelTopLeft = Offset(w * 0.03f, h * 0.04f)
    val reelSize = Size(w * 0.94f, h * 0.90f)
    val reelCorner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
    drawSkinBrushed(
        bounds = androidx.compose.ui.geometry.Rect(reelTopLeft, reelSize),
        seed = 13, vertical = false, lines = 90, alpha = 0.07f,
    )
    drawSkinSpeckle(17, 240, 0.05f, androidx.compose.ui.geometry.Rect(reelTopLeft, reelSize))
    drawSkinGloss(reelTopLeft, reelSize, reelCorner, alpha = 0.11f)
    drawSkinVignette(0.30f)
}

private fun DrawScope.drawReel(center: Offset, radius: Float, angle: Float, pack: Float) {
    // Tape pack with wound-layer rings and a soft sheen.
    drawCircle(Color(0xFF2B1B11), radius = radius * pack, center = center)
    for (ring in 1..6) {
        drawCircle(
            color = if (ring % 2 == 0) Color(0xFF4A2E1C).copy(alpha = 0.35f) else Color(0xFF160D08).copy(alpha = 0.35f),
            radius = radius * pack * (ring / 6.4f),
            center = center,
            style = Stroke(width = 0.7.dp.toPx()),
        )
    }
    drawArc(
        color = Color.White.copy(alpha = 0.09f),
        startAngle = 205f, sweepAngle = 75f, useCenter = false,
        topLeft = Offset(center.x - radius * pack * 0.93f, center.y - radius * pack * 0.93f),
        size = Size(radius * pack * 1.86f, radius * pack * 1.86f),
        style = Stroke(width = radius * 0.07f),
    )
    drawCircle(Color(0xFF3C2718), radius = radius * pack * 0.94f, center = center, style = Stroke(width = 0.8.dp.toPx()))
    drawCircle(Color(0xFF2B1B11), radius = radius * 0.32f, center = center)
    // Outer aluminium flange ring.
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFE0DBD4), Color(0xFF938B82), Color(0xFF4F4841)),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.12f),
    )
    drawCircle(Color(0xFF2A2520).copy(alpha = 0.7f), radius = radius * 0.94f, center = center, style = Stroke(width = 0.8.dp.toPx()))
    // Three machined spokes.
    rotate(degrees = angle, pivot = center) {
        for (i in 0 until 3) {
            val a = Math.toRadians((i * 120.0 - 90.0))
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            drawLine(
                color = Color(0xFFA69E94),
                start = Offset(center.x + dx * radius * 0.20f, center.y + dy * radius * 0.20f),
                end = Offset(center.x + dx * radius * 0.90f, center.y + dy * radius * 0.90f),
                strokeWidth = radius * 0.15f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFE3DDD5),
                start = Offset(center.x + dx * radius * 0.22f, center.y + dy * radius * 0.22f),
                end = Offset(center.x + dx * radius * 0.88f, center.y + dy * radius * 0.88f),
                strokeWidth = radius * 0.045f,
                cap = StrokeCap.Round,
            )
        }
    }
    // Hub.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF2EEE8), Color(0xFF9D958B), Color(0xFF4A443E)),
            center = Offset(center.x - radius * 0.06f, center.y - radius * 0.08f),
            radius = radius * 0.26f,
        ),
        radius = radius * 0.24f,
        center = center,
    )
    drawCircle(Color(0xFF2B2520), radius = radius * 0.24f, center = center, style = Stroke(width = 1.dp.toPx()))
    drawCircle(Color(0xFF171310), radius = radius * 0.10f, center = center)
    drawCircle(Color(0xFF6B6258), radius = radius * 0.10f, center = center, style = Stroke(width = 0.8.dp.toPx()))
}
