package com.techpalle.rythm.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure helpers for the "Aura" modern screen skin. Keeping the waveform profile and the
 * artwork-reactive palette rules here makes them deterministic per track and keeps the
 * kinetic seek bar, aurora backdrop and their unit tests on one shared formula.
 */
internal object AuraSkinLogic {
    const val WAVE_BARS = 32
    const val FULL_TURN = (Math.PI * 2.0).toFloat()

    private val CoolIndigo = Color(0xFF5B6CFF)

    data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

    private fun hash(seed: Long, index: Int): Float {
        var x = seed * 374761393L + index * 668265263L
        x = (x xor (x shr 13)) * 1274126177L
        x = x xor (x shr 16)
        return (x and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat()
    }

    /**
     * Height (0..1) for one waveform bar. The base profile is stable for a song, while [phaseTurns]
     * and [motion] add a live wobble that fades smoothly to zero when playback pauses.
     */
    fun waveAmplitude(
        songId: Long,
        index: Int,
        count: Int = WAVE_BARS,
        phaseTurns: Float = 0f,
        motion: Float = 0f,
    ): Float {
        val bars = count.coerceAtLeast(1)
        val safeIndex = index.coerceIn(0, bars - 1)
        val seed = songId * 2654435761L
        val a = hash(seed, safeIndex)
        val b = hash(seed + 17L, safeIndex)
        val profile = 0.20f + 0.58f * a * (0.55f + 0.45f * b)
        // Gentle arc envelope so the strip reads as a waveform rather than noise.
        val contour = 0.72f + 0.28f * sin(Math.PI * (safeIndex + 0.5) / bars).toFloat()
        val live = motion.coerceIn(0f, 1f) * (
            0.15f * sin((phaseTurns.toDouble() + safeIndex * 0.071) * 2.0 * Math.PI).toFloat() +
                0.07f * sin((phaseTurns.toDouble() * 1.7 - safeIndex * 0.113) * 2.0 * Math.PI).toFloat()
            )
        return (profile * contour + live).coerceIn(0.08f, 1f)
    }

    fun toHsl(color: Color): Hsl {
        val r = color.red
        val g = color.green
        val b = color.blue
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val l = (hi + lo) / 2f
        if (hi == lo) return Hsl(0f, 0f, l)
        val d = hi - lo
        val s = if (l > 0.5f) d / (2f - hi - lo) else d / (hi + lo)
        val h = when (hi) {
            r -> ((g - b) / d + if (g < b) 6f else 0f) / 6f
            g -> ((b - r) / d + 2f) / 6f
            else -> ((r - g) / d + 4f) / 6f
        }
        return Hsl(h * 360f, s, l)
    }

    fun fromHsl(hue: Float, saturation: Float, lightness: Float): Color {
        val h = (((hue % 360f) + 360f) % 360f) / 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        if (s == 0f) return Color(l, l, l, 1f)
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        fun channel(t: Float): Float {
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
        return Color(channel(h + 1f / 3f), channel(h), channel(h - 1f / 3f), 1f)
    }

    /**
     * Turns the artwork-extracted accent into a luminous, saturated tone so noisy or washed-out
     * cover art never dulls the skin. Near-grey artwork falls back to the app palette's hue.
     */
    fun vividAccent(extracted: Color, baseAccent: Color): Color {
        val e = toHsl(extracted)
        val b = toHsl(baseAccent)
        val artworkHasHue = e.saturation >= 0.14f && e.lightness in 0.06f..0.94f
        val hue = if (artworkHasHue) e.hue else b.hue
        val saturation = if (artworkHasHue) {
            e.saturation.coerceIn(0.68f, 0.86f)
        } else {
            max(0.62f, b.saturation).coerceAtMost(0.84f)
        }
        val lightness = if (artworkHasHue) {
            e.lightness.coerceIn(0.58f, 0.68f)
        } else {
            b.lightness.coerceIn(0.60f, 0.68f)
        }
        return fromHsl(hue, saturation, lightness)
    }

    /** Analogous warm companion (rose/amber side) for the aurora's second light orb. */
    fun warmCompanion(accent: Color): Color {
        val hsl = toHsl(accent)
        return fromHsl(
            hue = hsl.hue - 34f,
            saturation = (hsl.saturation * 0.96f).coerceIn(0.55f, 0.90f),
            lightness = (hsl.lightness + 0.03f).coerceIn(0.55f, 0.72f),
        )
    }

    /** Cool indigo companion for the aurora's third light orb and depth shading. */
    fun coolCompanion(accent: Color): Color = lerp(accent, CoolIndigo, 0.58f)
}
