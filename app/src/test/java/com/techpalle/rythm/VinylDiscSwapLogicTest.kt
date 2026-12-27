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
    fun tonearm_lift_tracks_angle_between_parked_and_engaged() {
        assertEquals(0f, VinylDiscSwapLogic.tonearmLift(VinylDiscSwapLogic.TONEARM_ENGAGED_DEG), 0.001f)
        assertEquals(1f, VinylDiscSwapLogic.tonearmLift(VinylDiscSwapLogic.TONEARM_PARKED_DEG), 0.001f)
        assertEquals(0.5f, VinylDiscSwapLogic.tonearmLift(6f), 0.001f)
        assertEquals(0f, VinylDiscSwapLogic.tonearmLift(40f), 0.001f)
        assertEquals(1f, VinylDiscSwapLogic.tonearmLift(-40f), 0.001f)
    }

    @Test
    fun visuals_rest_and_end_states_are_clean() {
        val rest = VinylDiscSwapLogic.visuals(0f, -1, hasIncoming = true)
        assertEquals(0f, rest.outgoing.offsetFraction, 0.001f)
        assertEquals(0f, rest.outgoing.tiltDegrees, 0.001f)
        assertEquals(1f, rest.outgoing.scale, 0.001f)
        assertEquals(1f, rest.outgoing.alpha, 0.001f)
        assertTrue(rest.incomingVisible)
        assertEquals(VinylDiscSwapLogic.SWAP_TRAVEL_DISC_WIDTHS, rest.incoming.offsetFraction, 0.001f)
        assertEquals(VinylDiscSwapLogic.INCOMING_SCALE_MIN, rest.incoming.scale, 0.001f)

        val end = VinylDiscSwapLogic.visuals(1f, -1, hasIncoming = true)
        assertEquals(-VinylDiscSwapLogic.SWAP_TRAVEL_DISC_WIDTHS, end.outgoing.offsetFraction, 0.001f)
        assertEquals(VinylDiscSwapLogic.OUTGOING_SCALE_MIN, end.outgoing.scale, 0.001f)
        assertEquals(0f, end.incoming.offsetFraction, 0.001f)
        assertEquals(0f, end.incoming.tiltDegrees, 0.001f)
        assertEquals(1f, end.incoming.scale, 0.001f)
        assertEquals(1f, end.incoming.alpha, 0.001f)
        assertEquals(0f, end.incoming.lift, 0.001f)
    }

    @Test
    fun visuals_travel_clears_the_slot_at_both_ends() {
        // A disc needs just over 1.086 disc widths to clear the 0.8528-art-width disc slot.
        val clearWidths = (0.5f + 0.5f * VinylDiscSwapLogic.DECK_SIZE_FRACTION * VinylDiscSwapLogic.DISC_SIZE_FRACTION) /
            (VinylDiscSwapLogic.DECK_SIZE_FRACTION * VinylDiscSwapLogic.DISC_SIZE_FRACTION)
        val rest = VinylDiscSwapLogic.visuals(0f, 1, hasIncoming = true)
        val end = VinylDiscSwapLogic.visuals(1f, 1, hasIncoming = true)
        assertTrue(kotlin.math.abs(rest.incoming.offsetFraction) >= clearWidths)
        assertTrue(kotlin.math.abs(end.outgoing.offsetFraction) >= clearWidths)
    }

    @Test
    fun visuals_never_leave_the_platter_centre_empty() {
        // offsetFraction is in disc widths, so a disc covers the platter centre while
        // |offsetFraction| <= 0.5. At every progress at least one disc must cover it.
        val dirs = listOf(-1, 1)
        for (dir in dirs) {
            for (step in 0..100) {
                val p = step / 100f
                val v = VinylDiscSwapLogic.visuals(p, dir, hasIncoming = true)
                val outgoingCovers = kotlin.math.abs(v.outgoing.offsetFraction) <= 0.5f
                val incomingCovers = kotlin.math.abs(v.incoming.offsetFraction) <= 0.5f
                assertTrue("centre empty at p=$p dir=$dir", outgoingCovers || incomingCovers)
            }
        }
    }

    @Test
    fun visuals_tilt_and_travel_mirror_with_direction() {
        val next = VinylDiscSwapLogic.visuals(0.4f, -1, hasIncoming = true)
        val prev = VinylDiscSwapLogic.visuals(0.4f, 1, hasIncoming = true)
        assertEquals(-next.outgoing.offsetFraction, prev.outgoing.offsetFraction, 0.001f)
        assertEquals(-next.incoming.offsetFraction, prev.incoming.offsetFraction, 0.001f)
        assertEquals(-next.outgoing.tiltDegrees, prev.outgoing.tiltDegrees, 0.001f)
        assertEquals(-next.incoming.tiltDegrees, prev.incoming.tiltDegrees, 0.001f)
        assertEquals(next.outgoing.scale, prev.outgoing.scale, 0.001f)
        assertEquals(next.incoming.scale, prev.incoming.scale, 0.001f)
        // Incoming and outgoing roll the same way as the swipe.
        assertTrue(kotlin.math.sign(next.outgoing.tiltDegrees) == -1f)
        assertTrue(kotlin.math.sign(next.incoming.tiltDegrees) == -1f)
    }

    @Test
    fun visuals_without_neighbour_only_tug_the_outgoing_disc() {
        val tug = VinylDiscSwapLogic.visuals(1f, 1, hasIncoming = false)
        assertFalse(tug.incomingVisible)
        assertEquals(1f, tug.outgoing.alpha, 0.001f)
        assertEquals(VinylDiscSwapLogic.ELASTIC_TRAVEL_DISC_WIDTHS, tug.outgoing.offsetFraction, 0.001f)
        assertEquals(VinylDiscSwapLogic.ELASTIC_SCALE_MIN, tug.outgoing.scale, 0.001f)
        assertEquals(0f, tug.incoming.alpha, 0.001f)
    }

    @Test
    fun waveformRatio_handles_zero_duration_and_clamps() {
        assertEquals(0.46f, VinylDiscSwapLogic.waveformRatio(0L, 0L), 0.001f)
        assertEquals(0.25f, VinylDiscSwapLogic.waveformRatio(30_000L, 120_000L), 0.001f)
        assertEquals(1f, VinylDiscSwapLogic.waveformRatio(200_000L, 120_000L), 0.001f)
        assertEquals(0f, VinylDiscSwapLogic.waveformRatio(-5L, 120_000L), 0.001f)
    }
}
