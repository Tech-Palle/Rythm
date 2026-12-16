package com.techpalle.rythm.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class UpNextReorderLogicTest {

    private val stride = 72f // 60dp row + 8dp gap at density 1

    @Test
    fun `targetPosition follows whole rows in both directions`() {
        assertEquals(3, UpNextReorderLogic.targetPosition(0, stride * 3, stride, 6))
        assertEquals(0, UpNextReorderLogic.targetPosition(3, -stride * 3, stride, 6))
        assertEquals(2, UpNextReorderLogic.targetPosition(1, stride, stride, 6))
        assertEquals(1, UpNextReorderLogic.targetPosition(2, -stride, stride, 6))
    }

    @Test
    fun `targetPosition clamps to the queue bounds`() {
        assertEquals(0, UpNextReorderLogic.targetPosition(1, -stride * 9, stride, 4))
        assertEquals(3, UpNextReorderLogic.targetPosition(1, stride * 9, stride, 4))
        assertEquals(0, UpNextReorderLogic.targetPosition(2, 0f, stride, 0))
        assertEquals(1, UpNextReorderLogic.targetPosition(1, stride, 0f, 4))
    }

    @Test
    fun `clampedTravel stops the lifted row at the list ends`() {
        assertEquals(0f, UpNextReorderLogic.clampedTravel(-100f, 0, stride, 4), 0f)
        assertEquals(stride * 3, UpNextReorderLogic.clampedTravel(500f, 0, stride, 4), 0f)
        assertEquals(-stride, UpNextReorderLogic.clampedTravel(-500f, 1, stride, 4), 0f)
        assertEquals(stride, UpNextReorderLogic.clampedTravel(stride * 0.8f, 0, stride, 4), stride * 0.8f)
    }

    @Test
    fun `settleOffsetPx leaves only the sub-row remainder after a drop`() {
        assertEquals(8f, UpNextReorderLogic.settleOffsetPx(stride * 2 + 8f, stride, 0, 2), 0f)
        assertEquals(-6f, UpNextReorderLogic.settleOffsetPx(-stride - 6f, stride, 3, 2), 0f)
        assertEquals(0f, UpNextReorderLogic.settleOffsetPx(stride * 2, stride, 0, 2), 0f)
        assertEquals(0f, UpNextReorderLogic.settleOffsetPx(stride, 0f, 0, 1), 0f)
    }

    @Test
    fun `neighbourShiftPx displaces only rows between source and target`() {
        assertEquals(-stride, UpNextReorderLogic.neighbourShiftPx(1, 0, 3, stride), 0f)
        assertEquals(-stride, UpNextReorderLogic.neighbourShiftPx(3, 0, 3, stride), 0f)
        assertEquals(0f, UpNextReorderLogic.neighbourShiftPx(0, 0, 3, stride), 0f)
        assertEquals(0f, UpNextReorderLogic.neighbourShiftPx(4, 0, 3, stride), 0f)

        assertEquals(stride, UpNextReorderLogic.neighbourShiftPx(1, 3, 1, stride), 0f)
        assertEquals(stride, UpNextReorderLogic.neighbourShiftPx(2, 3, 1, stride), 0f)
        assertEquals(0f, UpNextReorderLogic.neighbourShiftPx(3, 3, 1, stride), 0f)
        assertEquals(0f, UpNextReorderLogic.neighbourShiftPx(0, 3, 1, stride), 0f)
        assertEquals(0f, UpNextReorderLogic.neighbourShiftPx(1, 1, 1, stride), 0f)
    }
}
