package com.techpalle.rythm

import androidx.compose.ui.graphics.Color
import com.techpalle.rythm.ui.player.PlayerColors
import com.techpalle.rythm.ui.player.PlayerPaletteSwatches
import com.techpalle.rythm.ui.player.contrastRatio
import com.techpalle.rythm.ui.player.resolvePlayerColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class PlayerColorLogicTest {


    private fun luminanceOf(c: Color): Float {
        fun ch(v: Float): Float = if (v <= 0.03928f) v / 12.92f else (((v + 0.055f) / 1.055f).toDouble().pow(2.4)).toFloat()
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    private val fallback = PlayerColors(
        accent = Color(0xFF6750A4),
        container = Color(0xFF1C1B1F),
        onContainer = Color(0xFFE6E1E5),
        onContainerMuted = Color(0xFFCAC4D0),
    )

    @Test
    fun `null swatches returns fallback`() {
        val result = resolvePlayerColors(null, isDark = true, fallback = fallback)
        assertEquals(fallback, result)
    }

    @Test
    fun `dark mode keeps container dark and text readable`() {
        val swatches = PlayerPaletteSwatches(
            vibrant = 0xFFFF8A65.toInt(),
            darkVibrant = 0xFF6D3A2A.toInt(),
            lightVibrant = null,
            muted = null,
            darkMuted = null,
            lightMuted = null,
            dominant = 0xFF6D3A2A.toInt(),
        )
        val result = resolvePlayerColors(swatches, isDark = true, fallback = fallback)
        assertTrue(luminanceOf(result.container) <= 0.35f)
        assertTrue(contrastRatio(result.onContainer, result.container) >= 4.5f)
        assertTrue(contrastRatio(result.onContainerMuted, result.container) >= 4.5f)
    }

    @Test
    fun `light mode keeps container light and text readable`() {
        val swatches = PlayerPaletteSwatches(
            vibrant = 0xFF2E7D6B.toInt(),
            darkVibrant = 0xFF0B3D35.toInt(),
            lightVibrant = 0xFFBFE8D9.toInt(),
            muted = null,
            darkMuted = null,
            lightMuted = 0xFFD7EFE7.toInt(),
            dominant = 0xFF2E7D6B.toInt(),
        )
        val result = resolvePlayerColors(swatches, isDark = false, fallback = fallback)
        assertTrue(luminanceOf(result.container) >= 0.65f)
        assertTrue(contrastRatio(result.onContainer, result.container) >= 4.5f)
        assertTrue(contrastRatio(result.onContainerMuted, result.container) >= 4.5f)
    }

    @Test
    fun `empty swatches returns fallback`() {
        val swatches = PlayerPaletteSwatches(
            vibrant = null,
            darkVibrant = null,
            lightVibrant = null,
            muted = null,
            darkMuted = null,
            lightMuted = null,
            dominant = null,
        )
        val result = resolvePlayerColors(swatches, isDark = true, fallback = fallback)
        assertEquals(fallback, result)
    }
}
