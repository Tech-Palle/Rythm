package com.techpalle.rythm.ui.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlin.math.roundToInt

/** A rectangle in pixels, independent of Compose geometry types so it stays unit-testable. */
data class PlayerRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = left + width / 2f
    val centerY: Float get() = top + height / 2f
}

/**
 * The player at one point of the mini-card → full-player morph. Everything is in pixels;
 * [art] and [pageOffsetY] are relative to the sheet's own top-left corner.
 */
data class PlayerFrame(
    /** 0 = floating mini card, 1 = full Now Playing. */
    val progress: Float,
    /** The card/sheet box in the screen. */
    val sheet: PlayerRect,
    /** Corner radius of the card, squared off at the very end of the expansion. */
    val sheetCorner: Dp,
    /** The single shared artwork's box, relative to [sheet]. */
    val art: PlayerRect,
    /** Corner radius of the artwork (mini size to full size). */
    val artCorner: Dp,
    /** The full player page (root-sized) box, relative to [sheet], before [pageOffsetY]. */
    val page: PlayerRect,
    /** Translation of the full-player page, following the artwork (0 when expanded). */
    val pageOffsetY: Float,
    /** Alpha of the mini bar content. */
    val miniAlpha: Float,
    /** Alpha of the full-player content. */
    val expandedAlpha: Float,
)

/**
 * Responsive geometry for the continuous player morph. [frameAt] is called from the layout and
 * draw phases, so a drag re-lays-out and redraws the sheet without recomposing the app.
 *
 * The mini card floats above the bottom navigation bar, while the expanded player covers the
 * whole screen (including the navigation bar). The shared artwork moves between the mini
 * artwork slot and the expanded artwork slot; in portrait the expanded artwork is full-bleed
 * (screen width x 66% of the screen height), while landscape keeps the square cover beside the
 * controls. The expanded page follows the artwork so its content rises with the card instead of
 * appearing abruptly.
 *
 * All constructor values are pixels except [density] (px per dp) and [fontScale], which are kept
 * for responsive layouts that need text heights.
 */
class PlayerGeometry(
    val rootWidth: Float,
    val rootHeight: Float,
    val statusTop: Float,
    val bottomInset: Float,
    val leftInset: Float,
    val rightInset: Float,
    /**
     * Height of the bottom navigation bar, including its system inset. The mini card floats
     * this far above the screen bottom; the expanded player still covers the bar.
     */
    val bottomBarHeight: Float,
    val density: Float,
    val fontScale: Float,
) {
    private fun dp(value: Float): Float = value * density

    /** Wide layouts put the artwork beside the controls instead of above them. */
    val isLandscape: Boolean = rootWidth > rootHeight * LANDSCAPE_ASPECT_THRESHOLD

    val miniCardHeight: Float = dp(MINI_CARD_HEIGHT_DP)
    val miniArtSize: Float = dp(MINI_ART_SIZE_DP)

    /** The floating mini card in screen pixels. */
    val miniSheet: PlayerRect

    /** The mini artwork in screen pixels. */
    val miniArt: PlayerRect

    /** The expanded artwork rect in screen pixels (full-bleed in portrait, square in landscape). */
    val expandedArtWidth: Float
    val expandedArtHeight: Float
    val expandedArtTop: Float
    val expandedArtLeft: Float
    val expandedArtCorner: Dp

    /** Canonical size for the square landscape cover and for stable Coil requests. */
    val expandedArtSize: Float

    /** Upward drag distance (px) for a full expansion. */
    val travelPx: Float

    init {
        val miniBottom = rootHeight - bottomBarHeight - dp(MINI_BOTTOM_MARGIN_DP)
        miniSheet = PlayerRect(
            left = leftInset + dp(MINI_SIDE_MARGIN_DP),
            top = miniBottom - miniCardHeight,
            right = rootWidth - rightInset - dp(MINI_SIDE_MARGIN_DP),
            bottom = miniBottom,
        )
        miniArt = PlayerRect(
            left = miniSheet.left + dp(MINI_ART_INSET_DP),
            top = miniSheet.top + dp(MINI_ART_INSET_DP),
            right = miniSheet.left + dp(MINI_ART_INSET_DP) + miniArtSize,
            bottom = miniSheet.top + dp(MINI_ART_INSET_DP) + miniArtSize,
        )

        if (isLandscape) {
            val safeWidth = (rootWidth - leftInset - rightInset).coerceAtLeast(0f)
            expandedArtTop = statusTop + dp(LANDSCAPE_ART_TOP_MARGIN_DP)
            expandedArtSize = minOf(
                            safeWidth * LANDSCAPE_ART_MAX_WIDTH_FRACTION,
                            rootHeight - statusTop - bottomInset - dp(LANDSCAPE_ART_TOP_MARGIN_DP) * 2f,
                            rootHeight * LANDSCAPE_ART_MAX_HEIGHT_FRACTION,
                        ).coerceAtLeast(dp(MIN_EXPANDED_ART_DP))
            expandedArtLeft = leftInset + dp(LANDSCAPE_ART_START_DP)
            expandedArtWidth = expandedArtSize
            expandedArtHeight = expandedArtSize
            expandedArtCorner = LANDSCAPE_ART_CORNER_DP.dp
        } else {
            // Cinema design: the sharp artwork is a full-bleed background layer ending at 66%
            // of the screen height, so it draws behind the status bar and the top bar.
            expandedArtLeft = 0f
            expandedArtTop = 0f
            expandedArtWidth = rootWidth
            expandedArtHeight = rootHeight * PORTRAIT_ART_HEIGHT_FRACTION
            expandedArtSize = maxOf(expandedArtWidth, expandedArtHeight)
            expandedArtCorner = 0.dp
        }

        travelPx = miniSheet.top.coerceAtLeast(1f)
    }

    /** The sheet, artwork and content alphas at [progress] (0..1). */
    fun frameAt(progress: Float): PlayerFrame {
        val p = progress.coerceIn(0f, 1f)
        val sheet = PlayerRect(
            left = lerp(miniSheet.left, 0f, p),
            top = lerp(miniSheet.top, 0f, p),
            right = lerp(miniSheet.right, rootWidth, p),
            bottom = lerp(miniSheet.bottom, rootHeight, p),
        )

        // Portrait follows the Cinema spec: interpolate the artwork edges directly from the mini
        // thumbnail to the full-bleed rect. Landscape keeps the previous square-size interpolation
        // so its morph is byte-for-byte the layout it had before this pass.
        val art: PlayerRect
        val pageOffsetY: Float
        if (isLandscape) {
            val artSize = lerp(miniArtSize, expandedArtSize, smoothStep(p))
            val artCenterX = lerp(
                miniArt.centerX,
                expandedArtLeft + expandedArtSize / 2f,
                easeOutCubic(p),
            )
            val artCenterY = lerp(miniArt.centerY, expandedArtTop + expandedArtSize / 2f, p)
            art = PlayerRect(
                left = artCenterX - artSize / 2f - sheet.left,
                top = artCenterY - artSize / 2f - sheet.top,
                right = artCenterX + artSize / 2f - sheet.left,
                bottom = artCenterY + artSize / 2f - sheet.top,
            )
            pageOffsetY =
                artCenterY - (expandedArtTop + expandedArtSize / 2f) - sheet.top
        } else {
            val artLeft = lerp(miniArt.left, expandedArtLeft, p)
            val artTop = lerp(miniArt.top, expandedArtTop, p)
            val artRight = lerp(miniArt.right, expandedArtLeft + expandedArtWidth, p)
            val artBottom = lerp(miniArt.bottom, expandedArtTop + expandedArtHeight, p)
            art = PlayerRect(
                left = artLeft - sheet.left,
                top = artTop - sheet.top,
                right = artRight - sheet.left,
                bottom = artBottom - sheet.top,
            )
            // The page's artwork slot rests at the expanded artwork centre. Offsetting the page
            // by the delta keeps the content following the moving artwork; zero at full size.
            // [art] is sheet-local while [expandedArtTop] is a screen coordinate.
            pageOffsetY = art.centerY - (expandedArtTop + expandedArtHeight / 2f)
        }

        return PlayerFrame(
            progress = p,
            sheet = sheet,
            sheetCorner = sheetCornerAt(p),
            art = art,
            artCorner = lerp(MINI_ART_CORNER_DP.dp, expandedArtCorner, p),
            // The page is root-sized, laid out from the sheet's start and translated by
            // [pageOffsetY], so its resting artwork slot tracks the shared artwork.
            page = PlayerRect(
                left = -sheet.left,
                top = 0f,
                right = rootWidth - sheet.left,
                bottom = rootHeight,
            ),
            pageOffsetY = pageOffsetY,
            miniAlpha = miniContentAlpha(p),
            expandedAlpha = expandedContentAlpha(p),
        )
    }

    private fun sheetCornerAt(progress: Float): Dp =
        if (progress <= SHEET_SQUARE_START) {
            SHEET_CORNER_DP.dp
        } else {
            lerp(
                SHEET_CORNER_DP.dp,
                0.dp,
                (progress - SHEET_SQUARE_START) / (1f - SHEET_SQUARE_START),
            )
        }
}

/** The sheet is full screen at the end; square its corners only in the final sliver. */
private const val SHEET_SQUARE_START = 0.88f

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun smoothStep(fraction: Float): Float {
    val t = fraction.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(fraction: Float): Float {
    val inverse = 1f - fraction.coerceIn(0f, 1f)
    return 1f - inverse * inverse * inverse
}

// Mini card (kept in sync with MiniPlayer.kt, which owns the card content).
internal const val MINI_SIDE_MARGIN_DP = 16f
internal const val MINI_ART_INSET_DP = 8f
internal const val MINI_ART_SIZE_DP = 44f
internal const val MINI_ART_TO_TEXT_DP = 12f
internal const val MINI_END_PADDING_DP = 4f

// Shapes.
internal const val SHEET_CORNER_DP = 16f
internal const val MINI_ART_CORNER_DP = 4f
internal const val LANDSCAPE_ART_CORNER_DP = 12f

// Cinema portrait: the expanded artwork is a full-bleed background ending below the controls.
internal const val PORTRAIT_ART_HEIGHT_FRACTION = 0.66f

/** Used by landscape only, so the square cover never gets smaller than this. */
internal const val MIN_EXPANDED_ART_DP = 72f

// Wide layout.
internal const val LANDSCAPE_ASPECT_THRESHOLD = 1.2f
internal const val LANDSCAPE_ART_START_DP = 32f
internal const val LANDSCAPE_ART_TOP_MARGIN_DP = 16f
internal const val LANDSCAPE_ART_MAX_WIDTH_FRACTION = 0.42f
internal const val LANDSCAPE_ART_MAX_HEIGHT_FRACTION = 0.76f

/** Pixels from dp; used by the host to convert measured inset/bar heights. */
internal fun Float.dpToPx(density: Float): Float = this * density

/** Rounds a pixel size for a Coil request (stable across the morph so the image never reloads). */
internal fun artworkRequestSizePx(sizePx: Float): Int = sizePx.roundToInt().coerceAtLeast(1)
