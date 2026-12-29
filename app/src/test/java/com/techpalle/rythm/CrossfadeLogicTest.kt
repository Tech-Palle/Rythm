package com.techpalle.rythm

import com.techpalle.rythm.domain.CrossfadeLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class CrossfadeLogicTest {

    @Test
    fun `fade requires a next track, playing intent and tracks longer than the overlap`() {
        assertTrue(CrossfadeLogic.canStartFade(180_000L, 3_000L, true, true))
        assertFalse(CrossfadeLogic.canStartFade(180_000L, 3_000L, false, true))
        assertFalse(CrossfadeLogic.canStartFade(180_000L, 3_000L, true, false))
        assertFalse(CrossfadeLogic.canStartFade(3_000L, 3_000L, true, true))
        assertFalse(CrossfadeLogic.canStartFade(2_000L, 3_000L, true, true))
        assertFalse(CrossfadeLogic.canStartFade(180_000L, 0L, true, true))
    }

    @Test
    fun `fade start position clamps to zero for short tracks`() {
        assertEquals(177_000L, CrossfadeLogic.fadeStartPositionMs(180_000L, 3_000L))
        assertEquals(0L, CrossfadeLogic.fadeStartPositionMs(2_000L, 3_000L))
    }

    @Test
    fun `equal power volumes cross from silence to full and clamp`() {
        assertEquals(0f, CrossfadeLogic.incomingVolume(-1f), 0.001f)
        assertEquals(1f, CrossfadeLogic.incomingVolume(2f), 0.001f)
        assertEquals(1f, CrossfadeLogic.outgoingVolume(0f), 0.001f)
        assertEquals(0f, CrossfadeLogic.outgoingVolume(1f), 0.001f)
        assertEquals(0f, CrossfadeLogic.incomingVolume(0f), 0.001f)
        assertEquals(1f, CrossfadeLogic.outgoingVolume(-1f), 0.001f)

        // Equal-power midpoint: sin(pi/4) = cos(pi/4) = 0.7071.
        val midpoint = sin(PI / 4.0).toFloat()
        assertEquals(midpoint, CrossfadeLogic.incomingVolume(0.5f), 0.001f)
        assertEquals(midpoint, CrossfadeLogic.outgoingVolume(0.5f), 0.001f)
    }

    @Test
    fun `equal power curves keep summed power constant across the fade`() {
        for (step in 0..100) {
            val p = step / 100f
            val power = CrossfadeLogic.incomingVolume(p) * CrossfadeLogic.incomingVolume(p) +
                CrossfadeLogic.outgoingVolume(p) * CrossfadeLogic.outgoingVolume(p)
            assertEquals(1f, power, 0.002f)
        }
    }

    @Test
    fun `fade duration shrinks to the remaining outgoing or incoming audio`() {
        assertEquals(3_000L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, 180_000L))
        assertEquals(2_500L, CrossfadeLogic.effectiveFadeMs(3_000L, 2_500L, 180_000L))
        assertEquals(1_200L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, 1_200L))
        assertEquals(1_200L, CrossfadeLogic.effectiveFadeMs(3_000L, 2_000L, 1_200L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(0L, 3_000L, 180_000L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(3_000L, 0L, 180_000L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(3_000L, -5L, 180_000L))
    }

    @Test
    fun `preload is reused only when tightly aligned to the main position`() {
        assertTrue(CrossfadeLogic.canReusePreload(10_012L, 10_000L, 80L))
        assertTrue(CrossfadeLogic.canReusePreload(10_000L, 10_000L, 80L))
        assertTrue(CrossfadeLogic.canReusePreload(10_080L, 10_000L, 80L))
        assertFalse(CrossfadeLogic.canReusePreload(10_081L, 10_000L, 80L))
        assertFalse(CrossfadeLogic.canReusePreload(9_999L, 10_000L, 80L))
        assertFalse(CrossfadeLogic.canReusePreload(10_000L, -1L, 80L))
        assertFalse(CrossfadeLogic.canReusePreload(10_000L, 10_000L, -1L))
    }

    @Test
    fun `next transition index follows repeat modes and queue end`() {
        assertEquals(1, CrossfadeLogic.nextTransitionIndex(0, 3, com.techpalle.rythm.domain.RepeatMode.OFF))
        assertEquals(2, CrossfadeLogic.nextTransitionIndex(1, 3, com.techpalle.rythm.domain.RepeatMode.ALL))
        assertEquals(-1, CrossfadeLogic.nextTransitionIndex(2, 3, com.techpalle.rythm.domain.RepeatMode.OFF))
        assertEquals(0, CrossfadeLogic.nextTransitionIndex(2, 3, com.techpalle.rythm.domain.RepeatMode.ALL))
        assertEquals(1, CrossfadeLogic.nextTransitionIndex(1, 3, com.techpalle.rythm.domain.RepeatMode.ONE))
        assertEquals(-1, CrossfadeLogic.nextTransitionIndex(0, 0, com.techpalle.rythm.domain.RepeatMode.ALL))
    }

    @Test
    fun `tail alignment slows a leading tail and speeds a lagging one`() {
        assertEquals(1f, CrossfadeLogic.nudgedSpeed(1f, 0L), 0.001f)
        assertEquals(1f, CrossfadeLogic.nudgedSpeed(1f, 10L), 0.001f)
        // Ahead: slow down. Behind: speed up. Both clamp to the max nudge.
        assertEquals(0.9f, CrossfadeLogic.nudgedSpeed(1f, 70L), 0.001f)
        assertEquals(1.1f, CrossfadeLogic.nudgedSpeed(1f, -70L), 0.001f)
        assertEquals(0.85f, CrossfadeLogic.nudgedSpeed(1f, 500L), 0.001f)
        assertEquals(1.15f, CrossfadeLogic.nudgedSpeed(1f, -500L), 0.001f)
        assertTrue(CrossfadeLogic.isAligned(15L))
        assertTrue(CrossfadeLogic.isAligned(-15L))
        assertFalse(CrossfadeLogic.isAligned(16L))
        assertTrue(CrossfadeLogic.isAligned(30L, CrossfadeLogic.LATE_ALIGN_TOLERANCE_MS))
        assertFalse(CrossfadeLogic.isAligned(31L, CrossfadeLogic.LATE_ALIGN_TOLERANCE_MS))
    }

    @Test
    fun `align and handoff windows keep time for the fade`() {
        assertEquals(177_500L, CrossfadeLogic.alignStartPositionMs(180_000L))
        assertEquals(0L, CrossfadeLogic.alignStartPositionMs(1_000L))
        assertEquals(174_500L, CrossfadeLogic.prepareStartPositionMs(177_500L))
        assertEquals(177_620L, CrossfadeLogic.tailStartPositionMs(177_500L, 100_000L))
        assertEquals(100_120L, CrossfadeLogic.tailStartPositionMs(1_000L, 100_000L))
        // Earliest handoff is a little before the fade, capped for short fades.
        assertEquals(177_000L - 400L, CrossfadeLogic.earliestHandoffPositionMs(177_000L, 4_000L))
        assertEquals(177_000L - 250L, CrossfadeLogic.earliestHandoffPositionMs(177_000L, 500L))
        // Latest handoff leaves at least the shorter of fadeMs and MIN_OUT_MS.
        assertEquals(178_500L, CrossfadeLogic.latestHandoffPositionMs(180_000L, 4_000L))
        assertEquals(179_000L, CrossfadeLogic.latestHandoffPositionMs(180_000L, 1_000L))
    }

    @Test
    fun `gap only applies when crossfade and gapless are both off`() {
        assertFalse(CrossfadeLogic.gapPauseAtEnd(gaplessActive = true, fadeMs = 0L, hasNext = true, repeatOne = false))
        assertTrue(CrossfadeLogic.gapPauseAtEnd(gaplessActive = false, fadeMs = 0L, hasNext = true, repeatOne = false))
        assertFalse(CrossfadeLogic.gapPauseAtEnd(gaplessActive = false, fadeMs = 3_000L, hasNext = true, repeatOne = false))
        assertFalse(CrossfadeLogic.gapPauseAtEnd(gaplessActive = false, fadeMs = 0L, hasNext = false, repeatOne = false))
        assertFalse(CrossfadeLogic.gapPauseAtEnd(gaplessActive = false, fadeMs = 0L, hasNext = true, repeatOne = true))
    }

    @Test
    fun `position progress and anchor extend coarse readings`() {
        assertEquals(0f, CrossfadeLogic.positionProgress(1_000L, 1_000L, 5_000L), 0.001f)
        assertEquals(0.5f, CrossfadeLogic.positionProgress(3_000L, 1_000L, 5_000L), 0.001f)
        assertEquals(1f, CrossfadeLogic.positionProgress(9_000L, 1_000L, 5_000L), 0.001f)
        assertEquals(1f, CrossfadeLogic.positionProgress(1_000L, 1_000L, 1_000L), 0.001f)

        val anchor = com.techpalle.rythm.domain.PositionAnchor()
        assertEquals(10_000L, anchor.estimate(10_000L, 1_000L, 1f))
        // Reading has not refreshed yet: extend from the moment it last moved.
        assertEquals(10_100L, anchor.estimate(10_000L, 1_100L, 1f))
        // A new reading re-anchors the estimate.
        assertEquals(10_250L, anchor.estimate(10_250L, 1_200L, 1f))
        assertEquals(10_300L, anchor.estimate(10_250L, 1_250L, 1f))
    }

    @Test
    fun `progress normalizes elapsed time and smoothstep eases the curve`() {
        assertEquals(0f, CrossfadeLogic.normalizedProgress(0L, 3_000L), 0.001f)
        assertEquals(0.5f, CrossfadeLogic.normalizedProgress(1_500L, 3_000L), 0.001f)
        assertEquals(1f, CrossfadeLogic.normalizedProgress(9_999L, 3_000L), 0.001f)
        assertEquals(1f, CrossfadeLogic.normalizedProgress(1_000L, 0L), 0.001f)
        assertEquals(0f, CrossfadeLogic.smoothstep(0f), 0.001f)
        assertEquals(0.5f, CrossfadeLogic.smoothstep(0.5f), 0.001f)
        assertEquals(1f, CrossfadeLogic.smoothstep(1f), 0.001f)
    }
}
