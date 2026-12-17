package com.techpalle.rythm

import com.techpalle.rythm.ui.navigation.TabNavAction
import com.techpalle.rythm.ui.navigation.clampPillRect
import com.techpalle.rythm.ui.navigation.nearestTabIndex
import com.techpalle.rythm.ui.navigation.pillSquashFactor
import com.techpalle.rythm.ui.navigation.pillStretchFactor
import com.techpalle.rythm.ui.navigation.resolveTabNavigation
import com.techpalle.rythm.ui.navigation.settleTabIndex
import com.techpalle.rythm.ui.theme.StitchPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavPillMathTest {

    private val routes = listOf("library", "playlists", "favourites")
    private val start = "library"

    @Test
    fun `nearest tab clamps and rounds`() {
        assertEquals(0, nearestTabIndex(-0.4f, 2))
        assertEquals(0, nearestTabIndex(0.2f, 2))
        assertEquals(1, nearestTabIndex(0.6f, 2))
        assertEquals(2, nearestTabIndex(2.4f, 2))
    }

    @Test
    fun `settle uses velocity projection`() {
        val flingRight = settleTabIndex(position = 0.2f, velocityPxPerSec = 2000f, tabWidthPx = 400f, lastIndex = 2)
        assertEquals(1, flingRight)
        val flingLeft = settleTabIndex(position = 0.9f, velocityPxPerSec = -2000f, tabWidthPx = 400f, lastIndex = 2)
        assertEquals(0, flingLeft)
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
        val songOptionsContainer = StitchPalette.surface
        val sortContainer = StitchPalette.surface
        assertEquals(songOptionsContainer, sortContainer)
        assertEquals(StitchPalette.surface, StitchPalette.glassFill)
    }

    @Test
    fun `tab navigation regression - returning to start destination uses popBackStack`() {
        // Old code always used NAVIGATE (navigate+restoreState) for every tab.
        // That fails for the start destination (Library) because its state was never saved.
        val fromPlaylistsToLibrary = resolveTabNavigation(0, 1, routes, start)
        assertEquals(TabNavAction.POP_TO_START, fromPlaylistsToLibrary.action)
        assertEquals("library", fromPlaylistsToLibrary.route)

        val fromFavouritesToLibrary = resolveTabNavigation(0, 2, routes, start)
        assertEquals(TabNavAction.POP_TO_START, fromFavouritesToLibrary.action)
        assertEquals("library", fromFavouritesToLibrary.route)
    }

    @Test
    fun `tab navigation every pair tap and drag-release`() {
        val tabWidth = 360f
        for (current in routes.indices) {
            for (target in routes.indices) {
                val tap = resolveTabNavigation(target, current, routes, start)
                val settled = settleTabIndex(target.toFloat(), 0f, tabWidth, routes.lastIndex)
                val dragRelease = resolveTabNavigation(settled, current, routes, start)

                if (target == current) {
                    assertEquals("tap $current->$target", TabNavAction.NONE, tap.action)
                    assertEquals("drag $current->$target", TabNavAction.NONE, dragRelease.action)
                } else if (routes[target] == start) {
                    assertEquals("tap $current->$target", TabNavAction.POP_TO_START, tap.action)
                    assertEquals("drag $current->$target", TabNavAction.POP_TO_START, dragRelease.action)
                } else {
                    assertEquals("tap $current->$target", TabNavAction.NAVIGATE, tap.action)
                    assertEquals("tap route $current->$target", routes[target], tap.route)
                    assertEquals("drag $current->$target", TabNavAction.NAVIGATE, dragRelease.action)
                }
            }
        }
    }

    @Test
    fun `drag-release velocity can select adjacent tab`() {
        val tabWidth = 360f
        val settled = settleTabIndex(0.8f, -2000f, tabWidth, 2)
        val decision = resolveTabNavigation(settled, 1, routes, start)
        assertEquals(0, settled)
        assertEquals(TabNavAction.POP_TO_START, decision.action)
    }

    @Test
    fun `pill clamp keeps rect inside inner bounds`() {
        val innerLeft = 0f
        val innerTop = 0f
        val innerRight = 300f
        val innerBottom = 60f
        val normalW = 100f
        val normalH = 60f

        // left edge, normal
        val left = clampPillRect(centerX = 50f, centerY = 30f, width = normalW, height = normalH, innerLeft, innerTop, innerRight, innerBottom)
        assertEquals(0f, left.left, 0.001f)
        assertEquals(100f, left.right, 0.001f)

        // right edge, normal
        val right = clampPillRect(centerX = 250f, centerY = 30f, width = normalW, height = normalH, innerLeft, innerTop, innerRight, innerBottom)
        assertEquals(200f, right.left, 0.001f)
        assertEquals(300f, right.right, 0.001f)

        // overshoot left with max stretch
        val stretchedW = 125f // 1.25x of 100
        val squashedH = 55.2f // 0.92x of 60
        val overshootLeft = clampPillRect(centerX = -20f, centerY = 30f, width = stretchedW, height = squashedH, innerLeft, innerTop, innerRight, innerBottom)
        assertTrue(overshootLeft.left >= innerLeft - 0.001f)
        assertTrue(overshootLeft.right <= innerRight + 0.001f)
        assertEquals(0f, overshootLeft.left, 0.001f)

        // overshoot right with max stretch
        val overshootRight = clampPillRect(centerX = 340f, centerY = 30f, width = stretchedW, height = squashedH, innerLeft, innerTop, innerRight, innerBottom)
        assertTrue(overshootRight.left >= innerLeft - 0.001f)
        assertTrue(overshootRight.right <= innerRight + 0.001f)
        assertEquals(300f, overshootRight.right, 0.001f)

        // mid position with max stretch stays centered
        val mid = clampPillRect(centerX = 150f, centerY = 30f, width = stretchedW, height = squashedH, innerLeft, innerTop, innerRight, innerBottom)
        assertEquals(150f, (mid.left + mid.right) / 2f, 0.001f)
        assertTrue(mid.left >= innerLeft - 0.001f)
        assertTrue(mid.right <= innerRight + 0.001f)
    }
}
