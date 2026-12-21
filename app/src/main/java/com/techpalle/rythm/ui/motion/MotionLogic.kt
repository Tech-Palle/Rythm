package com.techpalle.rythm.ui.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure motion/queue math for the motion pass. No Compose or Android dependencies so every
 * curve and state machine is unit-testable without a device. Values are plain pixels or dp.
 */
object MotionLogic {

    // ---------------------------------------------------------------------------
    // 3.5 detail collapse / title handoff
    // ---------------------------------------------------------------------------
    const val TITLE_HANDOFF_START = 0.65f
    const val TITLE_HANDOFF_END = 0.95f
    const val BAR_TITLE_RISE_DP = 12f
    const val HERO_PARALLAX_FACTOR = 0.5f
    const val HERO_FADE_AT_FULL = 0.15f
    const val HERO_MAX_ZOOM = 1.12f
    const val BAR_SCRIM_ALPHA = 0.92f

    fun progress(value: Float, start: Float, end: Float): Float =
        ((value - start) / (end - start)).coerceIn(0f, 1f)

    fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction

    /** One scroll fraction drives every detail-header effect. */
    fun collapseFraction(
        offsetPx: Float,
        heroHeightPx: Float,
        barHeightPx: Float,
        statusBarPx: Float,
    ): Float {
        val distance = heroHeightPx - barHeightPx - statusBarPx
        return if (distance <= 0f) 1f else (offsetPx / distance).coerceIn(0f, 1f)
    }

    fun barTitleAlpha(f: Float): Float =
        lerp(0f, 1f, progress(f, TITLE_HANDOFF_START, TITLE_HANDOFF_END))

    fun barTitleOffsetDp(f: Float): Float =
        lerp(BAR_TITLE_RISE_DP, 0f, progress(f, TITLE_HANDOFF_START, TITLE_HANDOFF_END))

    fun bigTitleAlpha(f: Float): Float =
        lerp(1f, 0f, progress(f, TITLE_HANDOFF_START, TITLE_HANDOFF_END))

    /** Never shows both titles at full strength: the sum is at most 1 plus a tiny crossfade. */
    fun titleOverlap(f: Float): Float = barTitleAlpha(f) + bigTitleAlpha(f)

    fun heroAlpha(f: Float): Float = lerp(1f, 1f - HERO_FADE_AT_FULL, f)

    fun heroParallaxPx(f: Float, heroHeightPx: Float, reducedMotion: Boolean): Float =
        if (reducedMotion) 0f else -f * heroHeightPx * HERO_PARALLAX_FACTOR

    fun heroZoom(pullDownPx: Float, heroHeightPx: Float, reducedMotion: Boolean): Float {
        if (reducedMotion || heroHeightPx <= 0f) return 1f
        val ratio = (-pullDownPx / heroHeightPx).coerceIn(0f, 1f)
        return lerp(1f, HERO_MAX_ZOOM, ratio)
    }

    fun barScrimAlpha(f: Float): Float =
        BAR_SCRIM_ALPHA * (f * f * (3f - 2f * f))

    fun dividerAlpha(f: Float): Float = progress(f, 0.85f, 1f)

    // ---------------------------------------------------------------------------
    // 3.7 hide on scroll
    // ---------------------------------------------------------------------------
    const val HIDE_THRESHOLD_DP = 24f
    const val SHOW_THRESHOLD_DP = 8f

    data class HideState(val visible: Boolean = true, val accumulatedDp: Float = 0f)

    /**
     * deltaDp is the scroll delta: positive means content moved up (scrolling down the list).
     * Returns a new state. Never consumes scroll; callers only observe.
     */
    fun nextHideState(
        state: HideState,
        deltaDp: Float,
        atTop: Boolean,
        atEnd: Boolean,
        contentFits: Boolean,
        accessibilityEnabled: Boolean,
        navDragging: Boolean,
        overlayOpen: Boolean,
    ): HideState {
        if (accessibilityEnabled || navDragging || overlayOpen || contentFits || atTop) {
            return HideState(visible = true, accumulatedDp = 0f)
        }
        // At end, keep nav visible so last items / controls remain reachable.
        if (atEnd) return HideState(visible = true, accumulatedDp = 0f)
        // Any upward scroll shows immediately (snappy). Downward accumulates.
        if (deltaDp < 0f) return HideState(visible = true, accumulatedDp = 0f)
        val acc = (state.accumulatedDp.coerceAtLeast(0f)) + deltaDp
        return if (acc >= HIDE_THRESHOLD_DP) HideState(false, 0f) else HideState(state.visible, acc)
    }

    // ---------------------------------------------------------------------------
    // 3.8 bottom overscroll
    // ---------------------------------------------------------------------------
    const val OVERSCROLL_FRICTION = 0.5f
    const val OVERSCROLL_MAX_FRACTION = 0.25f
    const val OVERSCROLL_MAX_DP = 160f
    const val OVERSCROLL_SPRING_DAMPING = 0.8f

    fun overscrollCap(viewportDp: Float): Float =
        minOf(viewportDp * OVERSCROLL_MAX_FRACTION, OVERSCROLL_MAX_DP)

    /** Increasing resistance; clamped to the cap. */
    fun overscrollOffset(rawDragDp: Float, viewportDp: Float): Float =
        (rawDragDp * OVERSCROLL_FRICTION).coerceIn(0f, overscrollCap(viewportDp))

    // ---------------------------------------------------------------------------
    // 3.1 pager -> capsule indicator
    // ---------------------------------------------------------------------------
    const val INDICATOR_MAX_STRETCH = 1.2f
    const val INDICATOR_JIGGLE_DP = 4f

    /** Position in dp from the start of a uniformly sized tab strip. */
    fun indicatorPosition(page: Int, offsetFraction: Float, tabWidthDp: Float): Float =
        (page + offsetFraction) * tabWidthDp

    fun indicatorStretch(offsetFraction: Float, reducedMotion: Boolean): Float {
        if (reducedMotion) return 1f
        return lerp(
            1f,
            INDICATOR_MAX_STRETCH,
            sin(PI * abs(offsetFraction).coerceIn(0f, 1f)).toFloat(),
        )
    }

    fun indicatorJiggle(settleOffsetDp: Float, reducedMotion: Boolean): Float =
        if (reducedMotion) 0f else settleOffsetDp.coerceIn(-INDICATOR_JIGGLE_DP, INDICATOR_JIGGLE_DP)

    fun pageBlendAlpha(offsetFraction: Float): Float =
        lerp(1f, 0.6f, progress(abs(offsetFraction), 0f, 1f))

    fun pageBlendScale(offsetFraction: Float, reducedMotion: Boolean): Float =
        if (reducedMotion) 1f else lerp(1f, 0.97f, progress(abs(offsetFraction), 0f, 1f))

    // ---------------------------------------------------------------------------
    // 3.2 sort overlay metrics
    // ---------------------------------------------------------------------------
    const val OVERLAY_HEIGHT_DP = 40f
    const val OVERLAY_INSET_DP = 4f
    const val ORDER_OPTION_GAP_DP = 20f
    const val MIN_ROW_HEIGHT_DP = 48f

    data class Rect(val top: Float, val bottom: Float) {
        val height: Float get() = bottom - top
        fun intersects(other: Rect): Boolean = top < other.bottom && other.top < bottom
    }

    fun optionOverlay(index: Int, rowPitchDp: Float): Rect {
        val rowTop = index * rowPitchDp
        val extra = (rowPitchDp - MIN_ROW_HEIGHT_DP).coerceAtLeast(0f) / 2f
        return Rect(
            rowTop + extra + OVERLAY_INSET_DP,
            rowTop + extra + OVERLAY_INSET_DP + OVERLAY_HEIGHT_DP,
        )
    }

    fun orderOverlay(index: Int, orderRowTopDp: Float, orderRowPitchDp: Float): Rect =
        optionOverlay(index, orderRowPitchDp).let {
            Rect(it.top + orderRowTopDp, it.bottom + orderRowTopDp)
        }

    /** First option row must start after the order block plus a clear section gap. */
    fun firstOptionTop(orderRowTopDp: Float, orderRowHeightDp: Float): Float =
        orderRowTopDp + orderRowHeightDp + ORDER_OPTION_GAP_DP

    // ---------------------------------------------------------------------------
    // 3.3 / 3.9 queue operations and highlight resolver
    // ---------------------------------------------------------------------------
    data class QueueItem(val uid: String, val available: Boolean = true)

    /** Pair of (new queue, startPlayback) for the Add to queue / Play next actions. */
    data class QueueResult(val queue: List<QueueItem>, val startPlayback: Boolean)

    /**
     * Appends to the END of the current playback order. With shuffle on the caller passes the
     * already-shuffled queue, so appending still lands at the end of playback order.
     * Duplicates are allowed; unavailable songs are ignored; an empty queue behaves like Play.
     */
    fun addToQueue(queue: List<QueueItem>, song: QueueItem): QueueResult =
        if (!song.available) QueueResult(queue, false)
        else if (queue.isEmpty()) QueueResult(listOf(song), true)
        else QueueResult(queue + song, false)

    /** Inserts directly after the current entry; duplicates allowed. */
    fun playNext(queue: List<QueueItem>, currentUid: String?, song: QueueItem): QueueResult {
        if (!song.available) return QueueResult(queue, false)
        if (queue.isEmpty()) return QueueResult(listOf(song), true)
        val index = queue.indexOfFirst { it.uid == currentUid }
        if (index < 0) return QueueResult(queue + song, false)
        return QueueResult(
            queue.subList(0, index + 1) + song + queue.subList(index + 1, queue.size),
            false,
        )
    }

    /** Highlight follows the current media item, never isPlaying. */
    fun highlightedUid(currentUid: String?, isPlaying: Boolean): String? {
        // isPlaying is deliberately unused: paused tracks stay highlighted.
        @Suppress("UNUSED_PARAMETER")
        val ignored = isPlaying
        return currentUid
    }

    fun isHighlighted(itemUid: String, currentUid: String?, isPlaying: Boolean): Boolean =
        currentUid != null && itemUid == highlightedUid(currentUid, isPlaying)

    /** Stable tie-breaker so duplicate songs with different uids highlight only one row. */
    fun resolveDuplicateHighlight(uids: List<String>, currentUid: String?): Int =
        if (currentUid == null) -1 else uids.indexOf(currentUid)

    // ---------------------------------------------------------------------------
    // E. detail hero pull-zoom helper (pure)
    // ---------------------------------------------------------------------------
    const val HERO_ZOOM_MAX = 1.12f

    fun heroPullZoomScale(pullPx: Float, heroHeightPx: Float): Float {
        if (pullPx <= 0f || heroHeightPx <= 0f) return 1f
        return (1f + (pullPx / heroHeightPx) * 0.12f).coerceAtMost(HERO_ZOOM_MAX)
    }

    // ---------------------------------------------------------------------------
    // O. bottom padding helper (pure)
    // ---------------------------------------------------------------------------
    const val NAV_HEIGHT_DP = 88f
    const val MINI_PLAYER_HEIGHT_DP = 64f
    const val LIST_BOTTOM_EXTRA_DP = 16f

    fun listBottomPaddingDp(
        navBarInsetDp: Float,
        navVisible: Boolean,
        miniPlayerVisible: Boolean,
        extraDp: Float = LIST_BOTTOM_EXTRA_DP,
    ): Float {
        val nav = if (navVisible) NAV_HEIGHT_DP else 0f
        val mini = if (miniPlayerVisible) MINI_PLAYER_HEIGHT_DP else 0f
        return navBarInsetDp + nav + mini + extraDp
    }

    // ---------------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------------
    fun criticallyDampedSpringStiffness(damping: Float, naturalFrequency: Float): Float =
        2f * damping * naturalFrequency

    fun criticallyDampedSettleMs(frequencyHz: Float): Long =
        (1000f / maxOf(0.001f, frequencyHz) * sqrt(2f)).toLong()
}
