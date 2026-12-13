package com.techpalle.rythm

import com.techpalle.rythm.ui.player.MINI_BOTTOM_MARGIN_DP
import com.techpalle.rythm.ui.player.MINI_CARD_HEIGHT_DP
import com.techpalle.rythm.ui.player.MINI_TOP_MARGIN_DP
import com.techpalle.rythm.ui.player.miniPlayerInsetDp
import org.junit.Assert.assertEquals
import org.junit.Test

class MiniPlayerInsetTest {

    @Test
    fun `visible mini player contributes card height plus vertical margins`() {
        assertEquals(
            MINI_CARD_HEIGHT_DP + MINI_BOTTOM_MARGIN_DP + MINI_TOP_MARGIN_DP,
            miniPlayerInsetDp(visible = true),
            0.001f,
        )
    }

    @Test
    fun `hidden mini player contributes no inset`() {
        assertEquals(0f, miniPlayerInsetDp(visible = false), 0.001f)
    }
}
