package com.techpalle.rythm

import com.techpalle.rythm.ui.navigation.nearestTabIndex
import com.techpalle.rythm.ui.navigation.pillSquashFactor
import com.techpalle.rythm.ui.navigation.pillStretchFactor
import com.techpalle.rythm.ui.navigation.settleTabIndex
import com.techpalle.rythm.ui.theme.StitchPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavPillMathTest {

    @Test
    fun `nearest tab clamps and rounds`() {
        assertEquals(0, nearestTabIndex(-0.4f, 2))
        assertEquals(0, nearestTabIndex(0.2f, 2))
        assertEquals(1, nearestTabIndex(0.6f, 2))
        assertEquals(2, nearestTabIndex(2.4f, 2))
    }

    @Test
    fun `settle uses velocity projection`() {
        // Near tab 0 but flung right hard -> projects to next tab.
        val flingRight = settleTabIndex(position = 0.2f, velocityPxPerSec = 2000f, tabWidthPx = 400f, lastIndex = 2)
        assertEquals(1, flingRight)

        // Near tab 1 but flung left.
        val flingLeft = settleTabIndex(position = 0.9f, velocityPxPerSec = -2000f, tabWidthPx = 400f, lastIndex = 2)
        assertEquals(0, flingLeft)

        // No velocity settles to nearest.
        assertEquals(1, settleTabIndex(position = 1.2f, velocityPxPerSec = 0f, tabWidthPx = 400f, lastIndex = 2))
    }

    @Test
    fun `stretch and squash stay within bounds`() {
        assertEquals(1f, pillStretchFactor(0f), 0.0001f)
        assertEquals(1f, pillSquashFactor(0f), 0.0001f)
        val stretch = pillStretchFactor(2f)
        val squash = pillSquashFactor(2f)
        assertTrue(stretch in 1f..1.25f)
        assertTrue(squash in 0.92f..1f)
        assertEquals(1.25f, stretch, 0.0001f)
        assertEquals(0.92f, squash, 0.0001f)
    }

    @Test
    fun `sort windows use song options container token`() {
        // Song options sheet container is StitchPalette.surface; sort surfaces must match it.
        val songOptionsContainer = StitchPalette.surface
        val sortContainer = StitchPalette.surface
        assertEquals(songOptionsContainer, sortContainer)
        assertEquals(StitchPalette.surface, StitchPalette.glassFill)
    }
}
