package com.techpalle.rythm

import com.techpalle.rythm.ui.player.PlayerGeometry
import com.techpalle.rythm.ui.player.portraitLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the mini-card -> full-player morph and the Cinema v2 portrait layout.
 */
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
        assertEquals(2044f, frame.sheet.top, 0.01f)
        assertEquals(2164f, frame.sheet.bottom, 0.01f)

        assertEquals(16f, frame.art.left, 0.01f)
        assertEquals(16f, frame.art.top, 0.01f)
        assertEquals(88f, frame.art.width, 0.01f)

        assertEquals(1f, frame.miniAlpha, 0.001f)
        assertEquals(0f, frame.expandedAlpha, 0.001f)
        assertEquals(16f, frame.sheetCorner.value, 0.01f)
        assertEquals(4f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `expanded portrait frame uses rounded square art slot`() {
        val geometry = portrait()
        val frame = geometry.frameAt(1f)

        assertEquals(0f, frame.sheet.left, 0.01f)
        assertEquals(0f, frame.sheet.top, 0.01f)
        assertEquals(1080f, frame.sheet.right, 0.01f)
        assertEquals(2400f, frame.sheet.bottom, 0.01f)

        assertEquals(132f, frame.art.left, 0.01f)
        assertEquals(402.6667f, frame.art.top, 0.1f)
        assertEquals(816f, frame.art.width, 0.01f)
        assertEquals(816f, frame.art.height, 0.01f)
        assertEquals(0f, frame.pageOffsetY, 0.01f)

        assertEquals(0f, frame.miniAlpha, 0.001f)
        assertEquals(1f, frame.expandedAlpha, 0.001f)
        assertEquals(0f, frame.sheetCorner.value, 0.001f)
        assertEquals(24f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `portrait layout uses S rule and equal gaps`() {
        val layout = portraitLayout(
            rootW = 1080f,
            rootH = 2400f,
            statusTop = 60f,
            bottomInset = 48f,
            density = 2f,
            fontScale = 1f,
            compact = false,
        )
        assertEquals(816f, layout.artSide, 0.01f)
        assertEquals(132f, layout.artRect.left, 0.01f)
        assertEquals(816f, layout.artRect.width, 0.01f)
        assertEquals(816f, layout.artRect.height, 0.01f)
        assertEquals(172f, layout.headerHeight, 0.01f)
        assertEquals(532f, layout.contentHeight, 0.01f)
        assertEquals(220f, layout.dockHeight, 0.01f)
        assertEquals(198.6667f, layout.gap, 0.1f)
        assertEquals(false, layout.scrollable)
        val total = layout.headerHeight + layout.gap + 32f + layout.artSide + 32f + layout.gap + layout.contentHeight + layout.gap + layout.dockHeight
        assertEquals(2400f, total, 0.2f)
    }

    @Test
    fun `portrait layout shrinks S before scrolling`() {
        val tight = portraitLayout(
            rootW = 1080f,
            rootH = 1700f,
            statusTop = 60f,
            bottomInset = 48f,
            density = 2f,
            fontScale = 1f,
            compact = false,
        )
        assertTrue(tight.artSide < 816f)
        assertTrue(tight.artSide >= 360f)
        assertEquals(false, tight.scrollable)
    }

    @Test
    fun `portrait layout becomes scrollable at extreme size`() {
        val tiny = portraitLayout(
            rootW = 1080f,
            rootH = 1200f,
            statusTop = 60f,
            bottomInset = 48f,
            density = 2f,
            fontScale = 2f,
            compact = false,
        )
        assertEquals(360f, tiny.artSide, 0.01f)
        assertEquals(true, tiny.scrollable)
    }

    @Test
    fun `page follows the artwork`() {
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
    fun `font scale does not change portrait artwork size rule`() {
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
