package com.techpalle.rythm.ui.navigation

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure window-size breakpoints. A phone is narrow (<600dp); medium/foldable
 * and expanded/tablet widths cap the content column and widen the grids.
 * No new dependency — callers feed this from BoxWithConstraints.
 */
object ScreenBreakpoints {
    const val COMPACT_MAX_DP = 599f
    const val MEDIUM_MIN_DP = 600f
    const val EXPANDED_MIN_DP = 840f
    const val CONTENT_MAX_DP = 840f
    const val GRID_TARGET_CELL_DP = 160f

    fun isCompact(widthDp: Float): Boolean = widthDp < MEDIUM_MIN_DP

    fun isExpanded(widthDp: Float): Boolean = widthDp >= EXPANDED_MIN_DP

    /** Content width: full width on phones, capped and centred on wide windows. */
    fun contentWidthDp(widthDp: Float): Float =
        if (isCompact(widthDp)) widthDp else min(widthDp, CONTENT_MAX_DP)

    /** Horizontal start padding used to centre capped content. */
    fun contentStartDp(widthDp: Float): Float =
        (widthDp - contentWidthDp(widthDp)) / 2f

    /** Adaptive grid column count, at least 2 even on the narrowest phone. */
    fun gridColumns(widthDp: Float, targetCellDp: Float = GRID_TARGET_CELL_DP): Int {
        val usable = max(contentWidthDp(widthDp) - 32f, targetCellDp)
        return max(2, (usable / targetCellDp).roundToInt())
    }

    /** Landscape uses the two-column Now Playing layout above this aspect ratio. */
    fun isLandscapeAspect(widthDp: Float, heightDp: Float): Boolean =
        widthDp > heightDp * 1.2f

    /** Font-scale fallback: large text may scroll but must never clip. */
    fun needsScrollFallback(contentHeightDp: Float, availableHeightDp: Float, fontScale: Float): Boolean =
        contentHeightDp * fontScale > availableHeightDp
}
