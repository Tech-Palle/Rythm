package com.techpalle.rythm.ui.components

import kotlin.math.abs

/**
 * One inset rule for every list/detail screen header.
 *
 * RythmNavHost applies the status-bar inset exactly once (as top padding on
 * the NavHost). Screens must therefore add NO status-bar padding of their own;
 * they only add this fixed internal top spacing. The pure math here is used by
 * [RythmScreenHeader] and locked by unit tests so the distance from the status
 * bar bottom to the first header content is identical on every screen.
 */
object HeaderSpacing {
    const val HEADER_TOP_DP = 2f
    const val HEADER_HEIGHT_DP = 56f
    const val BUTTON_DP = 48f
    const val TOLERANCE_DP = 1f

    fun contentTopDp(
        statusBarInsetDp: Float,
        hostTopPaddingDp: Float,
        internalTopDp: Float = HEADER_TOP_DP,
        rowHeightDp: Float = HEADER_HEIGHT_DP,
        contentHeightDp: Float = BUTTON_DP,
    ): Float = statusBarInsetDp + hostTopPaddingDp + internalTopDp +
        (rowHeightDp - contentHeightDp) / 2f

    /** All screens share hostTopPadding = 0 (NavHost already consumed the inset). */
    fun screenHeaderTopDp(statusBarInsetDp: Float): Float =
        contentTopDp(statusBarInsetDp, hostTopPaddingDp = 0f)

    fun isConsistent(a: Float, b: Float, toleranceDp: Float = TOLERANCE_DP): Boolean =
        abs(a - b) <= toleranceDp
}
