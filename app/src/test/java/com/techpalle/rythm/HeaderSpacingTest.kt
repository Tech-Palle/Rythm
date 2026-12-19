package com.techpalle.rythm

import com.techpalle.rythm.ui.components.HeaderSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderSpacingTest {
    @Test
    fun `status bar inset is applied exactly once`() {
        // NavHost already pads by the inset, so screens pass hostTopPadding = 0.
        val top = HeaderSpacing.screenHeaderTopDp(32f)
        assertEquals(32f + 2f + 4f, top, 0.01f)
    }

    @Test
    fun `every screen has the same header top offset within one dp`() {
        val library = HeaderSpacing.screenHeaderTopDp(32f)
        val detail = HeaderSpacing.contentTopDp(32f, hostTopPaddingDp = 0f)
        val playlists = HeaderSpacing.contentTopDp(32f, hostTopPaddingDp = 0f)
        assertTrue(HeaderSpacing.isConsistent(library, detail))
        assertTrue(HeaderSpacing.isConsistent(detail, playlists))
    }

    @Test
    fun `a second status bar inset would be detected as inconsistent`() {
        val correct = HeaderSpacing.screenHeaderTopDp(32f)
        val doubled = HeaderSpacing.contentTopDp(32f, hostTopPaddingDp = 32f)
        assertTrue(!HeaderSpacing.isConsistent(correct, doubled))
    }
}
