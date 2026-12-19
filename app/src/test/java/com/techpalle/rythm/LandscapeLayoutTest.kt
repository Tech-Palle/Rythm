package com.techpalle.rythm

import com.techpalle.rythm.ui.player.LandscapeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeLayoutTest {
    @Test
    fun `914x411 cover is min of height minus 32 and 42 percent width`() {
        val g = LandscapeLayout.compute(914f, 411f)
        val usable = 914f - 2f * 20f - 24f
        val expected = minOf(411f - 32f, usable * 0.42f)
        assertEquals(expected, g.coverSideDp, 0.01f)
        assertEquals(20f + expected + 24f, g.contentStartDp, 0.01f)
        assertTrue(g.contentWidthDp <= 448f)
    }

    @Test
    fun `640x360 cover is bounded by both width and height`() {
        val g = LandscapeLayout.compute(640f, 360f)
        val usable = 640f - 2f * 20f - 24f
        val expected = minOf(360f - 32f, usable * 0.42f)
        assertEquals(expected, g.coverSideDp, 0.01f)
        assertTrue(g.coverSideDp <= 360f - 32f)
    }

    @Test
    fun `content column is capped at 448 and placed after the cover`() {
        val g = LandscapeLayout.compute(1600f, 900f)
        assertEquals(448f, g.contentWidthDp, 0.01f)
        assertEquals(20f + g.coverSideDp + 24f, g.contentStartDp, 0.01f)
        assertTrue(g.contentStartDp + g.contentWidthDp <= 1600f)
    }

    @Test
    fun `scroll fallback triggers at font scale 2`() {
        assertTrue(LandscapeLayout.needsScroll(300f, 411f, 2f))
        assertFalse(LandscapeLayout.needsScroll(140f, 411f, 1.3f))
    }

    private fun minOf(a: Float, b: Float) = kotlin.math.min(a, b)
}
