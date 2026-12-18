package com.techpalle.rythm

import com.techpalle.rythm.ui.player.PlayerGeometry
import com.techpalle.rythm.ui.player.cinemaPortraitLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGeometryTest {

    private fun portrait() = PlayerGeometry(
        rootWidth = 1080f,
        rootHeight = 2400f,
        statusTop = 60f,
        bottomInset = 48f,
        leftInset = 0f,
        rightInset = 0f,
        bottomBarHeight = 220f,
        density = 2f,
        fontScale = 1f,
    )

    @Test
    fun `collapsed frame is the floating mini card`() {
        val geometry = portrait()
        val frame = geometry.frameAt(0f)

        assertEquals(32f, frame.sheet.left, 0.01f)
        assertEquals(1048f, frame.sheet.right, 0.01f)
        // Mini sits 4dp (8px at 2f density) above the measured nav bar.
        assertEquals(2052f, frame.sheet.top, 0.01f)
        assertEquals(2172f, frame.sheet.bottom, 0.01f)

        assertEquals(16f, frame.art.left, 0.01f)
        assertEquals(16f, frame.art.top, 0.01f)
        assertEquals(88f, frame.art.width, 0.01f)

        assertEquals(1f, frame.miniAlpha, 0.001f)
        assertEquals(0f, frame.expandedAlpha, 0.001f)
        assertEquals(16f, frame.sheetCorner.value, 0.01f)
        assertEquals(4f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `expanded portrait frame uses rounded square cover rect`() {
        val geometry = portrait()
        val frame = geometry.frameAt(1f)

        assertEquals(0f, frame.sheet.left, 0.01f)
        assertEquals(0f, frame.sheet.top, 0.01f)
        assertEquals(1080f, frame.sheet.right, 0.01f)
        assertEquals(2400f, frame.sheet.bottom, 0.01f)

        assertEquals(132f, frame.art.left, 0.01f)
        assertEquals(390.666f, frame.art.top, 0.5f)
        assertEquals(816f, frame.art.width, 0.01f)
        assertEquals(816f, frame.art.height, 0.01f)
        assertEquals(0f, frame.pageOffsetY, 0.01f)

        assertEquals(0f, frame.miniAlpha, 0.001f)
        assertEquals(1f, frame.expandedAlpha, 0.001f)
        assertEquals(0f, frame.sheetCorner.value, 0.001f)
        assertEquals(24f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `cinemaPortraitLayout S rule and equal gaps`() {
        val layout = cinemaPortraitLayout(540f, 1200f, 30f, 24f, 1f)
        assertEquals(408f, layout.sideDp, 0.01f)
        assertEquals(86f, layout.headerHeightDp, 0.01f)
        assertEquals(274f, layout.contentHeightDp, 0.01f)
        assertEquals(120f, layout.dockHeightDp, 0.01f)
        assertEquals(93.333f, layout.gapDp, 0.1f)
        assertEquals(195.333f, layout.coverTopDp, 0.1f)
        assertFalse(layout.scrollable)
    }

    @Test
    fun `cinemaPortraitLayout shrinks before scroll`() {
        val layout = cinemaPortraitLayout(540f, 860f, 30f, 24f, 1f)
        assertTrue(layout.sideDp < 408f)
        assertTrue(layout.sideDp >= 180f)
        assertFalse(layout.scrollable)
    }

    @Test
    fun `cinemaPortraitLayout scroll fallback when still negative`() {
        val layout = cinemaPortraitLayout(320f, 500f, 30f, 24f, 2f)
        assertTrue(layout.scrollable)
        assertEquals(0f, layout.gapDp, 0.01f)
    }

    @Test
    fun `page is laid out root sized and follows the artwork`() {
        val geometry = portrait()
        val collapsed = geometry.frameAt(0f)
        val halfway = geometry.frameAt(0.5f)
        val restingArtCenterY = geometry.frameAt(1f).art.centerY

        assertEquals(1080f, collapsed.page.width, 0.01f)
        assertEquals(2400f, collapsed.page.height, 0.01f)
        assertEquals(1080f, halfway.page.width, 0.01f)
        assertEquals(2400f, halfway.page.height, 0.01f)

        val pageArtworkCenter = halfway.sheet.top + halfway.pageOffsetY + restingArtCenterY
        val screenArtCenter = halfway.art.centerY + halfway.sheet.top
        assertEquals(screenArtCenter, pageArtworkCenter, 0.01f)
    }

    @Test
    fun `content crossfades between the two layers`() {
        val geometry = portrait()
        assertEquals(0.5f, geometry.frameAt(0.06f).miniAlpha, 0.01f)
        assertEquals(0f, geometry.frameAt(0.06f).expandedAlpha, 0.01f)
        assertTrue(geometry.frameAt(0.35f).expandedAlpha < 0.01f)
        assertTrue(geometry.frameAt(0.7f).expandedAlpha > 0.4f)
    }

    @Test
    fun `intermediate artwork stays between the two slots`() {
        val geometry = portrait()
        val collapsed = geometry.frameAt(0f)
        val halfway = geometry.frameAt(0.5f)
        val expanded = geometry.frameAt(1f)

        assertTrue(halfway.art.width in collapsed.art.width..expanded.art.width)
        assertTrue(
            halfway.art.centerX + halfway.sheet.left in
                (collapsed.art.centerX + collapsed.sheet.left)..(expanded.art.centerX + expanded.sheet.left),
        )
        assertTrue(
            halfway.art.centerY + halfway.sheet.top in
                (expanded.art.centerY + expanded.sheet.top)..(collapsed.art.centerY + collapsed.sheet.top),
        )
        assertTrue(halfway.sheet.top in expanded.sheet.top..collapsed.sheet.top)
    }

    @Test
    fun `landscape keeps the artwork clear of insets and text`() {
        val geometry = PlayerGeometry(
            rootWidth = 2400f,
            rootHeight = 1080f,
            statusTop = 60f,
            bottomInset = 48f,
            leftInset = 48f,
            rightInset = 48f,
            bottomBarHeight = 160f,
            density = 2f,
            fontScale = 1f,
        )
        assertTrue(geometry.isLandscape)

        val frame = geometry.frameAt(1f)
        assertTrue(frame.art.left >= 48f)
        assertTrue(frame.art.right <= 2400f - 48f)
        assertTrue(frame.art.height <= 1080f - 60f - 48f)
        assertTrue(frame.art.centerX < 2400f / 2f)
        assertEquals(frame.art.width, frame.art.height, 0.01f)
        assertEquals(12f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `font scale does not change portrait cover size rule`() {
        val scaled = PlayerGeometry(
            rootWidth = 1080f,
            rootHeight = 2400f,
            statusTop = 60f,
            bottomInset = 48f,
            leftInset = 0f,
            rightInset = 0f,
            bottomBarHeight = 220f,
            density = 2f,
            fontScale = 2f,
        )
        val expanded = scaled.frameAt(1f)
        assertEquals(816f, expanded.art.width, 0.01f)
        assertEquals(816f, expanded.art.height, 0.01f)
        assertEquals(24f, expanded.artCorner.value, 0.01f)
    }
}
