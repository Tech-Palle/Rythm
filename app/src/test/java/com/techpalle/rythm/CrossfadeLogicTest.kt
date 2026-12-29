package com.techpalle.rythm

import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.PositionAnchor
import com.techpalle.rythm.domain.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        assertEquals(3_000L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, null, 0L))
        assertEquals(2_500L, CrossfadeLogic.effectiveFadeMs(3_000L, 2_500L, null, 0L))
        assertEquals(1_200L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, 1_200L, 0L))
        assertEquals(1_200L, CrossfadeLogic.effectiveFadeMs(3_000L, 2_000L, 1_200L, 0L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(0L, 3_000L, null, 0L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(3_000L, 0L, null, 0L))
        assertEquals(0L, CrossfadeLogic.effectiveFadeMs(3_000L, -5L, null, 0L))
        // Default end margin keeps the ramp clear of the exact track end.
        assertEquals(2_900L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, null))
        assertEquals(1_100L, CrossfadeLogic.effectiveFadeMs(3_000L, 3_000L, 1_200L))
    }

    @Test
    fun `next transition index follows repeat modes and queue end`() {
        assertEquals(1, CrossfadeLogic.nextTransitionIndex(0, 3, RepeatMode.OFF))
        assertEquals(2, CrossfadeLogic.nextTransitionIndex(1, 3, RepeatMode.ALL))
        assertEquals(-1, CrossfadeLogic.nextTransitionIndex(2, 3, RepeatMode.OFF))
        assertEquals(0, CrossfadeLogic.nextTransitionIndex(2, 3, RepeatMode.ALL))
        assertEquals(1, CrossfadeLogic.nextTransitionIndex(1, 3, RepeatMode.ONE))
        assertEquals(-1, CrossfadeLogic.nextTransitionIndex(0, 0, RepeatMode.ALL))
    }

    @Test
    fun `prepare and arm look-ahead positions stay before the fade`() {
        assertEquals(177_000L, CrossfadeLogic.fadeStartPositionMs(180_000L, 3_000L))
        assertEquals(172_000L, CrossfadeLogic.prepareStartPositionMs(177_000L))
        assertEquals(0L, CrossfadeLogic.prepareStartPositionMs(3_000L))
        assertEquals(175_500L, CrossfadeLogic.armStartPositionMs(177_000L))
        assertEquals(0L, CrossfadeLogic.armStartPositionMs(1_000L))
    }

    @Test
    fun `normal dual fade plan starts at the requested tail and keeps a margin`() {
        val plan = CrossfadeLogic.planDualFade(
            positionMs = 10_000L,
            outgoingDurationMs = 180_000L,
            incomingDurationMs = 180_000L,
            requestedFadeMs = 4_000L,
        )
        assertNotNull(plan)
        plan!!
        assertEquals(176_000L, plan.fadeStartPositionMs)
        assertEquals(3_900L, plan.fadeDurationMs)
        assertEquals(179_900L, plan.fadeEndPositionMs)
        assertEquals(175_985L, plan.triggerPositionMs)
    }

    @Test
    fun `late plan pushes the fade into the future and shrinks it to fit`() {
        // 6s fade on a 60s track: desiredStart=54s. Arming at 56s is late.
        val plan = CrossfadeLogic.planDualFade(
            positionMs = 56_000L,
            outgoingDurationMs = 60_000L,
            incomingDurationMs = 180_000L,
            requestedFadeMs = 6_000L,
        )
        assertNotNull(plan)
        plan!!
        assertEquals(57_000L, plan.fadeStartPositionMs)
        assertEquals(2_900L, plan.fadeDurationMs)
        assertEquals(59_900L, plan.fadeEndPositionMs)
        assertEquals(56_985L, plan.triggerPositionMs)
    }

    @Test
    fun `late plan returns null when too little audio remains`() {
        assertNull(
            CrossfadeLogic.planDualFade(
                positionMs = 59_500L,
                outgoingDurationMs = 60_000L,
                incomingDurationMs = 180_000L,
                requestedFadeMs = 2_000L,
            ),
        )
        assertNull(
            CrossfadeLogic.planDualFade(
                positionMs = 59_700L,
                outgoingDurationMs = 60_000L,
                incomingDurationMs = 180_000L,
                requestedFadeMs = 2_000L,
            ),
        )
    }

    @Test
    fun `very short outgoing track adapts from the start or falls back`() {
        // 2s track with a 6s setting: armed at 0, the fade moves forward to
        // leave the late-arm lead and still fits inside the track.
        val plan = CrossfadeLogic.planDualFade(
            positionMs = 0L,
            outgoingDurationMs = 2_000L,
            incomingDurationMs = 30_000L,
            requestedFadeMs = 6_000L,
        )
        assertNotNull(plan)
        plan!!
        assertEquals(1_000L, plan.fadeStartPositionMs)
        assertEquals(900L, plan.fadeDurationMs)
        assertEquals(1_900L, plan.fadeEndPositionMs)

        // Already too close to the end: no crossfade, native transition wins.
        assertNull(
            CrossfadeLogic.planDualFade(
                positionMs = 1_500L,
                outgoingDurationMs = 2_000L,
                incomingDurationMs = 30_000L,
                requestedFadeMs = 6_000L,
            ),
        )
    }

    @Test
    fun `short incoming track caps the fade and tiny incoming skips crossfade`() {
        val capped = CrossfadeLogic.planDualFade(
            positionMs = 0L,
            outgoingDurationMs = 180_000L,
            incomingDurationMs = 1_200L,
            requestedFadeMs = 4_000L,
            lateArmLeadMs = 0L,
        )
        assertNotNull(capped)
        assertEquals(176_000L, capped!!.fadeStartPositionMs)
        assertEquals(1_100L, capped.fadeDurationMs)

        // 350ms incoming leaves 250ms after the end margin, below MIN_CROSSFADE_MS.
        assertNull(
            CrossfadeLogic.planDualFade(
                positionMs = 0L,
                outgoingDurationMs = 180_000L,
                incomingDurationMs = 350L,
                requestedFadeMs = 4_000L,
                lateArmLeadMs = 0L,
            ),
        )
    }

    @Test
    fun `zero or unknown durations are handled explicitly`() {
        // Zero outgoing duration -> no plan.
        assertNull(CrossfadeLogic.planDualFade(0L, 0L, 180_000L, 4_000L))
        // Zero incoming duration -> no plan (never fade into nothing).
        assertNull(CrossfadeLogic.planDualFade(0L, 180_000L, 0L, 4_000L))
        // Unknown incoming duration (null) is not capped: plan uses outgoing only.
        val unknownIncoming = CrossfadeLogic.planDualFade(0L, 180_000L, null, 4_000L)
        assertNotNull(unknownIncoming)
        assertEquals(3_900L, unknownIncoming!!.fadeDurationMs)
        // Zero requested fade or negative position -> no plan.
        assertNull(CrossfadeLogic.planDualFade(0L, 180_000L, 180_000L, 0L))
        assertNull(CrossfadeLogic.planDualFade(-1L, 180_000L, 180_000L, 4_000L))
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

        val anchor = PositionAnchor()
        assertEquals(10_000L, anchor.estimate(10_000L, 1_000L, 1f))
        assertEquals(10_100L, anchor.estimate(10_000L, 1_100L, 1f))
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
