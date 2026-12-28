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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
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

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

// ---------------------------------------------------------------------------------------------
// 6. Tube Radio
// ---------------------------------------------------------------------------------------------

@Composable
internal fun RadioSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val phase = rememberSkinPhase(env.track.playing, 1600)
    val amber = Color(0xFFFFC46B)
    val coral = CinemaTokens.Coral
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 18.sp else 21.sp,
        lineHeight = if (compact) 22.sp else 26.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, tint = Color(0xFFEBD9BC), background = Color(0xFF2B1B12), border = Color(0xFF5A3B24))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("TUBE RADIO · AM/FM", Color(0xFFC9A26B))
                SkinKicker("VALVE · STEREO", amber)
            }
            SkinSleepButton(env, tint = Color(0xFFEBD9BC), background = Color(0xFF2B1B12), border = Color(0xFF5A3B24))
        }
    }
    val stationPlate: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFFF0E2C4))
                .border(1.dp, Color(0xFF8A6A3E), RoundedCornerShape(6.dp))
                .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SkinKicker("NOW TUNED TO", Color(0xFF8A6A3E), letterSpacing = 1.2f)
                Spacer(Modifier.height(2.dp))
                SkinTrackTitleRow(
                    env = env,
                    titleColor = Color(0xFF2A1B0F),
                    subtitleColor = Color(0xFF6B4A2A),
                    actionTint = Color(0xFF4A3018),
                    activeTint = Color(0xFFB4452A),
                    titleStyle = titleStyle,
                    subtitleStyle = TextStyle(
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    ),
                )
            }
        }
    }
    val transport: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrassRoundButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                onClick = env.actions.toggleShuffle,
                active = env.track.shuffle,
                accent = coral,
            )
            BrassRoundButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                accent = coral,
            )
            SkinPlayButton(
                playing = env.track.playing,
                onClick = env.actions.playPause,
                size = if (compact) 46.dp else 54.dp,
                background = androidx.compose.ui.graphics.SolidColor(Color(0xFFD8B06A)),
                contentColor = Color(0xFF2A1808),
                border = Color(0xFF7A5624),
                iconSize = if (compact) 22.dp else 26.dp,
                elevation = 5.dp,
            )
            BrassRoundButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                accent = coral,
            )
            BrassRoundButton(
                icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(repeatStateLabel(env.track)),
                onClick = env.actions.cycleRepeat,
                active = env.track.repeatOn,
                accent = coral,
            )
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF1D130C),
            border = Color(0xFF3E2A1B),
            textColor = Color(0xFFF0E2C4),
            accent = amber,
            compact = compact,
        )
    }

    val radioTap = skinHeroTapModifier(env)
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF150E09), Color(0xFF070403))))) {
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
                Box(Modifier.weight(1.05f).fillMaxHeight().then(radioTap), contentAlignment = Alignment.Center) {
                    RadioCabinet(env, Modifier.fillMaxSize(), seek, phase)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    stationPlate()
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
                Box(Modifier.weight(1f).fillMaxWidth().then(radioTap), contentAlignment = Alignment.Center) {
                    RadioCabinet(env, Modifier.fillMaxSize(), seek, phase)
                }
                Spacer(Modifier.height(gap))
                stationPlate()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun BrassRoundButton(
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
                        listOf(Color(0xFFE7C78E), Color(0xFF8B6A38), Color(0xFF5E4522))
                    },
                ),
                shape = CircleShape,
            )
            .border(1.dp, Color(0xFFF4DFB6).copy(alpha = 0.55f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF2A1808) else Color(0xFF2A1B0C),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun RadioCabinet(
    env: SkinEnv,
    modifier: Modifier,
    seek: SkinSeek,
    phase: () -> Float,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.20f, 330.dp)
        val h = w / 1.20f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawRadioCabinet(phase()) }
            // Illuminated tuning dial (drag to seek) laid over the dial glass.
            Box(
                modifier = Modifier
                    .offset(x = w * 0.10f, y = h * 0.135f)
                    .size(w * 0.80f, h * 0.23f),
            ) {
                SkinSeekCanvas(
                    fraction = seek.fraction,
                    onValueChange = seek.onValueChange,
                    onValueChangeFinished = seek.onValueChangeFinished,
                    enabled = seek.enabled,
                    label = stringResource(R.string.seek_track_position),
                    modifier = Modifier.fillMaxSize(),
                ) { fraction, pressed ->
                    val baseY = size.height * 0.80f
                    // Dial tick scale.
                    for (i in 0..20) {
                        val x = size.width * (0.06f + i * 0.88f / 20f)
                        val major = i % 4 == 0
                        drawLine(
                            color = Color(0xFF3A2410).copy(alpha = 0.8f),
                            start = Offset(x, baseY - (if (major) 7.dp else 4.dp).toPx()),
                            end = Offset(x, baseY),
                            strokeWidth = (if (major) 1.2.dp else 0.7.dp).toPx(),
                        )
                    }
                    drawLine(
                        color = Color(0xFF3A2410).copy(alpha = 0.85f),
                        start = Offset(size.width * 0.05f, baseY),
                        end = Offset(size.width * 0.95f, baseY),
                        strokeWidth = 1.dp.toPx(),
                    )
                    // Glowing red needle at the current position.
                    val needleX = size.width * (0.06f + fraction * 0.88f)
                    val topY = size.height * 0.08f
                    drawLine(
                        color = Color(0xFFD9412B).copy(alpha = 0.25f),
                        start = Offset(needleX, topY),
                        end = Offset(needleX, baseY + 3.dp.toPx()),
                        strokeWidth = (if (pressed) 5.dp else 3.4.dp).toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color(0xFFE04A30),
                        start = Offset(needleX, topY),
                        end = Offset(needleX, baseY + 3.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (freq in listOf("88", "94", "98", "104", "108")) {
                        Text(
                            text = freq,
                            color = Color(0xFF3A2410).copy(alpha = 0.85f),
                            fontFamily = SpaceMonoFamily,
                            fontSize = 7.sp,
                        )
                    }
                }
                Text(
                    text = "FM",
                    color = Color(0xFF3A2410).copy(alpha = 0.9f),
                    fontFamily = SpaceMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 3.dp),
                )
            }
            Column(
                Modifier
                    .offset(x = w * 0.66f, y = h * 0.665f)
                    .width(w * 0.26f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (env.track.playing) "ON AIR" else "TUNED",
                    color = if (env.track.playing) Color(0xFF8FFF9E) else Color(0xFF7A6A52),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 7.sp,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

private fun DrawScope.drawRadioCabinet(phase: Float) {
    val w = size.width
    val h = size.height
    val bodyLeft = w * 0.03f
    val bodyTop = h * 0.04f
    val bodyWidth = w * 0.94f
    val bodyHeight = h * 0.92f
    val topRadius = h * 0.30f

    // Shadow.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(bodyLeft, bodyTop + 4.dp.toPx()),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(topRadius, topRadius),
    )
    // Mahogany cabinet.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF6B3A1E), Color(0xFF44210F), Color(0xFF28120A)),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(topRadius, topRadius),
    )
    // Wood grain arcs.
    for (i in 0 until 7) {
        val yOffset = bodyTop + bodyHeight * (0.18f + i * 0.11f)
        val path = Path().apply {
            moveTo(bodyLeft + 6.dp.toPx(), yOffset)
            cubicTo(
                w * 0.30f, yOffset - h * 0.035f,
                w * 0.70f, yOffset + h * 0.035f,
                bodyLeft + bodyWidth - 6.dp.toPx(), yOffset - h * 0.01f,
            )
        }
        drawPath(path, color = Color.Black.copy(alpha = 0.16f), style = Stroke(width = 1.2.dp.toPx()))
    }
    // Realism pass: figured mahogany grain, open-pore speckle, lacquer sheen clipped to the arch.
    val cabCorner = CornerRadius(topRadius, topRadius)
    val cabRect = Rect(bodyLeft, bodyTop, bodyLeft + bodyWidth, bodyTop + bodyHeight)
    val cabPath = Path().apply { addRoundRect(RoundRect(cabRect, cabCorner)) }
    clipPath(cabPath) {
        drawWoodGrain(cabRect, seed = 31, dark = Color(0xFF190A04), light = Color(0xFFBB7D4B), horizontal = true, lines = 44, knots = 3)
        drawSkinSpeckle(33, 300, 0.05f, cabRect)
        drawSkinGloss(Offset(bodyLeft, bodyTop), Size(bodyWidth, bodyHeight), cabCorner, alpha = 0.17f)
        drawSkinVignette(0.28f)
    }
    drawRoundRect(
        color = Color(0xFFC79655).copy(alpha = 0.40f),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(topRadius, topRadius),
        style = Stroke(width = 1.4.dp.toPx()),
    )

    // Dial glass (amber backlight).
    val dialLeft = w * 0.10f
    val dialTop = h * 0.135f
    val dialWidth = w * 0.80f
    val dialHeight = h * 0.23f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFFE6B0), Color(0xFFE3AD58), Color(0xFF9C6626))),
        topLeft = Offset(dialLeft, dialTop),
        size = Size(dialWidth, dialHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF3D2).copy(alpha = 0.65f), Color.Transparent),
            center = Offset(dialLeft + dialWidth * 0.5f, dialTop + dialHeight * 0.35f),
            radius = dialWidth * 0.6f,
        ),
        topLeft = Offset(dialLeft, dialTop),
        size = Size(dialWidth, dialHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF3A2410),
        topLeft = Offset(dialLeft, dialTop),
        size = Size(dialWidth, dialHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 2.dp.toPx()),
    )
    // Glass reflection.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
            start = Offset(dialLeft, dialTop),
            end = Offset(dialLeft + dialWidth * 0.6f, dialTop + dialHeight),
        ),
        topLeft = Offset(dialLeft, dialTop),
        size = Size(dialWidth, dialHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawGlassStreak(
        Offset(dialLeft, dialTop), Size(dialWidth, dialHeight),
        CornerRadius(6.dp.toPx(), 6.dp.toPx()), alpha = 0.22f,
    )

    // Speaker grille cloth (arched panel).
    val grilleLeft = w * 0.09f
    val grilleTop = h * 0.43f
    val grilleWidth = w * 0.52f
    val grilleHeight = h * 0.47f
    drawRoundRect(
        color = Color(0xFF3E2A18),
        topLeft = Offset(grilleLeft - 3.dp.toPx(), grilleTop - 3.dp.toPx()),
        size = Size(grilleWidth + 6.dp.toPx(), grilleHeight + 6.dp.toPx()),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFBE8F52), Color(0xFF8E6432), Color(0xFF63421D))),
        topLeft = Offset(grilleLeft, grilleTop),
        size = Size(grilleWidth, grilleHeight),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    // Woven cloth texture.
    var x = grilleLeft + 3.dp.toPx()
    while (x < grilleLeft + grilleWidth - 2.dp.toPx()) {
        drawLine(
            color = Color.Black.copy(alpha = 0.10f),
            start = Offset(x, grilleTop + 2.dp.toPx()),
            end = Offset(x, grilleTop + grilleHeight - 2.dp.toPx()),
            strokeWidth = 0.8.dp.toPx(),
        )
        x += 4.dp.toPx()
    }
    var y = grilleTop + 3.dp.toPx()
    while (y < grilleTop + grilleHeight - 2.dp.toPx()) {
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(grilleLeft + 2.dp.toPx(), y),
            end = Offset(grilleLeft + grilleWidth - 2.dp.toPx(), y),
            strokeWidth = 0.7.dp.toPx(),
        )
        y += 4.dp.toPx()
    }
    // Realism pass: dense woven cloth with dome shading and thread speckle.
    drawFabricWeave(
        Rect(grilleLeft, grilleTop, grilleLeft + grilleWidth, grilleTop + grilleHeight),
        cell = 4.dp.toPx(), alpha = 0.13f,
    )
    // Grille medallion.
    val medallion = Offset(grilleLeft + grilleWidth * 0.5f, grilleTop + grilleHeight * 0.5f)
    drawCircle(Color(0xFF2E1C0D).copy(alpha = 0.55f), radius = grilleHeight * 0.22f, center = medallion)
    drawCircle(Color(0xFFD8B06A), radius = grilleHeight * 0.22f, center = medallion, style = Stroke(width = 1.6.dp.toPx()))
    drawCircle(Color(0xFFD8B06A), radius = grilleHeight * 0.13f, center = medallion, style = Stroke(width = 1.dp.toPx()))
    drawRoundRect(
        color = Color(0xFF3A2410),
        topLeft = Offset(grilleLeft - 3.dp.toPx(), grilleTop - 3.dp.toPx()),
        size = Size(grilleWidth + 6.dp.toPx(), grilleHeight + 6.dp.toPx()),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx()),
    )

    // Magic eye tube with a glowing green iris.
    val eyeCenter = Offset(w * 0.79f, h * 0.57f)
    val eyeR = w * 0.085f
    val glow = 0.55f + 0.35f * kotlin.math.abs(kotlin.math.sin(Math.toRadians((phase * 360.0)).toDouble())).toFloat()
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF7DFF9C).copy(alpha = 0.30f * glow), Color.Transparent),
            center = eyeCenter,
            radius = eyeR * 2.2f,
        ),
        radius = eyeR * 2.2f,
        center = eyeCenter,
    )
    drawCircle(Color(0xFF0B1710), radius = eyeR, center = eyeCenter)
    drawCircle(Color(0xFF8CFF9E).copy(alpha = 0.35f + 0.35f * glow), radius = eyeR * 0.72f, center = eyeCenter, style = Stroke(width = 2.dp.toPx()))
    drawCircle(Color(0xFFC8FFD0).copy(alpha = 0.6f * glow), radius = eyeR * 0.36f, center = eyeCenter)
    drawDomeHighlight(Offset(eyeCenter.x - eyeR * 0.32f, eyeCenter.y - eyeR * 0.36f), eyeR * 0.55f, alpha = 0.38f)
    drawCircle(Color(0xFF2E1C0D), radius = eyeR, center = eyeCenter, style = Stroke(width = 1.4.dp.toPx()))

    // Two bakelite knobs.
    for ((index, xf) in listOf(0.70f, 0.88f).withIndex()) {
        val center = Offset(w * xf, h * 0.80f)
        val r = w * 0.055f
        drawCircle(Color.Black.copy(alpha = 0.4f), radius = r, center = center + Offset(0f, 2.dp.toPx()))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF5A4636), Color(0xFF2C2118), Color(0xFF120D09)),
                center = Offset(center.x - r * 0.3f, center.y - r * 0.35f),
                radius = r * 1.4f,
            ),
            radius = r,
            center = center,
        )
        drawCircle(Color(0xFFC79655).copy(alpha = 0.55f), radius = r, center = center, style = Stroke(width = 1.1.dp.toPx()))
        for (t in 0 until 28) {
            val a = Math.toRadians(t * (360.0 / 28.0))
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            drawLine(
                color = Color(0xFFD8B06A).copy(alpha = 0.14f),
                start = Offset(center.x + dx * r * 0.86f, center.y + dy * r * 0.86f),
                end = Offset(center.x + dx * r * 0.99f, center.y + dy * r * 0.99f),
                strokeWidth = 1.dp.toPx(),
            )
        }
        drawDomeHighlight(Offset(center.x - r * 0.34f, center.y - r * 0.38f), r * 0.55f, alpha = 0.34f)
        rotate(degrees = if (index == 0) 40f else -30f, pivot = center) {
            drawLine(
                color = Color(0xFFD8B06A),
                start = center + Offset(0f, -r * 0.72f),
                end = center + Offset(0f, -r * 0.20f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 7. Valve Amplifier
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AmplifierSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val phase = rememberSkinPhase(env.track.playing, 950)
    val amber = Color(0xFFFFB454)
    val coral = CinemaTokens.Coral
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (compact) 16.sp else 19.sp,
        lineHeight = if (compact) 20.sp else 24.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, tint = Color(0xFFE6DDD0), background = Color(0xFF221C16), border = Color(0xFF43382C))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("VALVE AMPLIFIER · EL34", Color(0xFFB8ADA0))
                SkinKicker("CLASS A · 2 × 12 W", amber)
            }
            SkinSleepButton(env, tint = Color(0xFFE6DDD0), background = Color(0xFF221C16), border = Color(0xFF43382C))
        }
    }
    val lcd: @Composable () -> Unit = {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF120E08))
                .border(1.dp, Color(0xFF4A3D24), RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFFFC46B),
                subtitleColor = Color(0xFFB98A45),
                actionTint = Color(0xFFFFC46B),
                activeTint = coral,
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
                drawRect(Color(0xFF2E2414), Offset(0f, y - h / 2f), Size(size.width, h))
                drawRect(amber, Offset(0f, y - h / 2f), Size(size.width * fraction, h))
                drawCircle(Color(0xFFFFE1B0), radius = if (pressed) 5.dp.toPx() else 3.5.dp.toPx(), center = Offset(size.width * fraction, y))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(skinTime(seek.shownMs), color = amber, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
                Text(if (seek.durationMs > 0L) skinTime(seek.durationMs) else "--:--", color = Color(0xFFB98A45), fontFamily = SpaceMonoFamily, fontSize = 10.sp)
            }
        }
    }
    val transport: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetalRoundButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                accent = coral,
                size = if (compact) 46.dp else 52.dp,
            )
            SkinPlayButton(
                playing = env.track.playing,
                onClick = env.actions.playPause,
                size = if (compact) 46.dp else 54.dp,
                background = Brush.linearGradient(listOf(Color(0xFFE7E2DA), Color(0xFF9B9389))),
                contentColor = Color(0xFF1A1510),
                border = Color(0xFFF3EEE7).copy(alpha = 0.7f),
                iconSize = if (compact) 22.dp else 26.dp,
                elevation = 5.dp,
            )
            MetalRoundButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                accent = coral,
                size = if (compact) 46.dp else 52.dp,
            )
        }
    }
    val switches: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AmpToggle(
                label = "SHUFFLE",
                active = env.track.shuffle,
                onClick = env.actions.toggleShuffle,
                accent = coral,
                contentDescription = stringResource(R.string.shuffle),
            )
            AmpToggle(
                label = if (env.track.repeatOne) "REPEAT 1" else "REPEAT",
                active = env.track.repeatOn,
                onClick = env.actions.cycleRepeat,
                accent = coral,
                contentDescription = stringResource(repeatStateLabel(env.track)),
            )
            SkinFavouriteAction(
                env = env,
                tint = Color(0xFFE6DDD0),
                activeTint = amber,
            )
            SkinMoreAction(env = env, tint = Color(0xFFE6DDD0))
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF18130E),
            border = Color(0xFF3A2F22),
            textColor = Color(0xFFF0E8DC),
            accent = amber,
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF15100C), Color(0xFF070504))))) {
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
                Box(Modifier.weight(1.2f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    AmpPanel(Modifier.fillMaxSize(), phase)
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
                    switches()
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
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AmpPanel(Modifier.fillMaxSize(), phase)
                }
                Spacer(Modifier.height(gap))
                lcd()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                switches()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun MetalRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                brush = Brush.verticalGradient(
                    if (active) {
                        listOf(accent, accent.copy(alpha = 0.7f))
                    } else {
                        listOf(Color(0xFFE7E2DA), Color(0xFFA39B91), Color(0xFF675F56))
                    },
                ),
                shape = CircleShape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF1A1510) else Color(0xFF201A14),
            modifier = Modifier.size(19.dp),
        )
    }
}

/** Physical toggle switch with a label plate. */
@Composable
private fun AmpToggle(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    accent: Color,
    contentDescription: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Box(
            Modifier
                .size(width = 38.dp, height = 20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) accent.copy(alpha = 0.85f) else Color(0xFF2B2620))
                .border(1.dp, Color(0xFF4D4438), RoundedCornerShape(10.dp))
                .padding(2.dp),
            contentAlignment = if (active) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFF1ECE4), Color(0xFF9B9389)))),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = Color(0xFFB8ADA0),
            fontFamily = SpaceMonoFamily,
            fontSize = 7.sp,
            letterSpacing = 0.8.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AmpPanel(modifier: Modifier, phase: () -> Float) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.55f, 380.dp)
        val h = w / 1.55f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) {
                val p = phase()
                drawModernAmpPanel(
                    levelLeft = vuLevel(p, 1f),
                    levelRight = vuLevel(p, 3.7f),
                )
            }
            Text(
                text = "L",
                color = Color(0xFF3A2A16),
                fontFamily = SpaceMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                modifier = Modifier.offset(x = w * 0.135f, y = h * 0.66f),
            )
            Text(
                text = "R",
                color = Color(0xFF3A2A16),
                fontFamily = SpaceMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                modifier = Modifier.offset(x = w * 0.575f, y = h * 0.66f),
            )
            Text(
                text = "RYTHM · VALVE",
                color = Color(0xFF4A3F32),
                fontFamily = SpaceMonoFamily,
                fontSize = 8.sp,
                letterSpacing = 1.6.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = h * 0.08f),
            )
        }
    }
}

private fun DrawScope.drawAmpPanel(levelLeft: Float, levelRight: Float) {
    val w = size.width
    val h = size.height

    // Shadow.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.02f, h * 0.06f),
        size = Size(w * 0.96f, h * 0.88f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    // Walnut cheeks left and right.
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF6A3F21), Color(0xFF3C1F0F), Color(0xFF23110A))),
        topLeft = Offset(w * 0.02f, h * 0.05f),
        size = Size(w * 0.96f, h * 0.88f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
    )
    // Brushed aluminium face plate inset between the cheeks.
    val faceLeft = w * 0.075f
    val faceTop = h * 0.085f
    val faceWidth = w * 0.85f
    val faceHeight = h * 0.81f
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFE4E0D8), Color(0xFFC2BCB2), Color(0xFF938C82), Color(0xFFB7B0A6)),
        ),
        topLeft = Offset(faceLeft, faceTop),
        size = Size(faceWidth, faceHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    // Brushed hairlines.
    var y = faceTop + 2.dp.toPx()
    while (y < faceTop + faceHeight - 1.dp.toPx()) {
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(faceLeft + 2.dp.toPx(), y),
            end = Offset(faceLeft + faceWidth - 2.dp.toPx(), y),
            strokeWidth = 0.6.dp.toPx(),
        )
        y += 2.dp.toPx()
    }
    drawRoundRect(
        color = Color(0xFF4A4238).copy(alpha = 0.8f),
        topLeft = Offset(faceLeft, faceTop),
        size = Size(faceWidth, faceHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )
    // Corner screws.
    for (pos in listOf(
        Offset(faceLeft + 8.dp.toPx(), faceTop + 8.dp.toPx()),
        Offset(faceLeft + faceWidth - 8.dp.toPx(), faceTop + 8.dp.toPx()),
        Offset(faceLeft + 8.dp.toPx(), faceTop + faceHeight - 8.dp.toPx()),
        Offset(faceLeft + faceWidth - 8.dp.toPx(), faceTop + faceHeight - 8.dp.toPx()),
    )) {
        drawCircle(Color(0xFF5A5349), radius = 2.4.dp.toPx(), center = pos)
        drawCircle(Color(0xFFF0EBE3), radius = 2.4.dp.toPx(), center = pos, style = Stroke(width = 0.6.dp.toPx()))
    }

    // Two backlit VU meters.
    val meterTop = faceTop + faceHeight * 0.22f
    val meterHeight = faceHeight * 0.50f
    val meterWidth = faceWidth * 0.40f
    val leftMeter = Offset(faceLeft + faceWidth * 0.055f, meterTop)
    val rightMeter = Offset(faceLeft + faceWidth * 0.545f, meterTop)
    drawVuMeter(leftMeter, Size(meterWidth, meterHeight), levelLeft)
    drawVuMeter(rightMeter, Size(meterWidth, meterHeight), levelRight)
}

private fun DrawScope.drawVuMeter(topLeft: Offset, meterSize: Size, level: Float) {
    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    // Bezel.
    drawRoundRect(
        color = Color(0xFF2C2620),
        topLeft = topLeft,
        size = meterSize,
        cornerRadius = corner,
    )
    val inset = 3.dp.toPx()
    val face = Rect(
        topLeft.x + inset,
        topLeft.y + inset,
        topLeft.x + meterSize.width - inset,
        topLeft.y + meterSize.height - inset,
    )
    val faceCorner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    // Warm backlit cream face.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFFFF0D2), Color(0xFFF0D7A4), Color(0xFFD5B276)),
            startY = face.top,
            endY = face.bottom,
        ),
        topLeft = Offset(face.left, face.top),
        size = Size(face.width, face.height),
        cornerRadius = faceCorner,
    )
    // Face inner glow + top shadow.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
            startY = face.top,
            endY = face.top + face.height * 0.35f,
        ),
        topLeft = Offset(face.left, face.top),
        size = Size(face.width, face.height),
        cornerRadius = faceCorner,
    )
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF8E6).copy(alpha = 0.6f), Color.Transparent),
            center = Offset(face.center.x, face.top + face.height * 0.6f),
            radius = face.width * 0.6f,
        ),
        topLeft = Offset(face.left, face.top),
        size = Size(face.width, face.height),
        cornerRadius = faceCorner,
    )
    val pivot = Offset(face.center.x, face.top + face.height * 0.92f)
    val radius = face.width * 0.42f
    // Scale arc and ticks.
    val arcRect = Rect(pivot.x - radius, pivot.y - radius, pivot.x + radius, pivot.y + radius)
    drawArc(
        color = Color(0xFF3A2A16),
        startAngle = 205f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(arcRect.left, arcRect.top),
        size = Size(arcRect.width, arcRect.height),
        style = Stroke(width = 1.1.dp.toPx()),
    )
    for (i in 0..10) {
        val angle = Math.toRadians((205.0 + i * 13.0))
        val dir = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
        val inner = if (i % 2 == 0) 0.86f else 0.91f
        drawLine(
            color = if (i >= 8) Color(0xFFB3261E) else Color(0xFF3A2A16),
            start = Offset(pivot.x + dir.x * radius * inner, pivot.y + dir.y * radius * inner),
            end = Offset(pivot.x + dir.x * radius, pivot.y + dir.y * radius),
            strokeWidth = (if (i % 2 == 0) 1.4.dp else 1.dp).toPx(),
            cap = StrokeCap.Round,
        )
    }
    // Red zone arc.
    drawArc(
        color = Color(0xFFB3261E),
        startAngle = 322f,
        sweepAngle = 26f,
        useCenter = false,
        topLeft = Offset(arcRect.left, arcRect.top),
        size = Size(arcRect.width, arcRect.height),
        style = Stroke(width = 2.dp.toPx()),
    )
    // Needle swings with the music level.
    val needleAngle = 205f + 130f * level.coerceIn(0f, 1f)
    val rad = Math.toRadians(needleAngle.toDouble())
    val dir = Offset(kotlin.math.cos(rad).toFloat(), kotlin.math.sin(rad).toFloat())
    val tip = Offset(pivot.x + dir.x * radius * 0.94f, pivot.y + dir.y * radius * 0.94f)
    drawLine(
        color = Color.Black.copy(alpha = 0.25f),
        start = pivot + Offset(1.dp.toPx(), 1.5.dp.toPx()),
        end = tip + Offset(1.dp.toPx(), 1.5.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFF1E140A),
        start = pivot,
        end = tip,
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(Color(0xFF2C2218), radius = 4.dp.toPx(), center = pivot)
    drawCircle(Color(0xFFB8AB9B), radius = 1.4.dp.toPx(), center = pivot)
    // Glass reflection.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
            start = Offset(face.left, face.top),
            end = Offset(face.center.x, face.bottom),
        ),
        topLeft = Offset(face.left, face.top),
        size = Size(face.width, face.height),
        cornerRadius = faceCorner,
    )
    drawRoundRect(
        color = Color(0xFF1C1712),
        topLeft = topLeft,
        size = meterSize,
        cornerRadius = corner,
        style = Stroke(width = 1.4.dp.toPx()),
    )
}

// ---------------------------------------------------------------------------------------------
// 8. Jukebox
// ---------------------------------------------------------------------------------------------

@Composable
internal fun JukeboxSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val spin = rememberSkinSpin(env.track.playing, 5000)
    val phase = rememberSkinPhase(env.track.playing, 2600)
    val gold = Color(0xFFFFD28A)
    val red = Color(0xFFE0433A)
    val gap = if (compact) 8.dp else 13.dp
    val titleStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 17.sp else 20.sp,
        lineHeight = if (compact) 21.sp else 25.sp,
    )

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, tint = Color(0xFFFFE6C0), background = Color(0xFF2A1210), border = Color(0xFF6A3B2C))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("JUKEBOX · MODEL 50", Color(0xFFD9A66C))
                SkinKicker("45 RPM · SIDE A", red)
            }
            SkinSleepButton(env, tint = Color(0xFFFFE6C0), background = Color(0xFF2A1210), border = Color(0xFF6A3B2C))
        }
    }
    val titleCard: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFFF3E4C4))
                .border(2.dp, Color(0xFF8B2B24), RoundedCornerShape(4.dp))
                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFF3A1410),
                subtitleColor = Color(0xFF7A3A2A),
                actionTint = Color(0xFF5A1B16),
                activeTint = red,
                titleStyle = titleStyle,
                subtitleStyle = TextStyle(
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                ),
            )
        }
    }
    val seekRow: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            HardwareSeekRow(
                env = env,
                seek = seek,
                accent = gold,
                trackColor = Color(0xFF3A2018),
                thumbColor = Color(0xFFFFE6C0),
                ticks = true,
            )
            HardwareTimeRow(seek = seek, accent = gold, muted = Color(0xFF9E7A5E))
        }
    }
    val transport: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JukeboxButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                onClick = env.actions.toggleShuffle,
                active = env.track.shuffle,
                accent = red,
            )
            JukeboxButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                accent = red,
            )
            SkinPlayButton(
                playing = env.track.playing,
                onClick = env.actions.playPause,
                size = if (compact) 46.dp else 54.dp,
                background = Brush.verticalGradient(listOf(Color(0xFFFFE1A6), Color(0xFFD69A3C))),
                contentColor = Color(0xFF3A1410),
                border = Color(0xFFFFF0CF),
                iconSize = if (compact) 22.dp else 26.dp,
                elevation = 5.dp,
            )
            JukeboxButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                accent = red,
            )
            JukeboxButton(
                icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(repeatStateLabel(env.track)),
                onClick = env.actions.cycleRepeat,
                active = env.track.repeatOn,
                accent = red,
            )
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF1F0D0B),
            border = Color(0xFF53301F),
            textColor = Color(0xFFF6E6C8),
            accent = gold,
            compact = compact,
        )
    }

    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF1E0C0B), Color(0xFF090303))),
        ),
    ) {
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
                    JukeboxArch(env, Modifier.fillMaxSize(), spin, phase)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    titleCard()
                    Spacer(Modifier.height(4.dp))
                    seekRow()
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
                    JukeboxArch(env, Modifier.fillMaxSize(), spin, phase)
                }
                Spacer(Modifier.height(gap))
                titleCard()
                Spacer(Modifier.height(2.dp))
                seekRow()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun JukeboxButton(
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
                        listOf(Color(0xFFFFE7BC), Color(0xFFB8863E), Color(0xFF6B4419))
                    },
                ),
                shape = CircleShape,
            )
            .border(1.dp, Color(0xFFFFF0CF).copy(alpha = 0.55f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFFF8E8CA) else Color(0xFF3A1410),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun JukeboxArch(
    env: SkinEnv,
    modifier: Modifier,
    spin: () -> Float,
    phase: () -> Float,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth * 0.92f, maxHeight * 0.78f, 300.dp)
        val h = w / 0.78f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) { drawJukeboxCabinet(phase()) }
            // Spinning record behind the glass window.
            val recSize = w * 0.50f
            Box(
                modifier = Modifier
                    .offset(x = w * 0.5f - recSize / 2f, y = h * 0.42f - recSize / 2f)
                    .size(recSize)
                    .clip(CircleShape)
                    .background(Color(0xFF0D0707)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = spin() },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) { drawJukeboxRecord() }
                    Box(
                        Modifier
                            .fillMaxSize(0.36f)
                            .clip(CircleShape)
                            .background(Color(0xFF2B1512))
                            .border(1.5.dp, Color(0xFFE6B56B).copy(alpha = 0.8f), CircleShape)
                            .padding(2.dp),
                    ) {
                        SongArtwork(
                            artworkUri = env.track.artworkUri,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize(0.055f)
                            .clip(CircleShape)
                            .background(Color(0xFFF1DFC0)),
                    )
                }
                // Glass reflection over the record.
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                        radius = size.minDimension / 2f,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawJukeboxCabinet(phase: Float) {
    val w = size.width
    val h = size.height
    val left = w * 0.04f
    val right = w * 0.96f
    val top = h * 0.03f
    val archR = (right - left) / 2f
    val bottom = h * 0.97f
    val arch = Path().apply {
        moveTo(left, bottom)
        lineTo(left, top + archR)
        arcTo(Rect(left, top, right, top + 2f * archR), 180f, 180f, false)
        lineTo(right, bottom)
        close()
    }
    // Shadow.
    drawPath(arch, color = Color.Black.copy(alpha = 0.5f))
    // Dark cabinet body.
    drawPath(
        arch,
        brush = Brush.verticalGradient(listOf(Color(0xFF3C1916), Color(0xFF200C0A), Color(0xFF120606))),
    )
    drawPath(arch, color = Color(0xFF0C0404), style = Stroke(width = 2.dp.toPx()))
    // Inner chrome bezel.
    val inner = Path().apply {
        val inset = w * 0.035f
        val il = left + inset
        val ir = right - inset
        val ib = bottom - inset
        val it = top + inset
        val irR = (ir - il) / 2f
        moveTo(il, ib)
        lineTo(il, it + irR)
        arcTo(Rect(il, it, ir, it + 2f * irR), 180f, 180f, false)
        lineTo(ir, ib)
        close()
    }
    drawPath(
        inner,
        brush = Brush.linearGradient(listOf(Color(0xFFF5E3C0), Color(0xFFC99C58), Color(0xFF7A5624), Color(0xFFE8C98F))),
        style = Stroke(width = w * 0.022f),
    )
    // Glowing neon tube following the arch.
    val accent = CinemaTokens.Coral
    drawPath(inner, color = accent.copy(alpha = 0.10f), style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(inner, color = accent.copy(alpha = 0.22f), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
    drawPath(inner, color = accent.copy(alpha = 0.95f), style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
    drawPath(inner, color = Color(0xFFFFE2CE).copy(alpha = 0.70f), style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round))

    // Dark interior mirror panel.
    drawPath(
        inner,
        color = Color(0xFF120909).copy(alpha = 0.55f),
    )

    // Bubble tubes on both sides.
    val tubeTop = h * 0.55f
    val tubeBottom = h * 0.92f
    for ((index, xf) in listOf(0.15f, 0.85f).withIndex()) {
        val tubeLeft = w * xf - w * 0.028f
        val tubeWidth = w * 0.056f
        drawRoundRect(
            color = Color(0xFF2A1410),
            topLeft = Offset(tubeLeft - 2.dp.toPx(), tubeTop - 6.dp.toPx()),
            size = Size(tubeWidth + 4.dp.toPx(), tubeBottom - tubeTop + 18.dp.toPx()),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFE6BC).copy(alpha = 0.35f), Color(0xFFB77A3A).copy(alpha = 0.30f), Color(0xFFFFE6BC).copy(alpha = 0.25f)),
            ),
            topLeft = Offset(tubeLeft, tubeTop),
            size = Size(tubeWidth, tubeBottom - tubeTop),
            cornerRadius = CornerRadius(w * 0.028f, w * 0.028f),
        )
        drawRoundRect(
            color = Color(0xFFFFE6BC).copy(alpha = 0.5f),
            topLeft = Offset(tubeLeft, tubeTop),
            size = Size(tubeWidth, tubeBottom - tubeTop),
            cornerRadius = CornerRadius(w * 0.028f, w * 0.028f),
            style = Stroke(width = 1.dp.toPx()),
        )
        // Rising bubbles.
        for (i in 0 until 5) {
            val t = ((phase + i / 5f + index * 0.2f) % 1f + 1f) % 1f
            val cy = tubeBottom - (tubeBottom - tubeTop) * t
            val cx = w * xf + kotlin.math.sin(Math.toRadians((t * 360.0 + i * 70.0))).toFloat() * tubeWidth * 0.18f
            val bubbleColor = if (i % 2 == 0) Color(0xFFFFD28A) else accent
            drawCircle(bubbleColor.copy(alpha = 0.22f), radius = w * 0.030f, center = Offset(cx, cy))
            drawCircle(bubbleColor.copy(alpha = 0.85f), radius = w * 0.016f, center = Offset(cx, cy))
            drawCircle(Color.White.copy(alpha = 0.55f), radius = w * 0.005f, center = Offset(cx - w * 0.005f, cy - w * 0.006f))
        }
    }

    // Chrome trim ring around the record window.
    val recSize = w * 0.50f
    val recCenter = Offset(w * 0.5f, h * 0.42f)
    drawCircle(
        brush = Brush.linearGradient(listOf(Color(0xFFF5E3C0), Color(0xFFC99C58), Color(0xFF7A5624), Color(0xFFE8C98F))),
        radius = recSize * 0.54f,
        center = recCenter,
        style = Stroke(width = w * 0.026f),
    )
    drawCircle(Color(0xFF1A0A08), radius = recSize * 0.505f, center = recCenter, style = Stroke(width = 1.dp.toPx()))

    // Lower grille slats.
    for (i in 0 until 4) {
        val y = h * (0.86f + i * 0.022f)
        drawRoundRect(
            color = Color(0xFF000000).copy(alpha = 0.45f),
            topLeft = Offset(w * 0.34f, y),
            size = Size(w * 0.32f, 2.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }
}

private fun DrawScope.drawJukeboxRecord() {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF242020), Color(0xFF121010), Color(0xFF070606)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.3f),
            radius = radius * 1.4f,
        ),
        radius = radius,
        center = center,
    )
    var r = radius * 0.35f
    var i = 0
    while (r < radius * 0.97f) {
        drawCircle(
            color = if (i % 4 == 0) Color(0xFF262222) else Color(0xFF161414),
            radius = r,
            center = center,
            style = Stroke(width = 0.6.dp.toPx()),
        )
        r += 2.4.dp.toPx()
        i++
    }
    drawArc(
        color = Color.White.copy(alpha = 0.12f),
        startAngle = 28f,
        sweepAngle = 34f,
        useCenter = true,
        topLeft = Offset.Zero,
        size = size,
    )
    drawArc(
        color = Color.White.copy(alpha = 0.08f),
        startAngle = 200f,
        sweepAngle = 36f,
        useCenter = true,
        topLeft = Offset.Zero,
        size = size,
    )
    drawCircle(Color(0xFF0A0808), radius = radius * 0.985f, center = center, style = Stroke(width = 2.dp.toPx()))
}

// ---------------------------------------------------------------------------------------------
// 9. Click Wheel
// ---------------------------------------------------------------------------------------------

@Composable
internal fun ClickWheelSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val grey = Color(0xFF9BA1A8)
    val white = Color(0xFFF2F4F6)
    val gap = if (compact) 8.dp else 13.dp

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, background = Color(0xFF232528), border = Color(0xFF3B3E42))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("CLICK WHEEL · 160 GB", grey)
                SkinKicker("NOW PLAYING", CinemaTokens.Coral)
            }
            SkinSleepButton(env, background = Color(0xFF232528), border = Color(0xFF3B3E42))
        }
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B1C1F), Color(0xFF08090A))))) {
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
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ClickWheelDevice(env, Modifier.fillMaxSize().then(skinHeroTapModifier(env)), seek)
                }
                Spacer(Modifier.width(18.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    SkinTrackTitleRow(
                        env = env,
                        titleColor = white,
                        subtitleColor = grey,
                        actionTint = white,
                        activeTint = CinemaTokens.Coral,
                        titleStyle = TextStyle(
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 19.sp else 23.sp,
                            lineHeight = if (compact) 23.sp else 28.sp,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                    HardwareSeekRow(
                        env = env,
                        seek = seek,
                        accent = CinemaTokens.Coral,
                        trackColor = Color(0xFF2B2E32),
                        thumbColor = white,
                    )
                    HardwareTimeRow(seek = seek, accent = Color(0xFFD7DCE1), muted = grey)
                    Spacer(Modifier.height(gap))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SkinShuffleAction(env, tint = white)
                        SkinRepeatAction(env, tint = white)
                        SkinFavouriteAction(env, tint = white)
                        SkinMoreAction(env, tint = white)
                    }
                    Spacer(Modifier.height(gap))
                    SkinUpNextBar(
                        env = env,
                        modifier = Modifier.fillMaxWidth(),
                        background = Color(0xFF1D1F22),
                        border = Color(0xFF34373B),
                        accent = CinemaTokens.Coral,
                        compact = compact,
                    )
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
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ClickWheelDevice(env, Modifier.fillMaxSize().then(skinHeroTapModifier(env)), seek)
                }
            }
        }
    }
}

@Composable
private fun ClickWheelDevice(env: SkinEnv, modifier: Modifier, seek: SkinSeek) {
    val grey = Color(0xFF9BA1A8)
    val white = Color(0xFFF4F6F8)
    val accent = CinemaTokens.Coral
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 0.66f, 300.dp)
        val h = w / 0.66f
        Box(Modifier.size(w, h)) {
            Canvas(Modifier.fillMaxSize()) {
                // Soft shadow and aluminium body.
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = Offset(w.toPx() * 0.02f, h.toPx() * 0.015f),
                    size = Size(w.toPx() * 0.96f, h.toPx() * 0.97f),
                    cornerRadius = CornerRadius(w.toPx() * 0.12f, w.toPx() * 0.12f),
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFBFCFD), Color(0xFFE2E6EA), Color(0xFFBEC5CC)),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                    topLeft = Offset(w.toPx() * 0.02f, h.toPx() * 0.01f),
                    size = Size(w.toPx() * 0.96f, h.toPx() * 0.96f),
                    cornerRadius = CornerRadius(w.toPx() * 0.12f, w.toPx() * 0.12f),
                )
                drawRoundRect(
                    color = Color(0xFF8A939C).copy(alpha = 0.7f),
                    topLeft = Offset(w.toPx() * 0.02f, h.toPx() * 0.01f),
                    size = Size(w.toPx() * 0.96f, h.toPx() * 0.96f),
                    cornerRadius = CornerRadius(w.toPx() * 0.12f, w.toPx() * 0.12f),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                // Screen glass inset.
                drawRoundRect(
                    color = Color(0xFF101215),
                    topLeft = Offset(w.toPx() * 0.09f, h.toPx() * 0.075f),
                    size = Size(w.toPx() * 0.82f, h.toPx() * 0.38f),
                    cornerRadius = CornerRadius(w.toPx() * 0.04f, w.toPx() * 0.04f),
                )
                drawRoundRect(
                    color = Color(0xFF3A3F45),
                    topLeft = Offset(w.toPx() * 0.09f, h.toPx() * 0.075f),
                    size = Size(w.toPx() * 0.82f, h.toPx() * 0.38f),
                    cornerRadius = CornerRadius(w.toPx() * 0.04f, w.toPx() * 0.04f),
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Click wheel.
                val wheelCenter = Offset(w.toPx() * 0.5f, h.toPx() * 0.71f)
                val wheelRadius = w.toPx() * 0.34f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.22f),
                    radius = wheelRadius + 1.dp.toPx(),
                    center = wheelCenter + Offset(0f, 1.5.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFEDF0F3), Color(0xFFD3D8DE)),
                        center = Offset(wheelCenter.x - wheelRadius * 0.3f, wheelCenter.y - wheelRadius * 0.35f),
                        radius = wheelRadius * 1.5f,
                    ),
                    radius = wheelRadius,
                    center = wheelCenter,
                )
                drawCircle(Color(0xFF9AA2AB).copy(alpha = 0.55f), radius = wheelRadius, center = wheelCenter, style = Stroke(width = 1.2.dp.toPx()))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF6F8FA), Color(0xFFDDE2E7)),
                        center = Offset(wheelCenter.x - wheelRadius * 0.1f, wheelCenter.y - wheelRadius * 0.12f),
                        radius = wheelRadius * 0.55f,
                    ),
                    radius = wheelRadius * 0.34f,
                    center = wheelCenter,
                )
                drawCircle(Color(0xFF9AA2AB).copy(alpha = 0.65f), radius = wheelRadius * 0.34f, center = wheelCenter, style = Stroke(width = 1.dp.toPx()))

                // Realism pass: polycarbonate grain, chrome rim brushing, gloss, glass and wheel detail.
                val cwTopLeft = Offset(w.toPx() * 0.02f, h.toPx() * 0.01f)
                val cwSize = Size(w.toPx() * 0.96f, h.toPx() * 0.96f)
                val cwCorner = CornerRadius(w.toPx() * 0.12f, w.toPx() * 0.12f)
                val cwRect = Rect(cwTopLeft, cwSize)
                drawSkinBrushed(cwRect, seed = 63, vertical = false, lines = 55, alpha = 0.05f)
                drawSkinSpeckle(61, 230, 0.035f, cwRect)
                drawSkinGloss(cwTopLeft, cwSize, cwCorner, alpha = 0.24f)
                val cwScreenTL = Offset(w.toPx() * 0.09f, h.toPx() * 0.075f)
                val cwScreenSize = Size(w.toPx() * 0.82f, h.toPx() * 0.38f)
                val cwScreenCorner = CornerRadius(w.toPx() * 0.04f, w.toPx() * 0.04f)
                drawGlassStreak(cwScreenTL, cwScreenSize, cwScreenCorner, alpha = 0.15f)
                for (ring in 0 until 3) {
                    drawCircle(
                        color = Color(0xFFB4BBC2).copy(alpha = 0.28f),
                        radius = wheelRadius * (0.74f + ring * 0.075f),
                        center = wheelCenter,
                        style = Stroke(width = 0.7.dp.toPx()),
                    )
                }
                drawArc(
                    color = Color.White.copy(alpha = 0.35f),
                    startAngle = 195f, sweepAngle = 80f, useCenter = false,
                    topLeft = Offset(wheelCenter.x - wheelRadius * 0.93f, wheelCenter.y - wheelRadius * 0.93f),
                    size = Size(wheelRadius * 1.86f, wheelRadius * 1.86f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
                )
                drawDomeHighlight(Offset(wheelCenter.x - wheelRadius * 0.32f, wheelCenter.y - wheelRadius * 0.36f), wheelRadius * 0.55f, alpha = 0.26f)
                drawDomeHighlight(Offset(wheelCenter.x - wheelRadius * 0.10f, wheelCenter.y - wheelRadius * 0.12f), wheelRadius * 0.30f, alpha = 0.36f)
                drawSkinVignette(0.16f)
            }

            // Screen content (status icons, artwork, title, progress).
            Column(
                modifier = Modifier
                    .offset(x = w * 0.09f, y = h * 0.075f)
                    .size(w * 0.82f, h * 0.38f)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompactScreenIcon(
                            icon = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            onClick = env.actions.toggleShuffle,
                            active = env.track.shuffle,
                            activeTint = accent,
                        )
                        CompactScreenIcon(
                            icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = stringResource(repeatStateLabel(env.track)),
                            onClick = env.actions.cycleRepeat,
                            active = env.track.repeatOn,
                            activeTint = accent,
                        )
                        CompactScreenIcon(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.overflow_menu),
                            onClick = env.actions.more,
                        )
                    }
                    Text(
                        text = if (env.track.playing) "▶" else "❚❚",
                        color = grey.copy(alpha = 0.8f),
                        fontSize = 7.sp,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(w * 0.17f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF24272B)),
                    ) {
                        SongArtwork(
                            artworkUri = env.track.artworkUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = env.track.title,
                            color = white,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = env.track.artist,
                            color = grey,
                            fontFamily = OutfitFamily,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column {
                    SkinSeekCanvas(
                        fraction = seek.fraction,
                        onValueChange = seek.onValueChange,
                        onValueChangeFinished = seek.onValueChangeFinished,
                        enabled = seek.enabled,
                        label = stringResource(R.string.seek_track_position),
                        modifier = Modifier.fillMaxWidth(),
                        height = 12.dp,
                    ) { fraction, pressed ->
                        val y = size.height / 2f
                        val th = (if (pressed) 3.dp else 2.dp).toPx()
                        drawRect(Color(0xFF2E3237), Offset(0f, y - th / 2f), Size(size.width, th))
                        drawRect(Color(0xFFE3E7EB), Offset(0f, y - th / 2f), Size(size.width * fraction, th))
                        drawCircle(Color.White, radius = if (pressed) 3.5.dp.toPx() else 2.5.dp.toPx(), center = Offset(size.width * fraction, y))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(skinTime(seek.shownMs), color = grey, fontFamily = SpaceMonoFamily, fontSize = 6.sp)
                        Text(if (seek.durationMs > 0L) skinTime(seek.durationMs) else "--:--", color = grey, fontFamily = SpaceMonoFamily, fontSize = 6.sp)
                    }
                }
            }

            // Wheel touch targets: up next, previous, next, play/pause, favourite (center).
            val wheelCenterX = w * 0.5f
            val wheelCenterY = h * 0.71f
            val wheelR = w * 0.34f
            WheelButton(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = stringResource(R.string.up_next),
                onClick = env.actions.upNext,
                modifier = Modifier.offset(x = wheelCenterX - 17.dp, y = wheelCenterY - wheelR * 0.68f - 17.dp),
            )
            WheelButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                modifier = Modifier.offset(x = wheelCenterX - wheelR * 0.68f - 17.dp, y = wheelCenterY - 17.dp),
            )
            WheelButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                modifier = Modifier.offset(x = wheelCenterX + wheelR * 0.68f - 17.dp, y = wheelCenterY - 17.dp),
            )
            WheelButton(
                icon = if (env.track.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (env.track.playing) R.string.pause else R.string.play),
                onClick = env.actions.playPause,
                modifier = Modifier.offset(x = wheelCenterX - 17.dp, y = wheelCenterY + wheelR * 0.68f - 17.dp),
            )
            WheelButton(
                icon = if (env.track.favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (env.track.favourite) R.string.remove_from_favourites else R.string.add_to_favourites,
                ),
                onClick = env.actions.toggleFavourite,
                tint = if (env.track.favourite) accent else Color(0xFF4A5057),
                modifier = Modifier.offset(x = wheelCenterX - 19.dp, y = wheelCenterY - 19.dp),
                size = 38.dp,
            )
        }
    }
}

@Composable
private fun CompactScreenIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    activeTint: Color = CinemaTokens.Coral,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) activeTint else Color(0xFF9BA1A8),
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun WheelButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFF4A5057),
    size: Dp = 34.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 10. Phosphor (oscilloscope / terminal)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun PhosphorSkin(env: SkinEnv, compact: Boolean, modifier: Modifier) {
    val seek = rememberSkinSeek(env.track.songId, env.track.durationMs, env.positionMs, env.actions.seek)
    val phase = rememberSkinPhase(env.track.playing, 2400)
    val green = Color(0xFF7CFFA8)
    val dim = Color(0xFF3F8E68)
    val amber = Color(0xFFFFB454)
    val coral = CinemaTokens.Coral
    val gap = if (compact) 8.dp else 13.dp

    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkinCollapseButton(env, tint = green, background = Color(0xFF07130E), border = dim.copy(alpha = 0.6f))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinKicker("RYTHM // OSC-01", dim, letterSpacing = 1.4f)
                SkinKicker(if (env.track.playing) "● LIVE" else "○ STANDBY", if (env.track.playing) amber else dim, letterSpacing = 1.4f)
            }
            SkinSleepButton(env, tint = green, background = Color(0xFF07130E), border = dim.copy(alpha = 0.6f))
        }
    }
    val info: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinKicker("> NOW PLAYING", dim)
            Spacer(Modifier.height(2.dp))
            SkinTrackTitleRow(
                env = env,
                titleColor = Color(0xFFD9FFE6),
                subtitleColor = Color(0xFF6FBC90),
                actionTint = green,
                activeTint = coral,
                titleStyle = TextStyle(
                    fontFamily = SpaceMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 15.sp else 19.sp,
                    lineHeight = if (compact) 19.sp else 24.sp,
                ),
                subtitleStyle = TextStyle(
                    fontFamily = SpaceMonoFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                ),
            )
        }
    }
    val seekRow: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            SkinSeekCanvas(
                fraction = seek.fraction,
                onValueChange = seek.onValueChange,
                onValueChangeFinished = seek.onValueChangeFinished,
                enabled = seek.enabled,
                label = stringResource(R.string.seek_track_position),
                modifier = Modifier.fillMaxWidth(),
                height = 24.dp,
            ) { fraction, pressed ->
                val y = size.height / 2f
                drawRect(dim.copy(alpha = 0.55f), Offset(0f, y - 0.75.dp.toPx()), Size(size.width, 1.5.dp.toPx()))
                for (i in 0..12) {
                    val x = size.width * i / 12f
                    val h = if (i % 3 == 0) 6.dp.toPx() else 3.dp.toPx()
                    drawLine(dim.copy(alpha = 0.7f), Offset(x, y - h), Offset(x, y + h), 1.dp.toPx())
                }
                drawRect(green.copy(alpha = 0.22f), Offset(0f, y - 3.dp.toPx()), Size(size.width * fraction, 6.dp.toPx()))
                drawRect(green, Offset(0f, y - 1.dp.toPx()), Size(size.width * fraction, 2.dp.toPx()))
                val cursorW = if (pressed) 8.dp.toPx() else 5.dp.toPx()
                drawRect(green, Offset(size.width * fraction - cursorW / 2f, y - 8.dp.toPx()), Size(cursorW, 16.dp.toPx()))
                drawRect(Color(0xFFDAFFE6), Offset(size.width * fraction - cursorW / 4f, y - 8.dp.toPx()), Size(cursorW / 2f, 16.dp.toPx()))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("T+" + skinTime(seek.shownMs, true), color = green, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
                Text(if (seek.durationMs > 0L) "T-" + skinTime((seek.durationMs - seek.shownMs).coerceAtLeast(0L), true) else "T--:--", color = dim, fontFamily = SpaceMonoFamily, fontSize = 10.sp)
            }
        }
    }
    val transport: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScopeButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                onClick = env.actions.toggleShuffle,
                active = env.track.shuffle,
                accent = coral,
                modifier = Modifier.weight(1f),
            )
            ScopeButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                onClick = env.actions.previous,
                modifier = Modifier.weight(1f),
            )
            ScopeButton(
                icon = if (env.track.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (env.track.playing) R.string.pause else R.string.play),
                onClick = env.actions.playPause,
                filled = true,
                modifier = Modifier.weight(1.3f),
            )
            ScopeButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                onClick = env.actions.next,
                modifier = Modifier.weight(1f),
            )
            ScopeButton(
                icon = if (env.track.repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(repeatStateLabel(env.track)),
                onClick = env.actions.cycleRepeat,
                active = env.track.repeatOn,
                accent = coral,
                modifier = Modifier.weight(1f),
            )
        }
    }
    val dock: @Composable () -> Unit = {
        SkinUpNextBar(
            env = env,
            modifier = Modifier.fillMaxWidth(),
            background = Color(0xFF06110D),
            border = dim.copy(alpha = 0.55f),
            textColor = Color(0xFFB8FFD0),
            labelColor = dim,
            accent = green,
            shape = RoundedCornerShape(4.dp),
            compact = compact,
        )
    }

    Box(modifier.fillMaxSize().background(Color(0xFF040908))) {
        Canvas(Modifier.fillMaxSize()) {
            // Faint oscilloscope room grid.
            val step = 22.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(Color(0xFF1F6E4E).copy(alpha = 0.10f), Offset(x, 0f), Offset(x, size.height), 0.6.dp.toPx())
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color(0xFF1F6E4E).copy(alpha = 0.10f), Offset(0f, y), Offset(size.width, y), 0.6.dp.toPx())
                y += step
            }
        }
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
                    ScopeScreen(env, Modifier.fillMaxSize(), seek.fraction, phase)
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
                    seekRow()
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
                    ScopeScreen(env, Modifier.fillMaxSize(), seek.fraction, phase)
                }
                Spacer(Modifier.height(gap))
                info()
                Spacer(Modifier.height(gap))
                seekRow()
                Spacer(Modifier.height(gap))
                transport()
                Spacer(Modifier.height(gap))
                dock()
            }
        }
    }
}

@Composable
private fun ScopeButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    filled: Boolean = false,
    accent: Color = CinemaTokens.Coral,
) {
    val green = Color(0xFF7CFFA8)
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(
                when {
                    filled -> green
                    active -> accent.copy(alpha = 0.20f)
                    else -> Color(0xFF06110D)
                },
                shape,
            )
            .border(
                1.dp,
                when {
                    filled -> green
                    active -> accent
                    else -> Color(0xFF3F8E68).copy(alpha = 0.7f)
                },
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                filled -> Color(0xFF04120B)
                active -> accent
                else -> green
            },
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun ScopeScreen(
    env: SkinEnv,
    modifier: Modifier,
    fraction: Float,
    phase: () -> Float,
) {
    val green = Color(0xFF7CFFA8)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * 1.45f, 380.dp)
        val h = w / 1.45f
        Box(
            Modifier
                .size(w, h)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF020806))
                .border(1.5.dp, Color(0xFF2E6E52), RoundedCornerShape(10.dp)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val p = phase()
                drawScopeGlass(fraction, p, playing = env.track.playing)
            }
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("CH1  500 mV", color = Color(0xFF3F8E68), fontFamily = SpaceMonoFamily, fontSize = 8.sp, letterSpacing = 0.8.sp)
                Text("96 kHz", color = Color(0xFF3F8E68), fontFamily = SpaceMonoFamily, fontSize = 8.sp, letterSpacing = 0.8.sp)
            }
            Text(
                text = if (env.track.playing) "AUTO  TRIG'D" else "STANDBY",
                color = if (env.track.playing) CinemaTokens.Coral else Color(0xFF3F8E68),
                fontFamily = SpaceMonoFamily,
                fontSize = 8.sp,
                letterSpacing = 0.8.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

private fun DrawScope.drawScopeGlass(fraction: Float, phase: Float, playing: Boolean) {
    val w = size.width
    val h = size.height
    // Screen glow.
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF0C2A1C), Color(0xFF020806)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = w * 0.75f,
        ),
    )
    // Graticule.
    val grid = Color(0xFF3F8E68)
    for (i in 1..7) {
        val x = w * i / 8f
        drawLine(grid.copy(alpha = if (i == 4) 0.22f else 0.12f), Offset(x, 0f), Offset(x, h), 0.7.dp.toPx())
    }
    for (i in 1..3) {
        val y = h * i / 4f
        drawLine(grid.copy(alpha = if (i == 2) 0.22f else 0.12f), Offset(0f, y), Offset(w, y), 0.7.dp.toPx())
    }
    // Dashed sub-ticks on the centre lines.
    val midY = h * 0.5f
    var tx = w * 0.0625f
    while (tx < w) {
        drawLine(grid.copy(alpha = 0.25f), Offset(tx, midY - 2.dp.toPx()), Offset(tx, midY + 2.dp.toPx()), 0.7.dp.toPx())
        tx += w / 16f
    }

    // Live trace: amplitude and phase freeze when paused.
    val green = Color(0xFF7CFFA8)
    val amplitude = if (playing) h * 0.26f else h * 0.04f
    val trace = Path()
    val steps = 96
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = t * w
        val envelope = kotlin.math.sin(Math.toRadians((t * 360.0 + phase * 90.0))).toFloat()
        val wave = kotlin.math.sin(Math.toRadians((t * 1800.0 + phase * 360.0))).toFloat() * 0.55f +
            kotlin.math.sin(Math.toRadians((t * 2600.0 - phase * 540.0))).toFloat() * 0.25f +
            kotlin.math.sin(Math.toRadians((t * 900.0 + phase * 180.0))).toFloat() * 0.20f
        val y = midY - amplitude * envelope * wave * 1.55f
        if (i == 0) trace.moveTo(x, y) else trace.lineTo(x, y)
    }
    // Phosphor glow: wide persistence halo, bloom, crisp core.
    drawPath(trace, color = green.copy(alpha = 0.045f), style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round))
    drawPath(trace, color = green.copy(alpha = 0.10f), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
    drawPath(trace, color = green.copy(alpha = 0.22f), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
    drawPath(trace, color = Color(0xFFB9FFD0), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))

    // Playhead cursor at the current position.
    val cursorX = w * fraction
    drawLine(
        color = CinemaTokens.Coral.copy(alpha = 0.14f),
        start = Offset(cursorX, 0f),
        end = Offset(cursorX, h),
        strokeWidth = 5.dp.toPx(),
    )
    drawLine(
        color = CinemaTokens.Coral,
        start = Offset(cursorX, 0f),
        end = Offset(cursorX, h),
        strokeWidth = 1.2.dp.toPx(),
    )
    drawCircle(CinemaTokens.Coral, radius = 3.dp.toPx(), center = Offset(cursorX, midY))

    // Scanlines over everything.
    var scan = 0f
    while (scan < h) {
        drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, scan), Offset(w, scan), 1.dp.toPx())
        scan += 4.dp.toPx()
    }
    // Realism pass: curved CRT vignette, phosphor bloom, glass reflection and tube dust.
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF9DFFC0).copy(alpha = 0.07f), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = w * 0.55f,
        ),
    )
    drawSkinVignette(0.55f, tint = Color(0xFF010302))
    drawGlassStreak(Offset(0f, 0f), size, CornerRadius(10.dp.toPx(), 10.dp.toPx()), alpha = 0.10f)
    drawSkinSpeckle(71, 170, 0.035f)
}
