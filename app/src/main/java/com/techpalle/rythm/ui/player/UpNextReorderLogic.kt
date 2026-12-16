package com.techpalle.rythm.ui.player

import kotlin.math.roundToInt

/**
 * Pure math for Up Next drag reordering.
 *
 * Kept outside composables so the drop decision is deterministic and testable,
 * and so short and long queues use exactly the same rules. Positions here are
 * display positions inside the "up next" list; `PlaybackController` still owns
 * the real timeline order.
 */
object UpNextReorderLogic {

    /** Display position reached after travelling [travelPx] by [stridePx] per row. */
    fun targetPosition(from: Int, travelPx: Float, stridePx: Float, size: Int): Int {
        if (size <= 0) return 0
        val last = size - 1
        val start = from.coerceIn(0, last)
        if (stridePx <= 0f) return start
        return (start + (travelPx / stridePx).roundToInt()).coerceIn(0, last)
    }

    /**
     * Keeps the lifted row under the finger but stops it flying past the list
     * ends when the finger leaves the sheet during a drag.
     */
    fun clampedTravel(travelPx: Float, from: Int, stridePx: Float, size: Int): Float {
        if (size <= 0 || stridePx <= 0f) return 0f
        val start = from.coerceIn(0, size - 1)
        return travelPx.coerceIn(-start * stridePx, (size - 1 - start) * stridePx)
    }

    /**
     * Small sub-row offset left over after a drop. Animating this to zero lands
     * the row exactly under the finger without a jump or a snap-back.
     */
    fun settleOffsetPx(travelPx: Float, stridePx: Float, from: Int, target: Int): Float {
        if (stridePx <= 0f) return 0f
        return travelPx - stridePx * (target - from)
    }

    /** Translation of a row displaced by a drag from [from] toward [target]. */
    fun neighbourShiftPx(position: Int, from: Int, target: Int, stridePx: Float): Float = when {
        from < target && position in (from + 1)..target -> -stridePx
        from > target && position in target until from -> stridePx
        else -> 0f
    }
}
