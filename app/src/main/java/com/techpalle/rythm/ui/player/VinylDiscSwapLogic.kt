package com.techpalle.rythm.ui.player

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Pure math for the Vinyl skin disc-change gesture and animation.
 *
 * A quick horizontal swipe on the turntable lifts the tonearm (only while playing), slides the
 * current disc out in the swipe direction while a replacement disc enters from the opposite side,
 * then lowers the tonearm again. When paused the tonearm stays parked and only the discs move.
 */
object VinylDiscSwapLogic {
    const val TONEARM_ENGAGED_DEG = 16f
    const val TONEARM_PARKED_DEG = -4f
    const val MIN_SWIPE_DP = 36f
    const val MIN_SWIPE_VELOCITY_PX_PER_SEC = 320f
    const val LIFT_DURATION_MS = 200
    const val SWAP_DURATION_MS = 360
    const val DROP_DURATION_MS = 220
    const val SPIN_DURATION_MS = 7000

    /** Progress-based positions for the outgoing and incoming discs during a swap. */
    data class DiscPositions(
        val outgoingOffsetFraction: Float,
        val incomingOffsetFraction: Float,
        val outgoingAlpha: Float,
        val incomingAlpha: Float,
    )

    /**
     * True when a gesture is a quick horizontal swipe rather than a vertical scroll or a drag
     * that belongs to the horizontal skin pager. [dxPx] / [dyPx] are total movement from down.
     */
    fun shouldStartSwap(
        dxPx: Float,
        dyPx: Float,
        velocityXPxPerSec: Float,
        density: Density,
    ): Boolean {
        val absDx = abs(dxPx)
        val absDy = abs(dyPx)
        if (absDx <= 0f || absDy > absDx) return false
        val thresholdPx = with(density) { MIN_SWIPE_DP.dp.toPx() }
        if (thresholdPx <= 0f) return false
        return absDx >= thresholdPx ||
            (absDx >= thresholdPx * 0.35f && abs(velocityXPxPerSec) >= MIN_SWIPE_VELOCITY_PX_PER_SEC)
    }

    /** Direction of a disc swap: +1 for swipe right, -1 for swipe left. */
    fun directionOf(dxPx: Float): Int = if (dxPx >= 0f) 1 else -1

    /** Tonearm angle: engaged only while playing and not mid-swap. */
    fun tonearmDegrees(playing: Boolean, swapping: Boolean): Float =
        if (playing && !swapping) TONEARM_ENGAGED_DEG else TONEARM_PARKED_DEG

    /** Outgoing disc moves in [direction], incoming disc arrives from the opposite side. */
    fun discPositions(progress: Float, direction: Int): DiscPositions {
        val p = progress.coerceIn(0f, 1f)
        val dir = if (direction >= 0) 1f else -1f
        return DiscPositions(
            outgoingOffsetFraction = dir * p,
            incomingOffsetFraction = -dir * (1f - p),
            outgoingAlpha = 1f - p,
            incomingAlpha = p,
        )
    }

    /** Clamped waveform fill ratio; safe when no song or zero duration is present. */
    fun waveformRatio(positionMs: Long, durationMs: Long, fallback: Float = 0.46f): Float =
        if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else fallback
}
