package com.techpalle.rythm.ui.player

import kotlin.math.max
import kotlin.math.min

/**
 * Pure Now Playing landscape geometry (1 dp units).
 *
 * Design rule (docs/design/screens/now-playing-landscape-dark.html):
 *  - cover side = min(available height - 32dp, 42% of safe width)
 *  - content column capped at 448dp and vertically centred on the right
 *  - 20dp page margins, 24dp gutter between cover and content
 */
object LandscapeLayout {
    const val COVER_HEIGHT_MARGIN_DP = 32f
    const val COVER_WIDTH_FRACTION = 0.42f
    const val CONTENT_MAX_DP = 448f
    const val PAGE_MARGIN_DP = 20f
    const val GUTTER_DP = 24f

    data class Geometry(
        val coverSideDp: Float,
        val contentStartDp: Float,
        val contentWidthDp: Float,
        val safeWidthDp: Float,
    )

    /**
     * @param safeWidthDp width minus left/right insets (cutouts included)
     * @param safeHeightDp height minus top/bottom insets
     */
    fun compute(safeWidthDp: Float, safeHeightDp: Float): Geometry {
        val usableWidth = max(safeWidthDp - 2f * PAGE_MARGIN_DP - GUTTER_DP, 0f)
        val availableHeight = max(safeHeightDp - COVER_HEIGHT_MARGIN_DP, 0f)
        val cover = min(availableHeight, usableWidth * COVER_WIDTH_FRACTION).coerceAtLeast(0f)
        val content = min(usableWidth - cover, CONTENT_MAX_DP).coerceAtLeast(0f)
        val contentStart = PAGE_MARGIN_DP + cover + GUTTER_DP
        return Geometry(cover, contentStart, content, safeWidthDp)
    }

    /** True when large font needs a scrollable right column instead of clipping. */
    fun needsScroll(contentHeightDp: Float, safeHeightDp: Float, fontScale: Float): Boolean =
        contentHeightDp * fontScale > safeHeightDp - COVER_HEIGHT_MARGIN_DP
}
