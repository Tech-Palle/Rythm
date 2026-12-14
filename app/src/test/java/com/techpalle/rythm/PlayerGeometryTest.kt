package com.techpalle.rythm

import com.techpalle.rythm.ui.player.PlayerGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the mini-card → full-player morph: the card, the shared artwork and the expanded page
 * must agree exactly at both ends, and every intermediate value must stay between them.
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

        // The artwork starts exactly in the mini slot.
        assertEquals(16f, frame.art.left, 0.01f)
        assertEquals(16f, frame.art.top, 0.01f)
        assertEquals(88f, frame.art.width, 0.01f)

        assertEquals(1f, frame.miniAlpha, 0.001f)
        assertEquals(0f, frame.expandedAlpha, 0.001f)
        assertEquals(16f, frame.sheetCorner.value, 0.01f)
        assertEquals(4f, frame.artCorner.value, 0.01f)
    }

    @Test
    fun `expanded frame is the full screen player`() {
        val geometry = portrait()
        val frame = geometry.frameAt(1f)

        assertEquals(0f, frame.sheet.left, 0.01f)
        assertEquals(0f, frame.sheet.top, 0.01f)
        assertEquals(1080f, frame.sheet.right, 0.01f)
        assertEquals(2400f, frame.sheet.bottom, 0.01f)

        // The resting artwork slot is where the page expects it, and the page is not offset.
        // Spec caps portrait artwork at 340dp (680px at density 2) and centers it.
        assertEquals(200f, frame.art.left, 0.01f)
        assertEquals(188f, frame.art.top, 0.01f)
        assertEquals(680f, frame.art.width, 0.01f)
        assertEquals(0f, frame.pageOffsetY, 0.001f)

        assertEquals(0f, frame.miniAlpha, 0.001f)
        assertEquals(1f, frame.expandedAlpha, 0.001f)
        assertEquals(0f, frame.sheetCorner.value, 0.001f)
        assertEquals(16f, frame.artCorner.value, 0.01f)
        assertEquals(0f, frame.page.left, 0.01f)
        assertEquals(1080f, frame.page.width, 0.01f)
        assertEquals(2400f, frame.page.height, 0.01f)
    }

    @Test
    fun `page is laid out root sized and follows the artwork`() {
        val geometry = portrait()
        val collapsed = geometry.frameAt(0f)
        val halfway = geometry.frameAt(0.5f)
        val restingArtCenterY = geometry.frameAt(1f).art.centerY

        // The page keeps the root size at every progress; only its translation changes.
        assertEquals(1080f, collapsed.page.width, 0.01f)
        assertEquals(2400f, collapsed.page.height, 0.01f)
        assertEquals(1080f, halfway.page.width, 0.01f)
        assertEquals(2400f, halfway.page.height, 0.01f)

        // The page's resting artwork slot lands on the shared artwork at every progress.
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
        // Compare in screen coordinates: the artwork rect is relative to the moving sheet.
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
        // Beside the controls, not above them.
        assertTrue(frame.art.centerX < 2400f / 2f)
    }

    @Test
    fun `short screens shrink the artwork rather than the controls`() {
        val short = PlayerGeometry(
            rootWidth = 720f,
            rootHeight = 1000f,
            statusTop = 48f,
            bottomInset = 24f,
            leftInset = 0f,
            rightInset = 0f,
            bottomBarHeight = 160f,
            density = 2f,
            fontScale = 1f,
        )
        val expanded = short.frameAt(1f)
        // The slot ends above the control block (fixed 244dp at 2x density plus two text lines).
        val controlBlock = (244f + 32f + 24f) * 2f
        assertTrue(expanded.art.bottom + controlBlock <= 1000f - 24f + 0.01f)
    }
}
