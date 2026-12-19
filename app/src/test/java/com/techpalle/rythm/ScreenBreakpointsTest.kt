package com.techpalle.rythm

import com.techpalle.rythm.ui.navigation.ScreenBreakpoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBreakpointsTest {
    @Test
    fun `phone width is compact and content is uncapped`() {
        assertTrue(ScreenBreakpoints.isCompact(360f))
        assertEquals(360f, ScreenBreakpoints.contentWidthDp(360f), 0.01f)
        assertEquals(0f, ScreenBreakpoints.contentStartDp(360f), 0.01f)
    }

    @Test
    fun `wide windows cap and centre content`() {
        assertFalse(ScreenBreakpoints.isCompact(840f))
        assertTrue(ScreenBreakpoints.isExpanded(840f))
        assertEquals(840f, ScreenBreakpoints.contentWidthDp(1600f), 0.01f)
        assertEquals(380f, ScreenBreakpoints.contentStartDp(1600f), 0.01f)
    }

    @Test
    fun `grid columns stay at least two and adapt wider`() {
        assertEquals(2, ScreenBreakpoints.gridColumns(360f))
        assertEquals(5, ScreenBreakpoints.gridColumns(840f))
    }

    @Test
    fun `landscape aspect detection`() {
        assertTrue(ScreenBreakpoints.isLandscapeAspect(914f, 411f))
        assertFalse(ScreenBreakpoints.isLandscapeAspect(411f, 914f))
    }

    @Test
    fun `large font needs scroll fallback`() {
        assertTrue(ScreenBreakpoints.needsScrollFallback(400f, 700f, 2f))
        assertFalse(ScreenBreakpoints.needsScrollFallback(300f, 700f, 1f))
    }
}
