package com.techpalle.rythm.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/** Resolved colors for the full player background/content tint. */
data class PlayerColors(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val onContainerMuted: Color,
)

/** Fallback to theme colors when no artwork or extraction fails. */
fun defaultPlayerColors(
    primary: Color,
    surface: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
): PlayerColors = PlayerColors(
    accent = primary,
    container = surface,
    onContainer = onSurface,
    onContainerMuted = onSurfaceVariant,
)

/**
 * Pure color resolver: picks an artwork-derived container color and guarantees
 * text contrast >= 4.5:1 against it. Falls back to [fallback] when swatches are unusable.
 */
fun resolvePlayerColors(
    swatches: PlayerPaletteSwatches?,
    isDark: Boolean,
    fallback: PlayerColors,
): PlayerColors {
    if (swatches == null) return fallback
    val candidate = swatches.bestContainer() ?: return fallback
    val container = ensureContainerTone(candidate, isDark)
    val onContainer = ensureContrast(Color.White, container, 4.5f)
        ?: ensureContrast(Color.Black, container, 4.5f)
        ?: if (container.luminance() > 0.4f) Color.Black else Color.White
    val muted = onContainer.copy(alpha = 0.78f)
    val mutedOpaque = blendOver(muted, container)
    val onMuted = if (contrastRatio(mutedOpaque, container) >= 4.5f) muted else onContainer
    val accent = swatches.bestAccent() ?: fallback.accent
    val accentOnContainer = if (contrastRatio(accent, container) >= 3.0f) accent else onContainer
    return PlayerColors(
        accent = accentOnContainer,
        container = container,
        onContainer = onContainer,
        onContainerMuted = onMuted,
    )
}

data class PlayerPaletteSwatches(
    val vibrant: Int?,
    val darkVibrant: Int?,
    val lightVibrant: Int?,
    val muted: Int?,
    val darkMuted: Int?,
    val lightMuted: Int?,
    val dominant: Int?,
) {
    fun bestContainer(): Color? {
        val argb = darkVibrant ?: darkMuted ?: vibrant ?: muted ?: dominant ?: lightMuted ?: lightVibrant
        return argb?.let { Color(it) }
    }

    fun bestAccent(): Color? {
        val argb = vibrant ?: lightVibrant ?: darkVibrant ?: muted ?: dominant
        return argb?.let { Color(it) }
    }
}

private fun ensureContainerTone(color: Color, isDark: Boolean): Color {
    val hsl = color.toHsl()
    if (isDark) {
        hsl[2] = min(hsl[2], 0.28f)
        hsl[1] = min(hsl[1], 0.55f)
    } else {
        hsl[2] = max(hsl[2], 0.82f)
        hsl[1] = min(hsl[1], 0.40f)
    }
    return hslToColor(hsl)
}

private fun ensureContrast(foreground: Color, background: Color, minRatio: Float): Color? {
    if (contrastRatio(foreground, background) >= minRatio) return foreground
    val towardWhite = blendToward(foreground, Color.White, background, minRatio)
    if (towardWhite != null) return towardWhite
    return blendToward(foreground, Color.Black, background, minRatio)
}

private fun blendToward(
    start: Color,
    target: Color,
    background: Color,
    minRatio: Float,
): Color? {
    var best: Color? = null
    for (i in 1..20) {
        val t = i / 20f
        val c = blend(start, target, t)
        if (contrastRatio(c, background) >= minRatio) return c
        best = c
    }
    return best?.takeIf { contrastRatio(it, background) >= minRatio }
}

private fun blend(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private fun blendOver(foreground: Color, background: Color): Color {
    val a = foreground.alpha
    return Color(
        red = foreground.red * a + background.red * (1f - a),
        green = foreground.green * a + background.green * (1f - a),
        blue = foreground.blue * a + background.blue * (1f - a),
        alpha = 1f,
    )
}

fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance() + 0.05f
    val l2 = background.luminance() + 0.05f
    return max(l1, l2) / min(l1, l2)
}

private fun Color.toHsl(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = max(r, max(g, b))
    val min = min(r, min(g, b))
    val l = (max + min) / 2f
    if (max == min) return floatArrayOf(0f, 0f, l)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
    return floatArrayOf(h * 360f, s, l)
}

private fun hslToColor(hsl: FloatArray): Color {
    val h = hsl[0] / 360f
    val s = hsl[1]
    val l = hsl[2]
    if (s == 0f) return Color(l, l, l, 1f)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun hue(t: Float): Float {
        var tt = t
        if (tt < 0f) tt += 1f
        if (tt > 1f) tt -= 1f
        return when {
            tt < 1f / 6f -> p + (q - p) * 6f * tt
            tt < 1f / 2f -> q
            tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
            else -> p
        }
    }
    return Color(hue(h + 1f / 3f), hue(h), hue(h - 1f / 3f), 1f)
}
