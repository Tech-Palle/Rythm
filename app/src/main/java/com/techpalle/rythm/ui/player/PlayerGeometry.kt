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

/** Result of the pure portrait layout calculation (all px). */
data class PortraitLayout(
    val artSide: Float,
    val artRect: PlayerRect,
    val headerHeight: Float,
    val contentHeight: Float,
    val dockHeight: Float,
    val gap: Float,
    val scrollable: Boolean,
)

/**
 * Pure portrait layout for the Cinema v2 page. The four blocks (Header, ArtBlock, Content, Dock)
 * are distributed with equal gaps (justify-between). Art side S = min(rootW - 40dp, 408dp), shrunk
 * to >= 180dp if needed; if still too tall the layout becomes scrollable with a minimum gap.
 */
fun portraitLayout(
    rootW: Float,
    rootH: Float,
    statusTop: Float,
    bottomInset: Float,
    density: Float,
    fontScale: Float,
    compact: Boolean,
): PortraitLayout {
    fun dp(v: Float): Float = v * density
    fun sp(v: Float): Float = v * density * fontScale

    val pageMargin = dp(20f)
    val artVPad = dp(16f)
    val headerTopGap = dp(8f)
    val minGap = dp(12f)
    val titleLine = sp(34f)
    val subtitleLine = sp(20f)
    val badgeLine = sp(16f)
    val badgeHeight = badgeLine * 2f + dp(8f)
    val headerHeight = statusTop + headerTopGap + maxOf(dp(48f), badgeHeight)
    val trackRowHeight = maxOf(dp(48f), titleLine + dp(4f) + subtitleLine)
    val timeRowHeight = sp(16f)
    val transportHeight = if (compact) dp(72f) else dp(80f)
    val contentHeight = trackRowHeight + dp(24f) + dp(56f) + dp(8f) + timeRowHeight + dp(24f) + transportHeight
    val dockTextHeight = sp(16f) + sp(18f) + dp(16f)
    val dockHeight = dp(16f) + maxOf(dp(48f), dockTextHeight) + dp(20f) + bottomInset

    val maxSide = minOf(rootW - pageMargin * 2f, dp(408f)).coerceAtLeast(0f)
    val minSide = minOf(dp(180f), maxSide)

    fun layoutFor(side: Float): PortraitLayout {
        val artBlockHeight = side + artVPad * 2f
        val remaining = rootH - headerHeight - artBlockHeight - contentHeight - dockHeight
        val gap = remaining / 3f
        val scrollable = gap < minGap
        val usedGap = if (scrollable) minGap else gap
        val artTop = headerHeight + usedGap + artVPad
        val artLeft = ((rootW - side) / 2f).coerceAtLeast(0f)
        return PortraitLayout(
            artSide = side,
            artRect = PlayerRect(artLeft, artTop, artLeft + side, artTop + side),
            headerHeight = headerHeight,
            contentHeight = contentHeight,
            dockHeight = dockHeight,
            gap = usedGap,
            scrollable = scrollable,
        )
    }

    val natural = layoutFor(maxSide)
    if (!natural.scrollable) return natural
    // Shrink S first (min 180dp), then fall back to scroll.
    val availableForArtBlock = rootH - headerHeight - contentHeight - dockHeight - minGap * 3f
    val shrunkSide = (availableForArtBlock - artVPad * 2f).coerceIn(minSide, maxSide)
    val shrunk = layoutFor(shrunkSide)
    if (!shrunk.scrollable) return shrunk
    return layoutFor(minSide).copy(scrollable = true)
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

    /** The expanded artwork rect in screen pixels (portrait rounded square, landscape square). */
    val expandedArtWidth: Float
    val expandedArtHeight: Float
    val expandedArtTop: Float
    val expandedArtLeft: Float
    val expandedArtCorner: Dp

    /** Canonical size for the square cover and for stable Coil requests. */
    val expandedArtSize: Float

    /** Upward drag distance (px) for a full expansion. */
    val travelPx: Float

    /** Portrait layout (single source of truth for page + geometry). Null in landscape. */
    val portrait: PortraitLayout?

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
            portrait = null
        } else {
            val compact = rootWidth <= dp(360f)
            val layout = portraitLayout(
                rootW = rootWidth,
                rootH = rootHeight,
                statusTop = statusTop,
                bottomInset = bottomInset,
                density = density,
                fontScale = fontScale,
                compact = compact,
            )
            portrait = layout
            expandedArtLeft = layout.artRect.left
            expandedArtTop = layout.artRect.top
            expandedArtWidth = layout.artSide
            expandedArtHeight = layout.artSide
            expandedArtSize = layout.artSide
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

        // Both orientations use the square-size interpolation path so the cover morph stays
        // continuous. Portrait lands on the rounded-square art slot from portraitLayout().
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
        // [art] is sheet-local while [expandedArtTop] is a screen coordinate.
        val pageOffsetY = artCenterY - (expandedArtTop + expandedArtSize / 2f) - sheet.top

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
