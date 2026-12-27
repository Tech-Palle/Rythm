package com.techpalle.rythm.ui.player

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.pow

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

    /** Deck plinth diameter relative to the artwork slot (reference: 176dp plinth in the hero). */
    const val DECK_SIZE_FRACTION = 0.915f

    /** Disc diameter relative to the deck (reference: 164dp record on a 176dp plinth). */
    const val DISC_SIZE_FRACTION = 164f / 176f

    /** Disc travel at progress 1, in disc widths; enough to clear the clipped slot cleanly. */
    const val SWAP_TRAVEL_DISC_WIDTHS = 1.10f

    /** Maximum in-plane spin given to a disc while it rides the swipe. */
    const val SWAP_TILT_DEG = 22f

    /** Outgoing disc shrinks as it leaves; the incoming disc grows into place. */
    const val OUTGOING_SCALE_MIN = 0.88f
    const val INCOMING_SCALE_MIN = 0.88f

    /** How far a moving disc lifts off the platter, in dp (shadow / depth cue). */
    const val DISC_LIFT_DP = 3f

    /**
     * The incoming disc approaches the centre on a faster ease (progress ^ 1.6), so it takes
     * over the platter centre before the outgoing disc has fully left: no empty middle frame.
     */
    const val INCOMING_APPROACH_EXPONENT = 1.6f

    /** Outgoing disc only starts fading out near the end of its travel. */
    const val OUTGOING_FADE_START = 0.80f

    /** Queue-end tug (no neighbour): a short elastic pull instead of a full swap. */
    const val ELASTIC_TRAVEL_DISC_WIDTHS = 0.55f
    const val ELASTIC_TILT_DEG = 9f
    const val ELASTIC_SCALE_MIN = 0.96f

    /** Progress-based positions for the outgoing and incoming discs during a swap. */
    data class DiscPositions(
        val outgoingOffsetFraction: Float,
        val incomingOffsetFraction: Float,
        val outgoingAlpha: Float,
        val incomingAlpha: Float,
    )

    /** Draw-phase transform of one disc during a swipe or disc change. */
    data class DiscVisual(
        /** Horizontal offset in disc widths (sign = swipe direction). */
        val offsetFraction: Float,
        /** In-plane spin of the disc in degrees, like a record rolling out of the way. */
        val tiltDegrees: Float,
        val scale: Float,
        val alpha: Float,
        /** 0 = seated on the platter, 1 = lifted slightly off it. */
        val lift: Float,
    )

    /** Complete visual state of the swap for one progress value. */
    data class SwapVisuals(
        val outgoing: DiscVisual,
        val incoming: DiscVisual,
        val incomingVisible: Boolean,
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

    /** How lifted the tonearm is: 0 = stylus on the record, 1 = fully parked. */
    fun tonearmLift(angleDeg: Float): Float =
        ((TONEARM_ENGAGED_DEG - angleDeg) / (TONEARM_ENGAGED_DEG - TONEARM_PARKED_DEG))
            .coerceIn(0f, 1f)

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

    /**
     * Premium record-swap transforms (used by the Vinyl Now Playing hero).
     *
     * [progress] is 0 when the current disc is seated and 1 when the incoming disc is seated.
     * [direction] is the outgoing swipe direction: -1 = swipe left / next track,
     * +1 = swipe right / previous track.
     *
     * - The outgoing disc travels just past one disc width so it clears the art slot, lifts and
     *   tilts in the travel direction, shrinks slightly, and only fades in the last 20%.
     * - The incoming disc starts one disc width away on the opposite side, smaller and lifted,
     *   then eases to the centre faster than the outgoing disc leaves. Both discs roll in the
     *   travel direction, like a record pulled out of a crate.
     * - When there is no neighbour in that direction, [hasIncoming] is false and only a short
     *   elastic tug is drawn; the disc never fades because nothing replaces it.
     */
    fun visuals(progress: Float, direction: Int, hasIncoming: Boolean): SwapVisuals {
        val p = progress.coerceIn(0f, 1f)
        val dir = if (direction >= 0) 1f else -1f

        if (!hasIncoming) {
            val scale = 1f - (1f - ELASTIC_SCALE_MIN) * p
            return SwapVisuals(
                outgoing = DiscVisual(
                    offsetFraction = dir * ELASTIC_TRAVEL_DISC_WIDTHS * p,
                    tiltDegrees = dir * ELASTIC_TILT_DEG * p,
                    scale = scale,
                    alpha = 1f,
                    lift = p * 0.6f,
                ),
                incoming = DiscVisual(
                    offsetFraction = 0f,
                    tiltDegrees = 0f,
                    scale = 1f,
                    alpha = 0f,
                    lift = 0f,
                ),
                incomingVisible = false,
            )
        }

        val remain = 1f - p
        val approach = remain.pow(INCOMING_APPROACH_EXPONENT).toFloat()
        val outgoingRise = p * p * (3f - 2f * p)
        val fadeT = ((p - OUTGOING_FADE_START) / (1f - OUTGOING_FADE_START)).coerceIn(0f, 1f)
        val outgoingFade = fadeT * fadeT * (3f - 2f * fadeT)

        return SwapVisuals(
            outgoing = DiscVisual(
                offsetFraction = dir * SWAP_TRAVEL_DISC_WIDTHS * p,
                tiltDegrees = dir * SWAP_TILT_DEG * outgoingRise,
                scale = 1f - (1f - OUTGOING_SCALE_MIN) * p * p,
                alpha = 1f - 0.85f * outgoingFade,
                lift = outgoingRise,
            ),
            incoming = DiscVisual(
                offsetFraction = -dir * SWAP_TRAVEL_DISC_WIDTHS * approach,
                tiltDegrees = dir * SWAP_TILT_DEG * approach,
                scale = INCOMING_SCALE_MIN + (1f - INCOMING_SCALE_MIN) * (1f - remain * remain * remain),
                alpha = 1f,
                lift = approach,
            ),
            incomingVisible = true,
        )
    }

    /** Clamped waveform fill ratio; safe when no song or zero duration is present. */
    fun waveformRatio(positionMs: Long, durationMs: Long, fallback: Float = 0.46f): Float =
        if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else fallback
}
