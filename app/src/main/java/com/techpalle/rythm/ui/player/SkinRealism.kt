package com.techpalle.rythm.ui.player

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared procedural realism helpers: material grain, brushed metal, wood, glass gloss, soft
 * shadows, vignettes and detailed screw heads. All noise is deterministic so frames stay stable.
 */

private fun hash01(seed: Int, i: Int): Float {
    var x = seed * 374761393 + i * 668265263
    x = (x xor (x shr 13)) * 1274126177
    x = x xor (x shr 16)
    return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

/** Fine material speckle (plastic / paper / metal powder). Two batched point draws only. */
internal fun DrawScope.drawSkinSpeckle(
    seed: Int,
    count: Int,
    alpha: Float,
    bounds: Rect = Rect(0f, 0f, size.width, size.height),
) {
    if (count <= 0 || bounds.width <= 0f || bounds.height <= 0f) return
    val light = ArrayList<Offset>(count / 2 + 1)
    val dark = ArrayList<Offset>(count / 2 + 1)
    for (i in 0 until count) {
        val x = bounds.left + hash01(seed, i * 2) * bounds.width
        val y = bounds.top + hash01(seed + 17, i * 2 + 1) * bounds.height
        if (hash01(seed + 41, i) > 0.5f) light.add(Offset(x, y)) else dark.add(Offset(x, y))
    }
    val dot = 1.15.dp.toPx()
    drawPoints(light, PointMode.Points, Color.White.copy(alpha = alpha), strokeWidth = dot, cap = StrokeCap.Round)
    drawPoints(dark, PointMode.Points, Color.Black.copy(alpha = alpha * 1.15f), strokeWidth = dot, cap = StrokeCap.Round)
}

/** Directional brushed-metal hairlines (vertical or horizontal). */
internal fun DrawScope.drawSkinBrushed(
    bounds: Rect,
    seed: Int,
    vertical: Boolean,
    lines: Int = 70,
    light: Color = Color.White,
    dark: Color = Color.Black,
    alpha: Float = 0.10f,
) {
    if (bounds.width <= 0f || bounds.height <= 0f) return
    for (i in 0 until lines) {
        val t = hash01(seed, i)
        val a = alpha * (0.35f + hash01(seed + 9, i) * 0.9f)
        val c = if (i % 2 == 0) light.copy(alpha = a) else dark.copy(alpha = a * 0.8f)
        if (vertical) {
            val x = bounds.left + t * bounds.width
            val y0 = bounds.top + hash01(seed + 3, i) * bounds.height * 0.25f
            val y1 = bounds.bottom - hash01(seed + 5, i) * bounds.height * 0.25f
            drawLine(c, Offset(x, y0), Offset(x, y1), strokeWidth = 0.8.dp.toPx())
        } else {
            val y = bounds.top + t * bounds.height
            val x0 = bounds.left + hash01(seed + 3, i) * bounds.width * 0.25f
            val x1 = bounds.right - hash01(seed + 5, i) * bounds.width * 0.25f
            drawLine(c, Offset(x0, y), Offset(x1, y), strokeWidth = 0.8.dp.toPx())
        }
    }
}

/** Soft multi-layer drop shadow under a rounded hardware body. */
internal fun DrawScope.drawSkinSoftShadow(
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    spread: Float = 8.dp.toPx(),
    offsetY: Float = 5.dp.toPx(),
    alpha: Float = 0.42f,
) {
    val layers = 6
    for (i in layers downTo 1) {
        val grow = spread * i / layers
        drawRoundRect(
            color = Color.Black.copy(alpha = alpha * (1f - i.toFloat() / (layers + 1.5f)) * 0.55f),
            topLeft = topLeft + Offset(-grow, -grow + offsetY),
            size = Size(size.width + grow * 2f, size.height + grow * 2f),
            cornerRadius = CornerRadius(cornerRadius.x + grow, cornerRadius.y + grow),
        )
    }
}

/** Darkened lens vignette over the whole canvas. */
internal fun DrawScope.drawSkinVignette(strength: Float = 0.35f, tint: Color = Color.Black) {
    if (strength <= 0f) return
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Transparent, tint.copy(alpha = strength)),
            center = Offset(size.width * 0.5f, size.height * 0.42f),
            radius = kotlin.math.max(size.width, size.height) * 0.78f,
        ),
    )
}

/** Diagonal glossy sweep clipped to a rounded rectangle (lacquer / glass / plastic sheen). */
internal fun DrawScope.drawSkinGloss(
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    alpha: Float = 0.20f,
    tint: Color = Color.White,
) {
    val rect = Rect(topLeft, size)
    val path = Path().apply { addRoundRect(RoundRect(rect, cornerRadius)) }
    clipPath(path) {
        drawRect(
            brush = Brush.linearGradient(
                0f to Color.Transparent,
                0.34f to Color.Transparent,
                0.46f to tint.copy(alpha = alpha),
                0.54f to tint.copy(alpha = alpha * 0.55f),
                0.64f to Color.Transparent,
                1f to Color.Transparent,
                start = Offset(rect.left, rect.top),
                end = Offset(rect.right, rect.bottom),
            ),
            topLeft = topLeft,
            size = size,
        )
        // Thin bright top edge, as light catching the bevel.
        drawLine(
            color = tint.copy(alpha = alpha * 1.1f),
            start = Offset(rect.left + cornerRadius.x, rect.top + 1.dp.toPx()),
            end = Offset(rect.right - cornerRadius.x, rect.top + 1.dp.toPx()),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Glass reflection streak with a secondary thin highlight. */
internal fun DrawScope.drawGlassStreak(
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    alpha: Float = 0.18f,
) {
    val rect = Rect(topLeft, size)
    val path = Path().apply { addRoundRect(RoundRect(rect, cornerRadius)) }
    clipPath(path) {
        drawRect(
            brush = Brush.linearGradient(
                0f to Color.Transparent,
                0.20f to Color.White.copy(alpha = alpha * 0.55f),
                0.28f to Color.White.copy(alpha = alpha),
                0.33f to Color.Transparent,
                0.58f to Color.Transparent,
                0.62f to Color.White.copy(alpha = alpha * 0.35f),
                0.65f to Color.Transparent,
                1f to Color.Transparent,
                start = Offset(rect.left, rect.top),
                end = Offset(rect.right, rect.bottom * 0.9f),
            ),
            topLeft = topLeft,
            size = size,
        )
    }
}

/** Realistic wood grain (wavy dark lines, soft figure bands, optional knots). */
internal fun DrawScope.drawWoodGrain(
    bounds: Rect,
    seed: Int,
    dark: Color,
    light: Color,
    horizontal: Boolean = true,
    lines: Int = 34,
    knots: Int = 2,
) {
    if (bounds.width <= 0f || bounds.height <= 0f) return
    val length = if (horizontal) bounds.width else bounds.height
    val span = if (horizontal) bounds.height else bounds.width
    val path = Path()
    val pathLight = Path()
    for (i in 0 until lines) {
        val base = bounds.top + (if (horizontal) 0f else bounds.left) + span * (i + 0.5f) / lines
        val amp = span * (0.008f + hash01(seed, i) * 0.02f)
        val freq = 1.6f + hash01(seed + 2, i) * 2.2f
        val phase = hash01(seed + 4, i) * 6.28f
        val target = if (i % 3 == 0) pathLight else path
        val steps = 26
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val along = t * length
            val wobble = sin(t * freq * 6.283f + phase) * amp + sin(t * freq * 2.3f + phase * 1.7f) * amp * 0.45f
            val x: Float
            val y: Float
            if (horizontal) {
                x = bounds.left + along
                y = base + wobble
            } else {
                x = base + wobble
                y = bounds.top + along
            }
            if (s == 0) target.moveTo(x, y) else target.lineTo(x, y)
        }
    }
    clipPath(Path().apply { addRect(bounds) }) {
        drawPath(path, dark.copy(alpha = 0.26f), style = Stroke(width = 1.dp.toPx()))
        drawPath(pathLight, light.copy(alpha = 0.16f), style = Stroke(width = 1.6.dp.toPx()))
    }
    for (k in 0 until knots) {
        val kx = bounds.left + (0.2f + hash01(seed + 31, k) * 0.6f) * bounds.width
        val ky = bounds.top + (0.25f + hash01(seed + 37, k) * 0.5f) * bounds.height
        val r = span * 0.07f
        for (ring in 0 until 4) {
            drawOval(
                color = dark.copy(alpha = 0.16f - ring * 0.03f),
                topLeft = Offset(kx - r * (1f + ring * 0.45f), ky - r * 0.55f * (1f + ring * 0.45f)),
                size = Size(r * 2f * (1f + ring * 0.45f), r * 1.1f * (1f + ring * 0.45f)),
                style = Stroke(width = 0.9.dp.toPx()),
            )
        }
    }
}

/** Woven speaker-cloth texture. */
internal fun DrawScope.drawFabricWeave(
    bounds: Rect,
    cell: Float = 5.dp.toPx(),
    dark: Color = Color.Black,
    light: Color = Color.White,
    alpha: Float = 0.16f,
) {
    if (bounds.width <= 0f || bounds.height <= 0f) return
    clipPath(Path().apply { addRect(bounds) }) {
        var x = bounds.left
        var i = 0
        while (x <= bounds.right) {
            drawLine(
                if (i % 2 == 0) dark.copy(alpha = alpha) else light.copy(alpha = alpha * 0.8f),
                Offset(x, bounds.top), Offset(x, bounds.bottom),
                strokeWidth = 1.1.dp.toPx(),
            )
            x += cell
            i++
        }
        var y = bounds.top
        i = 0
        while (y <= bounds.bottom) {
            drawLine(
                if (i % 2 == 0) dark.copy(alpha = alpha * 0.9f) else light.copy(alpha = alpha * 0.55f),
                Offset(bounds.left, y), Offset(bounds.right, y),
                strokeWidth = 1.1.dp.toPx(),
            )
            y += cell
            i++
        }
        // Soft dome shading for the grille cloth.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(light.copy(alpha = 0.10f), Color.Transparent, dark.copy(alpha = 0.32f)),
                center = bounds.center,
                radius = kotlin.math.max(bounds.width, bounds.height) * 0.62f,
            ),
            topLeft = bounds.topLeft,
            size = bounds.size,
        )
        drawSkinSpeckle(seed = 77, count = 140, alpha = alpha * 0.5f, bounds = bounds)
    }
}

/** Detailed machine screw: recessed seat, metal dome, slot and specular glint. */
internal fun DrawScope.drawScrewHead(
    center: Offset,
    radius: Float = 3.dp.toPx(),
    slotAngleRad: Float = 0.7f,
    tint: Color = Color(0xFFB6ADA0),
) {
    drawCircle(Color.Black.copy(alpha = 0.45f), radius = radius * 1.35f, center = center + Offset(0f, radius * 0.25f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tint, tint.copy(alpha = 0.72f), Color(0xFF38322B)),
            center = center - Offset(radius * 0.35f, radius * 0.35f),
            radius = radius * 1.5f,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(Color(0xFF241F1A).copy(alpha = 0.8f), radius = radius, center = center, style = Stroke(width = 0.7.dp.toPx()))
    rotate(degrees = Math.toDegrees(slotAngleRad.toDouble()).toFloat(), pivot = center) {
        drawLine(
            Color(0xFF1E1915).copy(alpha = 0.85f),
            Offset(center.x - radius * 0.72f, center.y),
            Offset(center.x + radius * 0.72f, center.y),
            strokeWidth = radius * 0.34f,
            cap = StrokeCap.Round,
        )
        drawLine(
            Color.White.copy(alpha = 0.30f),
            Offset(center.x - radius * 0.65f, center.y + radius * 0.16f),
            Offset(center.x + radius * 0.65f, center.y + radius * 0.16f),
            strokeWidth = 0.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    // Specular arc on the screw dome.
    drawArc(
        color = Color.White.copy(alpha = 0.55f),
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.72f, center.y - radius * 0.72f),
        size = Size(radius * 1.44f, radius * 1.44f),
        style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round),
    )
}

/** Small rounded highlight used on knobs, caps and buttons. */
internal fun DrawScope.drawDomeHighlight(center: Offset, radius: Float, alpha: Float = 0.35f) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.25f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/** Hairline engraved label text guide (realistic print registration shadow). */
internal fun DrawScope.drawEngravedLine(start: Offset, end: Offset, light: Color, dark: Color) {
    drawLine(dark.copy(alpha = 0.55f), start + Offset(0f, 0.8.dp.toPx()), end + Offset(0f, 0.8.dp.toPx()), 1.dp.toPx())
    drawLine(light.copy(alpha = 0.45f), start, end, 0.9.dp.toPx())
}

/** Deterministic pseudo random helper for callers that need per-index variation. */
internal fun skinNoise(seed: Int, index: Int): Float = hash01(seed, index)

@Suppress("unused")
private fun unusedAbs(v: Float): Float = abs(v) + cos(0f) * 0f + sin(0f) * 0f
