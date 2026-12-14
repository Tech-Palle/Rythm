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
 * artwork slot and the expanded artwork slot; the expanded page follows it downward so its
 * title, progress and controls rise with the card instead of appearing abruptly.
 *
 * All constructor values are pixels except [density] (px per dp) and [fontScale], which are used
 * to keep the expanded artwork clear of text and controls at any font size.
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

    private fun sp(value: Float): Float = value * fontScale * density

    /** Wide layouts put the artwork beside the controls instead of above them. */
    val isLandscape: Boolean = rootWidth > rootHeight * LANDSCAPE_ASPECT_THRESHOLD

    val miniCardHeight: Float = dp(MINI_CARD_HEIGHT_DP)
    val miniArtSize: Float = dp(MINI_ART_SIZE_DP)

    /** The floating mini card in screen pixels. */
    val miniSheet: PlayerRect

    /** The mini artwork in screen pixels. */
    val miniArt: PlayerRect

    /** The expanded player's artwork size, top and left in screen pixels. */
    val expandedArtSize: Float
    val expandedArtTop: Float
    val expandedArtLeft: Float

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

        val safeWidth = (rootWidth - leftInset - rightInset).coerceAtLeast(0f)
        if (isLandscape) {
            expandedArtTop = statusTop + dp(LANDSCAPE_ART_TOP_MARGIN_DP)
            expandedArtSize = minOf(
                            safeWidth * LANDSCAPE_ART_MAX_WIDTH_FRACTION,
                            rootHeight - statusTop - bottomInset - dp(LANDSCAPE_ART_TOP_MARGIN_DP) * 2f,
                            rootHeight * LANDSCAPE_ART_MAX_HEIGHT_FRACTION,
                        ).coerceAtLeast(dp(MIN_EXPANDED_ART_DP))
            expandedArtLeft = leftInset + dp(LANDSCAPE_ART_START_DP)
        } else {
            expandedArtTop = statusTop + dp(EXPANDED_TOP_BAR_DP) + dp(EXPANDED_TOP_GAP_DP)
            // Keep enough room below the artwork for title, artist, progress, transport and the
            // action row at the current font scale; the cover shrinks first on short screens.
            val controlsHeight = dp(EXPANDED_CONTROLS_FIXED_DP) +
                sp(TITLE_LINE_SP) + sp(ARTIST_LINE_SP)
            expandedArtSize = minOf(
                safeWidth - dp(EXPANDED_SIDE_PADDING_DP) * 2f,
                (rootHeight - expandedArtTop) * EXPANDED_ART_MAX_HEIGHT_FRACTION,
                rootHeight - bottomInset - expandedArtTop - controlsHeight,
                dp(EXPANDED_ART_MAX_SIZE_DP),
            ).coerceAtLeast(dp(MIN_EXPANDED_ART_DP))
            expandedArtLeft = leftInset + (safeWidth - expandedArtSize) / 2f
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

        val artSize = lerp(miniArtSize, expandedArtSize, smoothStep(p))
        // Move towards the centre sooner than the size grows, so the artwork never drifts past
        // the expanding card's edges.
        val artCenterX = lerp(miniArt.centerX, expandedArtLeft + expandedArtSize / 2f, easeOutCubic(p))
        val artCenterY = lerp(miniArt.centerY, expandedArtTop + expandedArtSize / 2f, p)
        val art = PlayerRect(
            left = artCenterX - artSize / 2f - sheet.left,
            top = artCenterY - artSize / 2f - sheet.top,
            right = artCenterX + artSize / 2f - sheet.left,
            bottom = artCenterY + artSize / 2f - sheet.top,
        )

        // The expanded layout reserves its artwork slot at expandedArtTop. Translating the whole
        // page by the difference between the moving artwork centre and the resting one makes the
        // title and controls travel with the artwork; it is zero when fully expanded.
        val pageOffsetY = (artCenterY - (expandedArtTop + expandedArtSize / 2f)) - sheet.top

        return PlayerFrame(
            progress = p,
            sheet = sheet,
            sheetCorner = sheetCornerAt(p),
            art = art,
            artCorner = lerp(MINI_ART_CORNER_DP.dp, EXPANDED_ART_CORNER_DP.dp, p),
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
internal const val EXPANDED_ART_CORNER_DP = 16f

// Expanded player layout.
internal const val EXPANDED_SIDE_PADDING_DP = 24f
internal const val EXPANDED_TOP_BAR_DP = 48f
internal const val EXPANDED_TOP_GAP_DP = 16f
internal const val TITLE_LINE_SP = 32f
internal const val ARTIST_LINE_SP = 24f
internal const val EXPANDED_ART_MAX_HEIGHT_FRACTION = 0.5f
internal const val MIN_EXPANDED_ART_DP = 72f
/** Spec: artwork max 340dp square on portrait. */
internal const val EXPANDED_ART_MAX_SIZE_DP = 340f

/**
 * Everything under the artwork that must fit at a 1x font scale: the gap to the progress
 * section, the seek bar and time line, the gap to the transport, the transport row, the gap to
 * the action row, the action row and the bottom padding.
 */
internal const val EXPANDED_CONTROLS_FIXED_DP = 16f + 64f + 12f + 64f + 8f + 64f + 16f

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
