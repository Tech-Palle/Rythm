package com.techpalle.rythm

import com.techpalle.rythm.ui.player.PlayerGestureConfig
import com.techpalle.rythm.ui.player.SwipeAction
import com.techpalle.rythm.ui.player.resolveSwipe
import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeLogicTest {

    @Test
    fun `past 40 percent commits in drag direction`() {
        assertEquals(
            SwipeAction.NEXT,
            resolveSwipe(-0.41f, 0f, hasPrevious = true, hasNext = true),
        )
        assertEquals(
            SwipeAction.PREVIOUS,
            resolveSwipe(0.41f, 0f, hasPrevious = true, hasNext = true),
        )
    }

    @Test
    fun `short drag without fling does not commit`() {
        assertEquals(SwipeAction.NONE, resolveSwipe(-0.2f, 0f, hasPrevious = true, hasNext = true))
        assertEquals(SwipeAction.NONE, resolveSwipe(0.39f, 100f, hasPrevious = true, hasNext = true))
    }

    @Test
    fun `fling commits even with small distance`() {
        val fling = PlayerGestureConfig.SWIPE_FLING_DP_PER_SEC + 1f
        assertEquals(SwipeAction.NEXT, resolveSwipe(-0.05f, -fling, hasPrevious = true, hasNext = true))
        assertEquals(SwipeAction.PREVIOUS, resolveSwipe(0.05f, fling, hasPrevious = true, hasNext = true))
    }

    @Test
    fun `blocked directions never commit`() {
        assertEquals(SwipeAction.NONE, resolveSwipe(-0.9f, -900f, hasPrevious = true, hasNext = false))
        assertEquals(SwipeAction.NONE, resolveSwipe(0.9f, 900f, hasPrevious = false, hasNext = true))
    }
}
