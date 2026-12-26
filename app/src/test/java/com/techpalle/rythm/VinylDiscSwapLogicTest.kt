package com.techpalle.rythm

import androidx.compose.ui.unit.Density
import com.techpalle.rythm.ui.player.VinylDiscSwapLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VinylDiscSwapLogicTest {
    private val density = Density(2.625f, 1f)

    @Test
    fun directionOf_maps_horizontal_sign() {
        assertEquals(1, VinylDiscSwapLogic.directionOf(120f))
        assertEquals(-1, VinylDiscSwapLogic.directionOf(-120f))
    }

    @Test
    fun shouldStartSwap_requires_horizontal_dominance_and_distance_or_velocity() {
        assertTrue(VinylDiscSwapLogic.shouldStartSwap(120f, 10f, 0f, density))
        assertTrue(VinylDiscSwapLogic.shouldStartSwap(-120f, 10f, 0f, density))
        assertFalse(VinylDiscSwapLogic.shouldStartSwap(20f, 100f, 900f, density))
        // Quick flick: below full distance threshold but above 35% with sufficient velocity.
        assertTrue(VinylDiscSwapLogic.shouldStartSwap(40f, 0f, 600f, density))
        assertFalse(VinylDiscSwapLogic.shouldStartSwap(20f, 0f, 600f, density))
        assertFalse(VinylDiscSwapLogic.shouldStartSwap(5f, 0f, 100f, density))
        assertFalse(VinylDiscSwapLogic.shouldStartSwap(0f, 0f, 0f, density))
    }

    @Test
    fun tonearm_engages_only_while_playing_and_idle() {
        assertEquals(VinylDiscSwapLogic.TONEARM_ENGAGED_DEG, VinylDiscSwapLogic.tonearmDegrees(true, false), 0.001f)
        assertEquals(VinylDiscSwapLogic.TONEARM_PARKED_DEG, VinylDiscSwapLogic.tonearmDegrees(true, true), 0.001f)
        assertEquals(VinylDiscSwapLogic.TONEARM_PARKED_DEG, VinylDiscSwapLogic.tonearmDegrees(false, false), 0.001f)
    }

    @Test
    fun disc_positions_swap_sides_and_clamp_progress() {
        val start = VinylDiscSwapLogic.discPositions(0f, 1)
        assertEquals(0f, start.outgoingOffsetFraction, 0.001f)
        assertEquals(-1f, start.incomingOffsetFraction, 0.001f)
        assertEquals(1f, start.outgoingAlpha, 0.001f)
        assertEquals(0f, start.incomingAlpha, 0.001f)

        val end = VinylDiscSwapLogic.discPositions(1f, 1)
        assertEquals(1f, end.outgoingOffsetFraction, 0.001f)
        assertEquals(0f, end.incomingOffsetFraction, 0.001f)
        assertEquals(0f, end.outgoingAlpha, 0.001f)
        assertEquals(1f, end.incomingAlpha, 0.001f)

        val left = VinylDiscSwapLogic.discPositions(0.5f, -1)
        assertEquals(-0.5f, left.outgoingOffsetFraction, 0.001f)
        assertEquals(0.5f, left.incomingOffsetFraction, 0.001f)

        val clamped = VinylDiscSwapLogic.discPositions(5f, 1)
        assertEquals(1f, clamped.incomingAlpha, 0.001f)
        assertEquals(1f, VinylDiscSwapLogic.discPositions(-2f, 1).outgoingAlpha, 0.001f)
    }

    @Test
    fun waveformRatio_handles_zero_duration_and_clamps() {
        assertEquals(0.46f, VinylDiscSwapLogic.waveformRatio(0L, 0L), 0.001f)
        assertEquals(0.25f, VinylDiscSwapLogic.waveformRatio(30_000L, 120_000L), 0.001f)
        assertEquals(1f, VinylDiscSwapLogic.waveformRatio(200_000L, 120_000L), 0.001f)
        assertEquals(0f, VinylDiscSwapLogic.waveformRatio(-5L, 120_000L), 0.001f)
    }
}
