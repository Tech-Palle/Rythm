package com.techpalle.rythm.ui.equalizer

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.ui.theme.LibraryPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-detail animated artwork for the connected output device. Drawn entirely
 * on a Canvas from palette colors so it follows light/dark and the app color.
 *
 * Motion is draw-phase only (reads happen inside Canvas): a slow orbit ring, a
 * soft float and a gentle LED pulse. No layout or recomposition per frame.
 */
@Composable
fun OutputDeviceArtwork(
    category: OutputCategory,
    palette: LibraryPalette,
    batteryPercent: Int?,
    modifier: Modifier = Modifier,
    powered: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "outputDeviceArt")
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing)),
        label = "orbit",
    )
    val float by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2_600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "float",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1_800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val accent = palette.accent
        val floatY = if (powered) float else 0f
        val pulseAlpha = if (powered) pulse else 0.35f

        // Soft accent glow behind the illustration.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0f)),
                center = Offset(cx, cy),
                radius = s * 0.54f,
            ),
            radius = s * 0.54f,
            center = Offset(cx, cy),
        )

        // Orbit arcs and a travelling light dot.
        val ringRadius = s * 0.455f
        drawArc(
            color = accent.copy(alpha = 0.34f),
            startAngle = orbit,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = s * 0.012f, cap = StrokeCap.Round),
        )
        drawArc(
            color = accent.copy(alpha = 0.14f),
            startAngle = orbit + 180f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = s * 0.008f, cap = StrokeCap.Round),
        )
        val dotAngle = Math.toRadians((orbit + 39f).toDouble())
        drawCircle(
            color = accent.copy(alpha = 0.9f),
            radius = s * 0.017f,
            center = Offset(
                cx + cos(dotAngle).toFloat() * ringRadius,
                cy + sin(dotAngle).toFloat() * ringRadius,
            ),
        )

        when (category) {
            OutputCategory.BLUETOOTH_A2DP,
            OutputCategory.BLUETOOTH_LE_AUDIO,
            -> drawEarbudsCase(cx, cy, s, palette, floatY, pulseAlpha, batteryPercent)

            OutputCategory.WIRED_HEADPHONES -> drawHeadphones(cx, cy, s, palette, floatY)
            OutputCategory.BUILTIN_SPEAKER -> drawSpeaker(cx, cy, s, palette, floatY, pulseAlpha)
            OutputCategory.USB_HEADSET, OutputCategory.USB_DAC ->
                drawUsbDac(cx, cy, s, palette, floatY, pulseAlpha)
            OutputCategory.LINE_HDMI_DOCK_CAR -> drawLineOut(cx, cy, s, palette, floatY, pulseAlpha)
            OutputCategory.HEARING_AID, OutputCategory.OTHER, OutputCategory.UNKNOWN ->
                drawDriver(cx, cy, s, palette, floatY)
        }
    }
}

// ---------------------------------------------------------------------------
// Drawing helpers
// ---------------------------------------------------------------------------

private fun DrawScope.metalBrush(
    palette: LibraryPalette,
    top: Float = 0.34f,
    bottom: Float = 0.12f,
): Brush = Brush.verticalGradient(
    colors = listOf(
        lerp(palette.miniFill, palette.primaryText, top),
        lerp(palette.miniFill, palette.primaryText, (top + bottom) / 2f),
        lerp(palette.miniFill, palette.primaryText, bottom),
    ),
)

private fun DrawScope.darkGlass(palette: LibraryPalette, alpha: Float = 0.5f): Color =
    lerp(palette.miniFill, palette.background, 0.8f).copy(alpha = alpha)

private fun DrawScope.softShadow(cx: Float, cy: Float, s: Float, y: Float) {
    drawOval(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(cx - s * 0.26f, cy + s * (y - 0.5f)),
        size = Size(s * 0.52f, s * 0.055f),
    )
}

private fun DrawScope.drawEarbudsCase(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
    pulse: Float,
    batteryPercent: Int?,
) {
    fun x(f: Float) = cx + (f - 0.5f) * s + 0f
    fun y(f: Float) = cy + (f - 0.5f) * s
    fun d(f: Float) = f * s
    val accent = palette.accent
    val ink = palette.primaryText
    val lift = floatY * d(0.010f)

    softShadow(cx, cy, s, 0.845f)

    // Charging case body.
    val bodyTop = y(0.44f) + lift
    val bodyHeight = d(0.355f)
    drawRoundRect(
        brush = metalBrush(palette, 0.30f, 0.10f),
        topLeft = Offset(x(0.245f), bodyTop),
        size = Size(d(0.51f), bodyHeight),
        cornerRadius = CornerRadius(d(0.11f), d(0.11f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.28f),
        topLeft = Offset(x(0.245f), bodyTop),
        size = Size(d(0.51f), bodyHeight),
        cornerRadius = CornerRadius(d(0.11f), d(0.11f)),
        style = Stroke(width = d(0.006f)),
    )

    // Gloss strip down the left of the case.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0f)),
            startY = bodyTop,
            endY = bodyTop + bodyHeight * 0.7f,
        ),
        topLeft = Offset(x(0.278f), bodyTop + d(0.045f)),
        size = Size(d(0.032f), d(0.20f)),
        cornerRadius = CornerRadius(d(0.016f), d(0.016f)),
    )

    // Inner tray cavity.
    drawRoundRect(
        color = darkGlass(palette, 0.62f),
        topLeft = Offset(x(0.29f), bodyTop + d(0.030f)),
        size = Size(d(0.42f), d(0.155f)),
        cornerRadius = CornerRadius(d(0.06f), d(0.06f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.12f),
        topLeft = Offset(x(0.29f), bodyTop + d(0.030f)),
        size = Size(d(0.42f), d(0.155f)),
        cornerRadius = CornerRadius(d(0.06f), d(0.06f)),
        style = Stroke(width = d(0.004f)),
    )

    // Two earbuds seated in the case, floating slightly.
    drawEarbud(
        headCx = x(0.405f),
        headCy = bodyTop + d(0.095f) - lift * 0.4f,
        s = s,
        palette = palette,
        stemDown = true,
        pulse = pulse,
    )
    drawEarbud(
        headCx = x(0.595f),
        headCy = bodyTop + d(0.095f) - lift * 0.4f,
        s = s,
        palette = palette,
        stemDown = true,
        pulse = pulse,
    )

    // Open lid behind the body hinge.
    val lidTop = y(0.20f) + lift
    drawRoundRect(
        brush = metalBrush(palette, 0.38f, 0.16f),
        topLeft = Offset(x(0.255f), lidTop),
        size = Size(d(0.49f), d(0.225f)),
        cornerRadius = CornerRadius(d(0.10f), d(0.10f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.24f),
        topLeft = Offset(x(0.255f), lidTop),
        size = Size(d(0.49f), d(0.225f)),
        cornerRadius = CornerRadius(d(0.10f), d(0.10f)),
        style = Stroke(width = d(0.006f)),
    )
    // Lid cavity and the two earbud tops peeking out of the lid.
    drawRoundRect(
        color = darkGlass(palette, 0.58f),
        topLeft = Offset(x(0.295f), lidTop + d(0.035f)),
        size = Size(d(0.41f), d(0.145f)),
        cornerRadius = CornerRadius(d(0.065f), d(0.065f)),
    )
    drawCircle(
        color = lerp(palette.miniFill, ink, 0.55f),
        radius = d(0.050f),
        center = Offset(x(0.405f), lidTop + d(0.100f)),
    )
    drawCircle(
        color = lerp(palette.miniFill, ink, 0.55f),
        radius = d(0.050f),
        center = Offset(x(0.595f), lidTop + d(0.100f)),
    )
    drawCircle(color = accent.copy(alpha = 0.55f), radius = d(0.014f), center = Offset(x(0.405f), lidTop + d(0.100f)))
    drawCircle(color = accent.copy(alpha = 0.55f), radius = d(0.014f), center = Offset(x(0.595f), lidTop + d(0.100f)))

    // Hinge line.
    drawRoundRect(
        color = ink.copy(alpha = 0.38f),
        topLeft = Offset(x(0.30f), bodyTop - d(0.004f)),
        size = Size(d(0.40f), d(0.010f)),
        cornerRadius = CornerRadius(d(0.005f), d(0.005f)),
    )

    // Front LED with a soft pulse ring.
    val ledCenter = Offset(x(0.50f), bodyTop + d(0.305f))
    drawCircle(color = accent.copy(alpha = 0.10f + 0.22f * pulse), radius = d(0.050f), center = ledCenter)
    drawCircle(color = accent.copy(alpha = 0.28f + 0.25f * pulse), radius = d(0.026f), center = ledCenter)
    drawCircle(color = accent, radius = d(0.011f), center = ledCenter)

    // Battery charge bar on the lower front of the case.
    val barLeft = x(0.355f)
    val barTop = bodyTop + d(0.245f)
    val barWidth = d(0.29f)
    val barHeight = d(0.024f)
    drawRoundRect(
        color = ink.copy(alpha = 0.16f),
        topLeft = Offset(barLeft, barTop),
        size = Size(barWidth, barHeight),
        cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
    )
    if (batteryPercent != null) {
        val fraction = (batteryPercent.coerceIn(0, 100) / 100f).coerceAtLeast(0.06f)
        drawRoundRect(
            color = accent.copy(alpha = 0.95f),
            topLeft = Offset(barLeft, barTop),
            size = Size(barWidth * fraction, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
        )
    } else {
        drawRoundRect(
            color = accent.copy(alpha = 0.35f + 0.35f * pulse),
            topLeft = Offset(barLeft, barTop),
            size = Size(barWidth * 0.22f, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
        )
    }
}

private fun DrawScope.drawEarbud(
    headCx: Float,
    headCy: Float,
    s: Float,
    palette: LibraryPalette,
    stemDown: Boolean,
    pulse: Float,
) {
    val accent = palette.accent
    val ink = palette.primaryText
    val body = lerp(palette.miniFill, ink, 0.62f)
    val stemW = s * 0.045f
    val stemH = s * 0.115f
    val stemTop = if (stemDown) headCy else headCy - stemH
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(body, lerp(palette.miniFill, ink, 0.34f))),
        topLeft = Offset(headCx - stemW / 2f, stemTop),
        size = Size(stemW, stemH),
        cornerRadius = CornerRadius(stemW / 2f, stemW / 2f),
    )
    drawCircle(color = body, radius = s * 0.064f, center = Offset(headCx, headCy))
    drawCircle(
        color = ink.copy(alpha = 0.35f),
        radius = s * 0.064f,
        center = Offset(headCx, headCy),
        style = Stroke(width = s * 0.005f),
    )
    drawCircle(
        color = accent.copy(alpha = 0.30f + 0.25f * pulse),
        radius = s * 0.050f,
        center = Offset(headCx, headCy),
        style = Stroke(width = s * 0.008f),
    )
    drawCircle(color = darkGlass(palette, 0.85f), radius = s * 0.028f, center = Offset(headCx, headCy))
    drawCircle(color = accent.copy(alpha = 0.75f), radius = s * 0.010f, center = Offset(headCx, headCy))
    // Specular highlight.
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = s * 0.013f,
        center = Offset(headCx - s * 0.026f, headCy - s * 0.026f),
    )
}

private fun DrawScope.drawHeadphones(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
) {
    fun x(f: Float) = cx + (f - 0.5f) * s
    fun y(f: Float) = cy + (f - 0.5f) * s + floatY * s * 0.010f
    fun d(f: Float) = f * s
    val accent = palette.accent
    val ink = palette.primaryText

    softShadow(cx, cy, s, 0.860f)

    // Headband.
    val band = Path().apply {
        moveTo(x(0.215f), y(0.560f))
        cubicTo(x(0.215f), y(0.150f), x(0.785f), y(0.150f), x(0.785f), y(0.560f))
    }
    drawPath(
        path = band,
        brush = Brush.horizontalGradient(
            listOf(lerp(palette.miniFill, ink, 0.20f), lerp(palette.miniFill, ink, 0.42f), lerp(palette.miniFill, ink, 0.20f)),
        ),
        style = Stroke(width = d(0.078f), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = band,
        color = ink.copy(alpha = 0.30f),
        style = Stroke(width = d(0.082f), cap = StrokeCap.Round),
    )
    drawPath(
        path = band,
        color = accent.copy(alpha = 0.55f),
        style = Stroke(width = d(0.014f), cap = StrokeCap.Round),
    )

    // Left and right ear cups with cushions.
    for (cupCx in listOf(0.205f, 0.795f)) {
        drawRoundRect(
            brush = metalBrush(palette, 0.32f, 0.10f),
            topLeft = Offset(x(cupCx - 0.135f), y(0.450f)),
            size = Size(d(0.27f), d(0.355f)),
            cornerRadius = CornerRadius(d(0.11f), d(0.11f)),
        )
        drawRoundRect(
            color = ink.copy(alpha = 0.30f),
            topLeft = Offset(x(cupCx - 0.135f), y(0.450f)),
            size = Size(d(0.27f), d(0.355f)),
            cornerRadius = CornerRadius(d(0.11f), d(0.11f)),
            style = Stroke(width = d(0.006f)),
        )
        drawOval(
            color = darkGlass(palette, 0.55f),
            topLeft = Offset(x(cupCx - 0.090f), y(0.500f)),
            size = Size(d(0.18f), d(0.245f)),
        )
        drawOval(
            color = accent.copy(alpha = 0.55f),
            topLeft = Offset(x(cupCx - 0.090f), y(0.500f)),
            size = Size(d(0.18f), d(0.245f)),
            style = Stroke(width = d(0.010f)),
        )
        drawCircle(
            color = accent.copy(alpha = 0.30f),
            radius = d(0.040f),
            center = Offset(x(cupCx), y(0.620f)),
            style = Stroke(width = d(0.010f)),
        )
        drawCircle(color = accent, radius = d(0.018f), center = Offset(x(cupCx), y(0.620f)))
        // Hinge cap.
        drawCircle(color = lerp(palette.miniFill, ink, 0.48f), radius = d(0.038f), center = Offset(x(cupCx), y(0.452f)))
        drawCircle(color = accent.copy(alpha = 0.65f), radius = d(0.016f), center = Offset(x(cupCx), y(0.452f)))
    }

    // Cable from the right cup.
    val cable = Path().apply {
        moveTo(x(0.800f), y(0.805f))
        cubicTo(x(0.800f), y(0.900f), x(0.700f), y(0.920f), x(0.680f), y(0.985f))
    }
    drawPath(
        path = cable,
        color = accent.copy(alpha = 0.75f),
        style = Stroke(width = d(0.014f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawSpeaker(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
    pulse: Float,
) {
    fun x(f: Float) = cx + (f - 0.5f) * s
    fun y(f: Float) = cy + (f - 0.5f) * s + floatY * s * 0.008f
    fun d(f: Float) = f * s
    val accent = palette.accent
    val ink = palette.primaryText

    softShadow(cx, cy, s, 0.855f)

    // Sound waves left and right.
    for (side in listOf(0, 1)) {
        for (i in 0 until 3) {
            val radius = d(0.295f + i * 0.050f)
            val alpha = (0.50f - i * 0.13f) * (0.35f + 0.65f * pulse)
            drawArc(
                color = accent.copy(alpha = alpha),
                startAngle = if (side == 0) 152f else -28f,
                sweepAngle = 56f,
                useCenter = false,
                topLeft = Offset(x(0.5f) - radius, y(0.52f) - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = d(0.016f), cap = StrokeCap.Round),
            )
        }
    }

    // Cabinet.
    drawRoundRect(
        brush = metalBrush(palette, 0.30f, 0.10f),
        topLeft = Offset(x(0.30f), y(0.20f)),
        size = Size(d(0.40f), d(0.62f)),
        cornerRadius = CornerRadius(d(0.085f), d(0.085f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.30f),
        topLeft = Offset(x(0.30f), y(0.20f)),
        size = Size(d(0.40f), d(0.62f)),
        cornerRadius = CornerRadius(d(0.085f), d(0.085f)),
        style = Stroke(width = d(0.006f)),
    )
    drawRoundRect(
        color = darkGlass(palette, 0.48f),
        topLeft = Offset(x(0.335f), y(0.240f)),
        size = Size(d(0.33f), d(0.545f)),
        cornerRadius = CornerRadius(d(0.055f), d(0.055f)),
    )

    // Tweeter.
    drawCircle(color = lerp(palette.miniFill, ink, 0.48f), radius = d(0.062f), center = Offset(x(0.5f), y(0.345f)))
    drawCircle(
        color = ink.copy(alpha = 0.35f),
        radius = d(0.062f),
        center = Offset(x(0.5f), y(0.345f)),
        style = Stroke(width = d(0.008f)),
    )
    drawCircle(
        color = accent.copy(alpha = 0.55f + 0.35f * pulse),
        radius = d(0.030f),
        center = Offset(x(0.5f), y(0.345f)),
    )

    // Woofer cone with concentric rings.
    val wooferCenter = Offset(x(0.5f), y(0.610f))
    drawCircle(color = lerp(palette.miniFill, ink, 0.22f), radius = d(0.150f), center = wooferCenter)
    drawCircle(
        color = ink.copy(alpha = 0.40f),
        radius = d(0.150f),
        center = wooferCenter,
        style = Stroke(width = d(0.010f)),
    )
    drawCircle(
        color = accent.copy(alpha = 0.35f),
        radius = d(0.120f),
        center = wooferCenter,
        style = Stroke(width = d(0.012f)),
    )
    drawCircle(
        color = accent.copy(alpha = 0.20f + 0.25f * pulse),
        radius = d(0.088f),
        center = wooferCenter,
        style = Stroke(width = d(0.014f)),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(palette.miniFill, ink, 0.60f),
                lerp(palette.miniFill, ink, 0.28f),
            ),
            center = Offset(wooferCenter.x - d(0.018f), wooferCenter.y - d(0.018f)),
            radius = d(0.070f),
        ),
        radius = d(0.060f),
        center = wooferCenter,
    )
    drawCircle(color = accent.copy(alpha = 0.85f), radius = d(0.020f), center = wooferCenter)
}

private fun DrawScope.drawUsbDac(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
    pulse: Float,
) {
    fun x(f: Float) = cx + (f - 0.5f) * s
    fun y(f: Float) = cy + (f - 0.5f) * s + floatY * s * 0.009f
    fun d(f: Float) = f * s
    val accent = palette.accent
    val ink = palette.primaryText

    softShadow(cx, cy, s, 0.865f)

    // Braided cable leaving the DAC.
    val cable = Path().apply {
        moveTo(x(0.50f), y(0.700f))
        cubicTo(x(0.50f), y(0.820f), x(0.720f), y(0.800f), x(0.800f), y(0.910f))
    }
    drawPath(
        path = cable,
        color = lerp(palette.miniFill, ink, 0.34f),
        style = Stroke(width = d(0.048f), cap = StrokeCap.Round),
    )
    drawPath(
        path = cable,
        color = accent.copy(alpha = 0.55f),
        style = Stroke(width = d(0.012f), cap = StrokeCap.Round),
    )

    // USB-C connector.
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(accent, lerp(accent, palette.miniFill, 0.45f))),
        topLeft = Offset(x(0.425f), y(0.185f)),
        size = Size(d(0.150f), d(0.165f)),
        cornerRadius = CornerRadius(d(0.022f), d(0.022f)),
    )
    drawRoundRect(
        color = darkGlass(palette, 0.75f),
        topLeft = Offset(x(0.458f), y(0.205f)),
        size = Size(d(0.084f), d(0.035f)),
        cornerRadius = CornerRadius(d(0.010f), d(0.010f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.35f),
        topLeft = Offset(x(0.425f), y(0.185f)),
        size = Size(d(0.150f), d(0.165f)),
        cornerRadius = CornerRadius(d(0.022f), d(0.022f)),
        style = Stroke(width = d(0.006f)),
    )
    // Metal collar.
    drawRoundRect(
        brush = metalBrush(palette, 0.40f, 0.20f),
        topLeft = Offset(x(0.395f), y(0.345f)),
        size = Size(d(0.210f), d(0.060f)),
        cornerRadius = CornerRadius(d(0.020f), d(0.020f)),
    )

    // DAC body with a glass window and a glowing sample-rate ring.
    drawRoundRect(
        brush = metalBrush(palette, 0.30f, 0.10f),
        topLeft = Offset(x(0.325f), y(0.400f)),
        size = Size(d(0.350f), d(0.310f)),
        cornerRadius = CornerRadius(d(0.090f), d(0.090f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.30f),
        topLeft = Offset(x(0.325f), y(0.400f)),
        size = Size(d(0.350f), d(0.310f)),
        cornerRadius = CornerRadius(d(0.090f), d(0.090f)),
        style = Stroke(width = d(0.006f)),
    )
    drawRoundRect(
        color = darkGlass(palette, 0.55f),
        topLeft = Offset(x(0.365f), y(0.440f)),
        size = Size(d(0.270f), d(0.230f)),
        cornerRadius = CornerRadius(d(0.060f), d(0.060f)),
    )
    val core = Offset(x(0.5f), y(0.555f))
    drawCircle(color = accent.copy(alpha = 0.12f + 0.14f * pulse), radius = d(0.110f), center = core)
    drawCircle(
        color = accent.copy(alpha = 0.55f + 0.30f * pulse),
        radius = d(0.078f),
        center = core,
        style = Stroke(width = d(0.014f)),
    )
    drawCircle(color = accent, radius = d(0.026f), center = core)
    // Vent slots on both flanks.
    for (i in 0 until 3) {
        val slotY = y(0.470f + i * 0.040f)
        drawRoundRect(
            color = ink.copy(alpha = 0.35f),
            topLeft = Offset(x(0.345f), slotY),
            size = Size(d(0.022f), d(0.014f)),
            cornerRadius = CornerRadius(d(0.007f), d(0.007f)),
        )
        drawRoundRect(
            color = ink.copy(alpha = 0.35f),
            topLeft = Offset(x(0.633f), slotY),
            size = Size(d(0.022f), d(0.014f)),
            cornerRadius = CornerRadius(d(0.007f), d(0.007f)),
        )
    }
    // Status LED.
    drawCircle(color = accent, radius = d(0.012f), center = Offset(x(0.5f), y(0.680f)))
}

private fun DrawScope.drawLineOut(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
    pulse: Float,
) {
    fun x(f: Float) = cx + (f - 0.5f) * s
    fun y(f: Float) = cy + (f - 0.5f) * s + floatY * s * 0.008f
    fun d(f: Float) = f * s
    val accent = palette.accent
    val ink = palette.primaryText

    softShadow(cx, cy, s, 0.800f)

    // Soundbar-style dock.
    drawRoundRect(
        brush = metalBrush(palette, 0.32f, 0.10f),
        topLeft = Offset(x(0.15f), y(0.430f)),
        size = Size(d(0.70f), d(0.310f)),
        cornerRadius = CornerRadius(d(0.100f), d(0.100f)),
    )
    drawRoundRect(
        color = ink.copy(alpha = 0.30f),
        topLeft = Offset(x(0.15f), y(0.430f)),
        size = Size(d(0.70f), d(0.310f)),
        cornerRadius = CornerRadius(d(0.100f), d(0.100f)),
        style = Stroke(width = d(0.006f)),
    )
    drawRoundRect(
        color = darkGlass(palette, 0.50f),
        topLeft = Offset(x(0.19f), y(0.470f)),
        size = Size(d(0.62f), d(0.230f)),
        cornerRadius = CornerRadius(d(0.070f), d(0.070f)),
    )
    for (i in 0 until 3) {
        val center = Offset(x(0.300f + i * 0.200f), y(0.585f))
        drawCircle(color = lerp(palette.miniFill, ink, 0.30f), radius = d(0.070f), center = center)
        drawCircle(
            color = accent.copy(alpha = 0.45f + 0.25f * pulse),
            radius = d(0.070f),
            center = center,
            style = Stroke(width = d(0.010f)),
        )
        drawCircle(color = accent.copy(alpha = 0.85f), radius = d(0.022f), center = center)
    }
    // Upward waves.
    for (i in 0 until 2) {
        val radius = d(0.330f + i * 0.055f)
        drawArc(
            color = accent.copy(alpha = (0.42f - i * 0.14f) * (0.4f + 0.6f * pulse)),
            startAngle = 215f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(x(0.5f) - radius, y(0.62f) - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = d(0.016f), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawDriver(
    cx: Float,
    cy: Float,
    s: Float,
    palette: LibraryPalette,
    floatY: Float,
) {
    val center = Offset(cx, cy + floatY * s * 0.010f)
    val accent = palette.accent
    val ink = palette.primaryText
    fun d(f: Float) = f * s

    softShadow(cx, cy, s, 0.800f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(palette.miniFill, ink, 0.42f),
                lerp(palette.miniFill, ink, 0.14f),
            ),
            center = center,
            radius = d(0.250f),
        ),
        radius = d(0.250f),
        center = center,
    )
    drawCircle(color = ink.copy(alpha = 0.32f), radius = d(0.250f), center = center, style = Stroke(d(0.008f)))
    drawCircle(color = ink.copy(alpha = 0.22f), radius = d(0.195f), center = center, style = Stroke(d(0.008f)))
    drawCircle(color = accent.copy(alpha = 0.45f), radius = d(0.150f), center = center, style = Stroke(d(0.012f)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent, accent.copy(alpha = 0.55f)),
            center = Offset(center.x - d(0.025f), center.y - d(0.025f)),
            radius = d(0.090f),
        ),
        radius = d(0.085f),
        center = center,
    )
    drawCircle(color = darkGlass(palette, 0.85f), radius = d(0.026f), center = center)
}
