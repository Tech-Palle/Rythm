package com.techpalle.rythm.ui.player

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modern hyperrealistic redesigns of the three remaining hardware skins:
 * - Boombox: modern wireless speaker (anodised graphite, woven grille, copper drivers, glass display)
 * - Compact Disc: high-refraction modern optical disc
 * - Valve Amplifier: modern hybrid tube headphone amplifier (graphite chassis, copper, amber glow)
 */

private val Copper = Color(0xFFC98A5A)
private val CopperBright = Color(0xFFF0C39A)
private val Graphite = Color(0xFF1B1E21)
private val GraphiteDeep = Color(0xFF08090A)

// =============================================================================================
// Boombox -> modern portable acoustic speaker
// =============================================================================================

internal fun DrawScope.drawModernBoomboxBody(angle: Float, phase: Float, fraction: Float) {
    val w = size.width
    val h = size.height
    val left = w * 0.035f
    val top = h * 0.215f
    val bw = w * 0.93f
    val bh = h * 0.735f
    val bodyCorner = CornerRadius(30.dp.toPx(), 30.dp.toPx())
    val bodyRect = Rect(left, top, left + bw, top + bh)
    val bodyPath = Path().apply { addRoundRect(RoundRect(bodyRect, bodyCorner)) }

    // Soft floor shadow.
    drawSkinSoftShadow(Offset(left, top), Size(bw, bh), bodyCorner, spread = 13.dp.toPx(), offsetY = 7.dp.toPx(), alpha = 0.62f)

    // Leather carry strap loop rising behind the body.
    val strap = Path().apply {
        moveTo(w * 0.28f, h * 0.24f)
        cubicTo(w * 0.29f, h * 0.018f, w * 0.71f, h * 0.018f, w * 0.72f, h * 0.24f)
    }
    drawPath(strap, Color(0xFF0C0806).copy(alpha = 0.55f), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
    drawPath(strap, Brush.verticalGradient(listOf(Color(0xFF4A3424), Color(0xFF1F140D))), style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round))
    drawPath(strap, Color(0xFF9B7355).copy(alpha = 0.45f), style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round))

    // Machined aluminium unibody.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF3A3F45), Color(0xFF1F2226), Color(0xFF101214), Color(0xFF0A0B0D)),
            startY = top, endY = top + bh,
        ),
        topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = bodyCorner,
    )
    drawSkinBrushed(bodyRect, seed = 131, vertical = false, lines = 84, alpha = 0.055f)
    drawSkinSpeckle(133, 260, 0.04f, bodyRect)
    // Diamond-cut chamfer along the top edge.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f), Color.Transparent),
            startY = top, endY = top + 10.dp.toPx(),
        ),
        topLeft = Offset(left + 10.dp.toPx(), top + 1.dp.toPx()),
        size = Size(bw - 20.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF8B9299).copy(alpha = 0.55f),
        topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = bodyCorner,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawRoundRect(
        color = Copper.copy(alpha = 0.35f),
        topLeft = Offset(left + 4.dp.toPx(), top + 4.dp.toPx()),
        size = Size(bw - 8.dp.toPx(), bh - 8.dp.toPx()),
        cornerRadius = CornerRadius(27.dp.toPx(), 27.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )

    // Top control deck: copper scroll wheel and pill buttons.
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF25292D), Color(0xFF131517))),
        topLeft = Offset(left + bw * 0.06f, top + bh * 0.055f),
        size = Size(bw * 0.88f, bh * 0.085f),
        cornerRadius = CornerRadius(bh * 0.043f, bh * 0.043f),
    )
    for (i in 0 until 3) {
        val bx = left + bw * (0.11f + i * 0.065f)
        val by = top + bh * 0.097f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF4B5056), Color(0xFF1B1E21))),
            topLeft = Offset(bx - bw * 0.022f, by - bh * 0.018f),
            size = Size(bw * 0.044f, bh * 0.036f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawLine(
            Color.White.copy(alpha = 0.40f),
            Offset(bx - bw * 0.018f, by - bh * 0.017f), Offset(bx + bw * 0.018f, by - bh * 0.017f),
            0.8.dp.toPx(), cap = StrokeCap.Round,
        )
    }
    val dialCenter = Offset(left + bw * 0.85f, top + bh * 0.098f)
    val dialR = bh * 0.048f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(CopperBright, Copper, Color(0xFF5C3A20)),
            center = dialCenter - Offset(dialR * 0.3f, dialR * 0.35f), radius = dialR * 1.4f,
        ),
        radius = dialR, center = dialCenter,
    )
    drawCircle(Color(0xFF2A1A0E).copy(alpha = 0.8f), radius = dialR, center = dialCenter, style = Stroke(width = 0.8.dp.toPx()))
    drawLine(Color(0xFF2A1A0E), dialCenter, dialCenter + Offset(dialR * 0.65f, -dialR * 0.55f), 1.4.dp.toPx(), cap = StrokeCap.Round)
    // Power LED.
    val led = Offset(left + bw * 0.075f, top + bh * 0.097f)
    drawCircle(CopperBright.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = led)
    drawCircle(Color(0xFFFFB37A), radius = 2.dp.toPx(), center = led)

    // Woven acoustic grille across the lower two thirds.
    val grilleLeft = left + bw * 0.045f
    val grilleTop = top + bh * 0.195f
    val grilleWidth = bw * 0.91f
    val grilleHeight = bh * 0.735f
    val grilleRect = Rect(grilleLeft, grilleTop, grilleLeft + grilleWidth, grilleTop + grilleHeight)
    val grilleCorner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
    val grillePath = Path().apply { addRoundRect(RoundRect(grilleRect, grilleCorner)) }
    clipPath(grillePath) {
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF2E3236), Color(0xFF1C1F22), Color(0xFF121416))),
            topLeft = Offset(grilleLeft, grilleTop), size = Size(grilleWidth, grilleHeight), cornerRadius = grilleCorner,
        )
        drawFabricWeave(grilleRect, cell = 4.dp.toPx(), alpha = 0.17f)
    }
    // Grille recessed shadow and rim.
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(grilleLeft, grilleTop), size = Size(grilleWidth, grilleHeight), cornerRadius = grilleCorner,
        style = Stroke(width = 3.dp.toPx()),
    )
    drawRoundRect(
        color = Copper.copy(alpha = 0.55f),
        topLeft = Offset(grilleLeft, grilleTop), size = Size(grilleWidth, grilleHeight), cornerRadius = grilleCorner,
        style = Stroke(width = 1.dp.toPx()),
    )

    // Dual copper-ringed drivers showing through the cloth with live cone pulse.
    val level = 0.35f + 0.65f * vuLevel(phase, 1.6f)
    for ((i, xf) in listOf(0.175f, 0.825f).withIndex()) {
        val c = Offset(left + bw * xf, top + bh * 0.58f)
        val r = bw * (0.125f + 0.012f * level * if (i == 0) 1f else 0.8f)
        clipPath(grillePath) {
            drawCircle(Color(0xFF060708).copy(alpha = 0.72f), radius = r, center = c)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF323840), Color(0xFF16181B), Color(0xFF060708)),
                    center = c - Offset(r * 0.25f, r * 0.28f), radius = r * 1.4f,
                ),
                radius = r * 0.86f, center = c,
            )
            // Concentric driver ribs.
            for (ring in 1..5) {
                drawCircle(
                    color = Color(0xFF3D444C).copy(alpha = 0.5f),
                    radius = r * (0.24f + ring * 0.125f), center = c,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            // Copper trim ring with anisotropic sheen.
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(Copper, CopperBright, Color(0xFF7A4E2E), CopperBright, Copper, Color(0xFF5C3A20), CopperBright, Copper),
                    center = c,
                ),
                radius = r * 0.98f, center = c, style = Stroke(width = r * 0.13f),
            )
            drawCircle(Color.White.copy(alpha = 0.25f), radius = r * 0.60f, center = c, style = Stroke(width = 1.dp.toPx()))
            // Dust cap dome with specular highlight.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF6A727B), Color(0xFF23262A), Color(0xFF0A0B0C)),
                    center = c - Offset(r * 0.16f, r * 0.18f), radius = r * 0.55f,
                ),
                radius = r * 0.36f, center = c,
            )
            drawDomeHighlight(c - Offset(r * 0.10f, r * 0.12f), r * 0.32f, alpha = 0.30f)
            drawCircle(Copper.copy(alpha = 0.65f), radius = r * 0.38f, center = c, style = Stroke(width = 1.2.dp.toPx()))
        }
    }
    // Re-weave the cloth over the drivers so the grille sits in front.
    clipPath(grillePath) {
        drawFabricWeave(grilleRect, cell = 4.dp.toPx(), alpha = 0.13f)
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)),
                center = grilleRect.center, radius = grilleRect.width * 0.62f,
            ),
            topLeft = grilleRect.topLeft, size = grilleRect.size,
        )
    }

    // Glass display bridge in the centre with copper bezel; album art overlays this window.
    val dispLeft = w * 0.352f
    val dispTop = h * 0.405f
    val dispWidth = w * 0.296f
    val dispHeight = h * 0.235f
    val dispCorner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
    drawSkinSoftShadow(
        Offset(dispLeft, dispTop), Size(dispWidth, dispHeight), dispCorner,
        spread = 5.dp.toPx(), offsetY = 2.dp.toPx(), alpha = 0.55f,
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF2B3036), Color(0xFF0B0C0E))),
        topLeft = Offset(dispLeft, dispTop), size = Size(dispWidth, dispHeight), cornerRadius = dispCorner,
    )
    drawRoundRect(
        color = Copper.copy(alpha = 0.8f),
        topLeft = Offset(dispLeft, dispTop), size = Size(dispWidth, dispHeight), cornerRadius = dispCorner,
        style = Stroke(width = 1.4.dp.toPx()),
    )
    drawGlassStreak(Offset(dispLeft, dispTop), Size(dispWidth, dispHeight), dispCorner, alpha = 0.16f)

    // Segmented LED level meter above the display.
    val segCount = 14
    for (i in 0 until segCount) {
        val frac = i / (segCount - 1f)
        val lit = frac <= (0.25f + 0.75f * level)
        val sx = w * 0.372f + i * (w * 0.256f / segCount)
        drawRoundRect(
            color = if (lit) CopperBright.copy(alpha = 0.92f) else Copper.copy(alpha = 0.16f),
            topLeft = Offset(sx, h * 0.345f),
            size = Size(w * 0.011f, h * 0.013f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }

    // Machined side accents and bottom rubber feet.
    for (xf in listOf(0.012f, 0.988f)) {
        drawRoundRect(
            color = Copper.copy(alpha = 0.55f),
            topLeft = Offset(left + bw * xf - 2.dp.toPx(), top + bh * 0.30f),
            size = Size(4.dp.toPx(), bh * 0.42f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
    for (xf in listOf(0.18f, 0.82f)) {
        drawRoundRect(
            color = Color(0xFF050505),
            topLeft = Offset(left + bw * xf - bw * 0.07f, top + bh - 2.dp.toPx()),
            size = Size(bw * 0.14f, bh * 0.06f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
    }

    // Clear-coat gloss and ambient vignette.
    drawSkinGloss(Offset(left, top), Size(bw, bh), bodyCorner, alpha = 0.13f)
    drawSkinVignette(0.30f)
}

// =============================================================================================
// Compact Disc -> modern high-refraction optical disc
// =============================================================================================

internal fun DrawScope.drawModernCD() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.5f)
    val r = minOf(w, h) * 0.485f

    // Soft halo and ground shadow.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
            center = c + Offset(0f, r * 0.06f), radius = r * 1.20f,
        ),
        radius = r * 1.20f, center = c + Offset(0f, r * 0.06f),
    )

    // Outer polycarbonate edge ring (glassy, slightly frosted).
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(
                Color(0xFFE9EDF0).copy(alpha = 0.92f),
                Color(0xFFA9B2B9).copy(alpha = 0.86f),
                Color(0xFFF7F9FA).copy(alpha = 0.95f),
                Color(0xFF8F989F).copy(alpha = 0.85f),
                Color(0xFFDDE3E7).copy(alpha = 0.92f),
                Color(0xFFE9EDF0).copy(alpha = 0.92f),
            ),
            center = c,
        ),
        radius = r, center = c,
    )

    // Mirror/reactive data surface with anisotropic rainbow diffraction.
    val dataR = r * 0.925f
    val prism = listOf(
        Color(0xFF8FA8B8), Color(0xFFE8D6C2), Color(0xFFC8B9D9),
        Color(0xFF9AC7C1), Color(0xFFE4E7EA), Color(0xFFB7C4CF),
        Color(0xFFD9C0B0), Color(0xFF9FB3C4), Color(0xFFE7E1D7),
        Color(0xFF9FC8C4), Color(0xFF8FA8B8),
    )
    drawCircle(brush = Brush.sweepGradient(prism, center = c), radius = dataR, center = c)

    // Radial rainbow wedges: thin translucent arcs catching the light.
    val petals = listOf(
        Triple(18f, 26f, Color(0xFFFF8E7A)),
        Triple(58f, 22f, Color(0xFFFFD27A)),
        Triple(98f, 28f, Color(0xFF8CF0B4)),
        Triple(142f, 22f, Color(0xFF7FD4FF)),
        Triple(188f, 26f, Color(0xFFB49BFF)),
        Triple(234f, 22f, Color(0xFFFF9BD2)),
        Triple(282f, 26f, Color(0xFFFFC98A)),
        Triple(326f, 22f, Color(0xFF8AF0E4)),
    )
    for ((start, sweep, tint) in petals) {
        drawArc(
            color = tint.copy(alpha = 0.30f),
            startAngle = start, sweepAngle = sweep, useCenter = true,
            topLeft = Offset(c.x - dataR, c.y - dataR), size = Size(dataR * 2f, dataR * 2f),
            style = Stroke(width = dataR * 1.15f, cap = StrokeCap.Butt),
        )
    }

    // Fine concentric track grooves.
    var rr = r * 0.36f
    var idx = 0
    while (rr < dataR - 1.dp.toPx()) {
        drawCircle(
            color = if (idx % 3 == 0) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.055f),
            radius = rr, center = c, style = Stroke(width = 0.7.dp.toPx()),
        )
        rr += r * 0.0125f
        idx++
    }

    // Sweeping specular sheen that turns with the disc.
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(
                Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent,
                Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent,
                Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent,
            ),
            center = c,
        ),
        radius = dataR, center = c,
    )
    // Soft cross highlight.
    drawOval(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.36f), Color.Transparent),
            start = Offset(c.x - dataR, c.y - dataR), end = Offset(c.x + dataR * 0.2f, c.y + dataR * 0.1f),
        ),
        topLeft = Offset(c.x - dataR, c.y - dataR * 0.78f),
        size = Size(dataR * 2f, dataR * 0.42f),
    )

    // Clear clamping zone (no data) around the hub.
    val clampR = r * 0.345f
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(Color(0xFFD7DDE1), Color(0xFFF8FAFB), Color(0xFFB8C0C6), Color(0xFFEFF2F4), Color(0xFFD7DDE1)),
            center = c,
        ),
        radius = clampR, center = c,
    )
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = clampR, center = c, style = Stroke(width = 1.4.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.55f), radius = clampR - 2.dp.toPx(), center = c, style = Stroke(width = 0.8.dp.toPx()))
    // Stacking ring embossed in the clear zone.
    drawCircle(
        color = Color(0xFF8A949C).copy(alpha = 0.45f),
        radius = r * 0.285f, center = c, style = Stroke(width = 1.1.dp.toPx()),
    )
    // Matrix code dashes around the hub.
    for (i in 0 until 28) {
        val a = Math.toRadians(i * (360.0 / 28.0))
        val r0 = clampR * 0.88f
        val len = if (i % 3 == 0) clampR * 0.10f else clampR * 0.05f
        drawLine(
            Color(0xFF4B555D).copy(alpha = 0.55f),
            Offset(c.x + cos(a).toFloat() * r0, c.y + sin(a).toFloat() * r0),
            Offset(c.x + cos(a).toFloat() * (r0 + len), c.y + sin(a).toFloat() * (r0 + len)),
            1.2.dp.toPx(),
        )
    }

    // Hub ring, clamping teeth and spindle hole.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFF4F6F7), Color(0xFFC0C8CE), Color(0xFF7E878E)),
            center = c - Offset(r * 0.03f, r * 0.02f), radius = r * 0.19f,
        ),
        radius = r * 0.155f, center = c,
    )
    for (i in 0 until 24) {
        val a = Math.toRadians(i * 15.0)
        drawCircle(
            color = Color(0xFF6F7880).copy(alpha = 0.45f),
            radius = r * 0.012f,
            center = Offset(c.x + cos(a).toFloat() * r * 0.125f, c.y + sin(a).toFloat() * r * 0.125f),
        )
    }
    drawCircle(Color(0xFF1A1D20), radius = r * 0.095f, center = c)
    drawCircle(Color(0xFF2C3135), radius = r * 0.080f, center = c, style = Stroke(width = 1.2.dp.toPx()))
    drawCircle(Color(0xFF08090A), radius = r * 0.065f, center = c)
    // Inner bevel of the hole.
    drawCircle(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.White.copy(alpha = 0.15f)),
            start = Offset(c.x - r * 0.06f, c.y - r * 0.06f), end = Offset(c.x + r * 0.06f, c.y + r * 0.06f),
        ),
        radius = r * 0.065f, center = c, style = Stroke(width = 2.dp.toPx()),
    )

    // Crisp outer edge bevel and top-left rim light.
    drawCircle(Color.White.copy(alpha = 0.55f), radius = r - 0.7.dp.toPx(), center = c, style = Stroke(width = 1.4.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(width = 1.dp.toPx()))
    drawArc(
        color = Color.White.copy(alpha = 0.65f),
        startAngle = 195f, sweepAngle = 60f, useCenter = false,
        topLeft = Offset(c.x - r * 0.985f, c.y - r * 0.985f), size = Size(r * 1.97f, r * 1.97f),
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Subtle surface grain and vignette.
    drawSkinSpeckle(151, 200, 0.035f)
    drawSkinVignette(0.18f)
}

// =============================================================================================
// Valve Amplifier -> modern hybrid tube headphone amplifier
// =============================================================================================

internal fun DrawScope.drawModernAmpPanel(levelLeft: Float, levelRight: Float) {
    val w = size.width
    val h = size.height
    val left = w * 0.02f
    val top = h * 0.05f
    val bw = w * 0.96f
    val bh = h * 0.88f
    val corner = CornerRadius(16.dp.toPx(), 16.dp.toPx())
    val bodyRect = Rect(left, top, left + bw, top + bh)

    drawSkinSoftShadow(Offset(left, top), Size(bw, bh), corner, spread = 10.dp.toPx(), offsetY = 5.dp.toPx(), alpha = 0.60f)
    // Monolithic graphite chassis with a machined copper inlay line.
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF34383D), Color(0xFF1A1D20), Color(0xFF0A0B0D))),
        topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = corner,
    )
    drawSkinBrushed(bodyRect, seed = 171, vertical = false, lines = 80, alpha = 0.05f)
    drawSkinSpeckle(173, 240, 0.04f, bodyRect)
    drawRoundRect(
        color = Color(0xFF9BA3AA).copy(alpha = 0.45f),
        topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = corner,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent), startY = top, endY = top + 8.dp.toPx()),
        topLeft = Offset(left + 12.dp.toPx(), top + 1.dp.toPx()),
        size = Size(bw - 24.dp.toPx(), 4.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    drawRoundRect(
        color = Copper.copy(alpha = 0.55f),
        topLeft = Offset(left + 6.dp.toPx(), top + 6.dp.toPx()),
        size = Size(bw - 12.dp.toPx(), bh - 12.dp.toPx()),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(width = 0.9.dp.toPx()),
    )

    // Recessed face plate (satin dark aluminium).
    val faceLeft = w * 0.075f
    val faceTop = h * 0.085f
    val faceWidth = w * 0.85f
    val faceHeight = h * 0.81f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF262A2E), Color(0xFF141619), Color(0xFF0B0C0E))),
        topLeft = Offset(faceLeft, faceTop), size = Size(faceWidth, faceHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    val faceRect = Rect(faceLeft, faceTop, faceLeft + faceWidth, faceTop + faceHeight)
    drawSkinBrushed(faceRect, seed = 177, vertical = false, lines = 90, alpha = 0.05f)
    drawSkinSpeckle(179, 200, 0.04f, faceRect)
    drawRoundRect(
        color = Color(0xFF050607).copy(alpha = 0.7f),
        topLeft = Offset(faceLeft, faceTop), size = Size(faceWidth, faceHeight),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 2.dp.toPx()),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = Offset(faceLeft + 1.dp.toPx(), faceTop + 1.dp.toPx()),
        size = Size(faceWidth - 2.dp.toPx(), faceHeight - 2.dp.toPx()),
        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )

    // Corner hex screws.
    for ((i, pos) in listOf(
        Offset(faceLeft + 9.dp.toPx(), faceTop + 9.dp.toPx()),
        Offset(faceLeft + faceWidth - 9.dp.toPx(), faceTop + 9.dp.toPx()),
        Offset(faceLeft + 9.dp.toPx(), faceTop + faceHeight - 9.dp.toPx()),
        Offset(faceLeft + faceWidth - 9.dp.toPx(), faceTop + faceHeight - 9.dp.toPx()),
    ).withIndex()) {
        drawScrewHead(pos, radius = 3.dp.toPx(), slotAngleRad = 0.3f + i * 0.8f, tint = Color(0xFFB9B2A8))
    }

    // Two modern glass VU meters in the same geometry as before, so the L / R overlays align.
    val meterTop = faceTop + faceHeight * 0.22f
    val meterHeight = faceHeight * 0.50f
    val meterWidth = faceWidth * 0.40f
    val leftMeter = Offset(faceLeft + faceWidth * 0.055f, meterTop)
    val rightMeter = Offset(faceLeft + faceWidth * 0.545f, meterTop)
    drawModernVuMeter(leftMeter, Size(meterWidth, meterHeight), levelLeft)
    drawModernVuMeter(rightMeter, Size(meterWidth, meterHeight), levelRight)

    // Centre vacuum tube glowing between the meters.
    val tubeCenter = Offset(w * 0.5f, h * 0.50f)
    val tubeW = w * 0.045f
    val tubeH = h * 0.30f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFF9A4D).copy(alpha = 0.30f), Color.Transparent),
            center = tubeCenter, radius = tubeH * 0.9f,
        ),
        radius = tubeH * 0.9f, center = tubeCenter,
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF3A2312), Color(0xFFFF9A4D).copy(alpha = 0.85f), Color(0xFFFFD9A8), Color(0xFF4A2A14)),
            startY = tubeCenter.y - tubeH * 0.5f, endY = tubeCenter.y + tubeH * 0.5f,
        ),
        topLeft = Offset(tubeCenter.x - tubeW * 0.5f, tubeCenter.y - tubeH * 0.5f),
        size = Size(tubeW, tubeH),
        cornerRadius = CornerRadius(tubeW * 0.5f, tubeW * 0.5f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), startY = tubeCenter.y - tubeH * 0.5f, endY = tubeCenter.y),
        topLeft = Offset(tubeCenter.x - tubeW * 0.42f, tubeCenter.y - tubeH * 0.46f),
        size = Size(tubeW * 0.16f, tubeH * 0.7f),
        cornerRadius = CornerRadius(tubeW * 0.08f, tubeW * 0.08f),
    )
    drawRoundRect(
        color = Copper.copy(alpha = 0.75f),
        topLeft = Offset(tubeCenter.x - tubeW * 0.58f, tubeCenter.y - tubeH * 0.52f),
        size = Size(tubeW * 1.16f, tubeH * 1.04f),
        cornerRadius = CornerRadius(tubeW * 0.5f, tubeW * 0.5f),
        style = Stroke(width = 1.2.dp.toPx()),
    )

    // Copper hairline accents and clear-coat gloss.
    drawSkinGloss(Offset(left, top), Size(bw, bh), corner, alpha = 0.13f)
    drawSkinVignette(0.26f)
}

private fun DrawScope.drawModernVuMeter(topLeft: Offset, meterSize: Size, level: Float) {
    val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())
    // Copper-trimmed glass capsule.
    drawRoundRect(
        brush = Brush.linearGradient(listOf(CopperBright, Copper, Color(0xFF5C3A20), CopperBright)),
        topLeft = topLeft, size = meterSize, cornerRadius = corner,
    )
    val inset = 2.dp.toPx()
    val face = Rect(
        topLeft.x + inset, topLeft.y + inset,
        topLeft.x + meterSize.width - inset, topLeft.y + meterSize.height - inset,
    )
    val faceCorner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
    // Warm amber-backlit smoked glass face.
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE2AE), Color(0xFFE8AE62), Color(0xFF6B3E17), Color(0xFF1B0F07)),
            center = Offset(face.center.x, face.bottom - face.height * 0.18f),
            radius = face.width * 0.95f,
        ),
        topLeft = Offset(face.left, face.top), size = Size(face.width, face.height), cornerRadius = faceCorner,
    )
    // Inner shadow at the top of the glass.
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.50f), Color.Transparent),
            startY = face.top, endY = face.top + face.height * 0.30f,
        ),
        topLeft = Offset(face.left, face.top), size = Size(face.width, face.height), cornerRadius = faceCorner,
    )

    // Scale arc and ticks.
    val pivot = Offset(face.center.x, face.top + face.height * 0.93f)
    val radius = minOf(face.width * 0.80f, face.height * 0.82f)
    val arcRect = Rect(pivot.x - radius, pivot.y - radius, pivot.x + radius, pivot.y + radius)
    drawArc(
        color = Color(0xFF2A180B), startAngle = 205f, sweepAngle = 130f, useCenter = false,
        topLeft = Offset(arcRect.left, arcRect.top), size = Size(arcRect.width, arcRect.height),
        style = Stroke(width = 1.6.dp.toPx()),
    )
    for (i in 0..12) {
        val a = Math.toRadians(205.0 + i * (130.0 / 12.0))
        val isMajor = i % 2 == 0
        val r0 = radius * (1f - if (isMajor) 0.10f else 0.06f)
        drawLine(
            color = if (i >= 10) Color(0xFFC73A2B) else Color(0xFF2A180B),
            start = Offset(pivot.x + cos(a).toFloat() * r0, pivot.y + sin(a).toFloat() * r0),
            end = Offset(pivot.x + cos(a).toFloat() * radius, pivot.y + sin(a).toFloat() * radius),
            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    // Needle with soft shadow and copper core.
    val needleAngle = 205.0 + 130.0 * level.coerceIn(0f, 1f)
    rotate(degrees = needleAngle.toFloat(), pivot = pivot) {
        drawLine(
            Color.Black.copy(alpha = 0.35f), pivot,
            pivot + Offset(radius * 0.94f, 1.4.dp.toPx()),
            2.2.dp.toPx(), cap = StrokeCap.Round,
        )
        drawLine(
            Color(0xFF170F09), pivot, pivot + Offset(radius * 0.93f, 0f),
            1.4.dp.toPx(), cap = StrokeCap.Round,
        )
        drawLine(
            Color(0xFFC73A2B), pivot + Offset(radius * 0.64f, 0f), pivot + Offset(radius * 0.93f, 0f),
            1.1.dp.toPx(), cap = StrokeCap.Round,
        )
    }
    drawCircle(Color(0xFF1A110A), radius = 4.2.dp.toPx(), center = pivot)
    drawCircle(Copper, radius = 2.6.dp.toPx(), center = pivot)
    drawDomeHighlight(pivot, 2.dp.toPx(), alpha = 0.35f)

    // Glass reflection, dust and rim.
    drawGlassStreak(Offset(face.left, face.top), Size(face.width, face.height), faceCorner, alpha = 0.24f)
    clipPath(Path().apply { addRoundRect(RoundRect(face, faceCorner)) }) {
        drawSkinSpeckle(191, 90, 0.04f, face)
    }
    drawRoundRect(
        color = Color(0xFF0B0805).copy(alpha = 0.85f),
        topLeft = Offset(face.left, face.top), size = Size(face.width, face.height),
        cornerRadius = faceCorner, style = Stroke(width = 1.dp.toPx()),
    )
}
