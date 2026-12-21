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

data class CinemaPortraitLayout(
    val sideDp: Float,
    val headerHeightDp: Float,
    val contentHeightDp: Float,
    val dockHeightDp: Float,
    val gapDp: Float,
    val coverTopDp: Float,
    val scrollable: Boolean,
)

/**
 * Pure portrait layout for the Cinema cover page (dp). Equal gaps between Header, ArtBlock,
 * Content and Dock. S shrinks before scrolling.
 */
fun cinemaPortraitLayout(
    rootWidthDp: Float,
    rootHeightDp: Float,
    statusTopDp: Float,
    bottomInsetDp: Float,
    fontScale: Float,
): CinemaPortraitLayout {
    val titleLine = 34f * fontScale
    val subtitleLine = 20f * fontScale
    val trackRowHeight = maxOf(48f, titleLine + 4f + subtitleLine)
    val timeRowHeight = 16f * fontScale
    val contentHeight = trackRowHeight + 24f + 56f + 8f + timeRowHeight + 24f + (80f + 4f * 2f)
    val queueTextHeight = 16f * fontScale + 18f * fontScale + 8f * 2f
    val dockHeight = 16f + maxOf(56f, queueTextHeight) + 24f + bottomInsetDp
    val badgeHeight = 32f * fontScale + 4f * 2f
    val headerHeight = statusTopDp + 8f + maxOf(48f, badgeHeight)

    fun layoutFor(side: Float): CinemaPortraitLayout {
        val gap = ((rootHeightDp - headerHeight - (side + 32f) - contentHeight - dockHeight) / 3f)
        val scrollable = gap < 0f
        val usedGap = maxOf(0f, gap)
        val coverTop = headerHeight + usedGap + 16f
        return CinemaPortraitLayout(
            sideDp = side,
            headerHeightDp = headerHeight,
            contentHeightDp = contentHeight,
            dockHeightDp = dockHeight,
            gapDp = usedGap,
            coverTopDp = coverTop,
            scrollable = scrollable,
        )
    }

    val naturalSide = minOf(rootWidthDp - 40f, 408f)
    val natural = layoutFor(naturalSide)
    if (!natural.scrollable) return natural

    val deficit = -((rootHeightDp - headerHeight - (naturalSide + 32f) - contentHeight - dockHeight) / 3f) * 3f
    val shrunkSide = (naturalSide - deficit).coerceAtLeast(180f)
    val shrunk = layoutFor(shrunkSide)
    if (!shrunk.scrollable) return shrunk
    return layoutFor(180f.coerceAtMost(naturalSide)).copy(gapDp = 0f, scrollable = true)
}

/**
 * The player at one point of the mini-card -> full-player morph. Everything is in pixels;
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
 */
class PlayerGeometry(
    val rootWidth: Float,
    val rootHeight: Float,
    val statusTop: Float,
    val bottomInset: Float,
    val leftInset: Float,
    val rightInset: Float,
    val bottomBarHeight: Float,
    val density: Float,
    val fontScale: Float,
    /** 0 = full-size mini card, 1 = compact card while the Library list scrolls. */
    val miniCollapse: Float = 0f,
) {
    private fun dp(value: Float): Float = value * density

    /** Wide layouts put the artwork beside the controls instead of above them. */
    val isLandscape: Boolean = rootWidth > rootHeight * LANDSCAPE_ASPECT_THRESHOLD

    val miniCardHeight: Float = dp(lerp(MINI_CARD_HEIGHT_DP, MINI_COLLAPSED_HEIGHT_DP, miniCollapse))
    val miniArtSize: Float = dp(lerp(MINI_ART_SIZE_DP, MINI_COLLAPSED_ART_DP, miniCollapse))
    private val miniSideMargin: Float = lerp(MINI_SIDE_MARGIN_DP, MINI_COLLAPSED_SIDE_MARGIN_DP, miniCollapse)
    private val miniArtInset: Float = lerp(MINI_ART_INSET_DP, MINI_COLLAPSED_ART_INSET_DP, miniCollapse)

    /** The floating mini card in screen pixels. */
    val miniSheet: PlayerRect

    /** The mini artwork in screen pixels. */
    val miniArt: PlayerRect

    /** The expanded artwork rect in screen pixels (square cover in both orientations). */
    val expandedArtWidth: Float
    val expandedArtHeight: Float
    val expandedArtTop: Float
    val expandedArtLeft: Float
    val expandedArtCorner: Dp

    /** Canonical size for the square cover and for stable Coil requests. */
    val expandedArtSize: Float

    /** Upward drag distance (px) for a full expansion. */
    val travelPx: Float

    init {
        val miniBottom = rootHeight - bottomBarHeight - dp(MINI_BOTTOM_MARGIN_DP)
        miniSheet = PlayerRect(
            left = leftInset + dp(miniSideMargin),
            top = miniBottom - miniCardHeight,
            right = rootWidth - rightInset - dp(miniSideMargin),
            bottom = miniBottom,
        )
        miniArt = PlayerRect(
            left = miniSheet.left + dp(miniArtInset),
            top = miniSheet.top + dp(miniArtInset),
            right = miniSheet.left + dp(miniArtInset) + miniArtSize,
            bottom = miniSheet.top + dp(miniArtInset) + miniArtSize,
        )

        if (isLandscape) {
            val safeWidth = (rootWidth - leftInset - rightInset).coerceAtLeast(0f)
            expandedArtTop = statusTop + dp(LANDSCAPE_ART_TOP_MARGIN_DP)
            // Landscape cover side = min(available height - 32dp, 42% safe width).
            // No height-percentage cap and no fixed floor: a floor could exceed
            // the available height on short windows and clip the artwork.
            val availableHeight = rootHeight - statusTop - bottomInset -
                dp(LandscapeLayout.COVER_HEIGHT_MARGIN_DP)
            expandedArtSize = minOf(
                safeWidth * LANDSCAPE_ART_MAX_WIDTH_FRACTION,
                availableHeight,
            ).coerceAtLeast(0f)
            expandedArtLeft = leftInset + dp(LANDSCAPE_ART_START_DP)
            expandedArtWidth = expandedArtSize
            expandedArtHeight = expandedArtSize
            expandedArtCorner = LANDSCAPE_ART_CORNER_DP.dp
        } else {
            val layout = cinemaPortraitLayout(
                rootWidthDp = rootWidth / density,
                rootHeightDp = rootHeight / density,
                statusTopDp = statusTop / density,
                bottomInsetDp = bottomInset / density,
                fontScale = fontScale,
            )
            val sidePx = layout.sideDp * density
            expandedArtLeft = (rootWidth - sidePx) / 2f
            expandedArtTop = layout.coverTopDp * density
            expandedArtWidth = sidePx
            expandedArtHeight = sidePx
            expandedArtSize = sidePx
            expandedArtCorner = 24.dp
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

        // Same square interpolation for both orientations (mini thumbnail -> expanded cover).
        val artSize = lerp(miniArtSize, expandedArtSize, smoothStep(p))
        val artCenterX = lerp(
            miniArt.centerX,
            expandedArtLeft + expandedArtSize / 2f,
            easeOutCubic(p),
        )
        val artCenterY = lerp(miniArt.centerY, expandedArtTop + expandedArtSize / 2f, p)
        val art = PlayerRect(
            left = artCenterX - artSize / 2f - sheet.left,
            top = artCenterY - artSize / 2f - sheet.top,
            right = artCenterX + artSize / 2f - sheet.left,
            bottom = artCenterY + artSize / 2f - sheet.top,
        )
        val pageOffsetY = artCenterY - (expandedArtTop + expandedArtSize / 2f) - sheet.top

        return PlayerFrame(
            progress = p,
            sheet = sheet,
            sheetCorner = sheetCornerAt(p),
            art = art,
            artCorner = lerp(MINI_ART_CORNER_DP.dp, expandedArtCorner, p),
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

internal fun artworkRequestSizePx(sizePx: Float): Int = sizePx.roundToInt().coerceAtLeast(1)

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
internal const val MINI_COLLAPSED_HEIGHT_DP = 48f
internal const val MINI_COLLAPSED_SIDE_MARGIN_DP = 12f
internal const val MINI_COLLAPSED_ART_INSET_DP = 6f
internal const val MINI_COLLAPSED_ART_DP = 36f
internal const val MINI_ART_TO_TEXT_DP = 12f
internal const val MINI_END_PADDING_DP = 4f

// Shapes.
internal const val SHEET_CORNER_DP = 16f
internal const val MINI_ART_CORNER_DP = 4f
internal const val LANDSCAPE_ART_CORNER_DP = 12f

/** Used by landscape only, so the square cover never gets smaller than this. */
internal const val MIN_EXPANDED_ART_DP = 72f

// Wide layout.
internal const val LANDSCAPE_ASPECT_THRESHOLD = 1.2f
internal const val LANDSCAPE_ART_START_DP = 32f
internal const val LANDSCAPE_ART_TOP_MARGIN_DP = 16f
internal const val LANDSCAPE_ART_MAX_WIDTH_FRACTION = 0.42f
internal const val LANDSCAPE_ART_MAX_HEIGHT_FRACTION = 0.72f