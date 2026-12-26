package com.techpalle.rythm.ui.player

/** Result of reconciling the artwork pager with the playback queue. */
sealed interface PagerAction {
    data object None : PagerAction
    data class JumpToPage(val page: Int) : PagerAction
}

/**
 * Pure pager/playback coordination for the Now Playing artwork card pager.
 *
 * Two inputs can move the pager: the user (swipe) and playback state (next/previous,
 * notification, auto-advance, shuffle rebuild, queue edits). Rules:
 *  - A user swipe is only a candidate until the debounce elapses; the latest settled page
 *    replaces any earlier pending choice.
 *  - The debounced page is requested from playback once. The pager stays on that page while
 *    the request is in flight; playback briefly echoing intermediate indices is ignored so
 *    rapid swipes never yank the card backwards.
 *  - Playback changes that are not our own confirmation are adopted by jumping the pager
 *    (unless the user is mid-drag; the newer gesture then settles and requests itself).
 *  - If a request never shows up in playback state, [onRequestTimeout] snaps the pager back
 *    to playback truth instead of leaving artwork and audio out of sync.
 *  - A queue replacement resets all pending work and aligns the pager with the new queue.
 */
class ArtworkPagerSync {
    private var queueIds: List<String> = emptyList()
    private var playbackIndex: Int = -1
    private var pagerPage: Int = 0
    private var requestedTarget: Int? = null
    private var pendingSelection: Int? = null
    private var isUserScrolling: Boolean = false

    /** Page requested from playback that has not been confirmed by playback state yet. */
    val inFlightTarget: Int? get() = requestedTarget

    /** User-selected page waiting for the debounce to elapse. */
    val pendingTarget: Int? get() = pendingSelection

    /**
     * Playback state (or queue) changed. [pagerCurrentPage] is only consulted on the very
     * first call, so a restored pager that came back on another page still aligns.
     */
    fun onPlaybackChanged(
        newIndex: Int,
        newQueueIds: List<String>,
        isScrollingNow: Boolean,
        pagerCurrentPage: Int,
    ): PagerAction {
        if (isScrollingNow) isUserScrolling = true
        if (newIndex !in newQueueIds.indices) {
            queueIds = newQueueIds
            playbackIndex = newIndex
            requestedTarget = null
            pendingSelection = null
            return PagerAction.None
        }
        if (queueIds.isEmpty()) {
            queueIds = newQueueIds
            playbackIndex = newIndex
            pagerPage = pagerCurrentPage
            requestedTarget = null
            pendingSelection = null
            if (isUserScrolling || pagerPage == newIndex) return PagerAction.None
            pagerPage = newIndex
            return PagerAction.JumpToPage(newIndex)
        }
        if (newQueueIds != queueIds) {
            queueIds = newQueueIds
            playbackIndex = newIndex
            requestedTarget = null
            pendingSelection = null
            if (isUserScrolling || pagerPage == newIndex) return PagerAction.None
            pagerPage = newIndex
            return PagerAction.JumpToPage(newIndex)
        }
        if (newIndex == playbackIndex) return PagerAction.None
        playbackIndex = newIndex

        val target = requestedTarget
        if (target != null) {
            if (target == newIndex) {
                // Confirmation of our own request. If the user went back to the old page
                // while it was in flight (and has no newer pending choice), re-align.
                requestedTarget = null
                if (pendingSelection == null && !isUserScrolling && pagerPage != newIndex) {
                    pagerPage = newIndex
                    return PagerAction.JumpToPage(newIndex)
                }
                return PagerAction.None
            }
            // In-flight request for another page: intermediate echo or stale update.
            return PagerAction.None
        }

        val pending = pendingSelection
        if (pending != null) {
            pendingSelection = null
            if (pending == newIndex) {
                if (!isUserScrolling) pagerPage = newIndex
                return PagerAction.None
            }
        }
        if (isUserScrolling || pagerPage == newIndex) return PagerAction.None
        pagerPage = newIndex
        return PagerAction.JumpToPage(newIndex)
    }

    /** Scroll started (user drag/fling) or stopped; a new gesture cancels the pending pick. */
    fun onScrollStateChanged(isScrolling: Boolean) {
        if (isScrolling) {
            isUserScrolling = true
            pendingSelection = null
        }
    }

    /**
     * Pager came to rest on [page]. Returns the page to debounce and request from playback,
     * or null when the pager already agrees with playback or a request for it is in flight.
     */
    fun onSettled(page: Int): Int? {
        isUserScrolling = false
        pagerPage = page
        if (page == playbackIndex || page == requestedTarget) {
            pendingSelection = null
            return null
        }
        pendingSelection = page
        return page
    }

    /** Debounce elapsed for [page]. True when playback should be asked to jump to it. */
    fun onDebounceElapsed(page: Int): Boolean {
        if (isUserScrolling || pendingSelection != page) return false
        pendingSelection = null
        if (page == playbackIndex) return false
        requestedTarget = page
        return true
    }

    /** No playback confirmation arrived for [page]; fall back to playback truth. */
    fun onRequestTimeout(page: Int): PagerAction {
        if (requestedTarget != page) return PagerAction.None
        requestedTarget = null
        if (isUserScrolling || pendingSelection != null) return PagerAction.None
        if (pagerPage == playbackIndex) return PagerAction.None
        pagerPage = playbackIndex
        return PagerAction.JumpToPage(playbackIndex)
    }
}

/** Pure, testable constants and draw/selection helpers for the artwork pager. */
object ArtworkPagerLogic {
    /** Quiet time after a swipe settles before the queue jump is requested. */
    const val SETTLE_DEBOUNCE_MS = 120L

    /** Pages kept composed on either side of the visible page for preloading. */
    const val PRELOAD_PAGES = 1

    /**
     * Draw visibility of [page] at rest / mid-drag. Pages beyond the viewport stay composed
     * for preload; hiding them in the draw phase lets the pager fill any width without the
     * neighbour peeking at rest. Positive offset means dragging toward the next page.
     */
    fun isPageVisible(page: Int, currentPage: Int, offsetFraction: Float): Boolean =
        page == currentPage ||
            (offsetFraction > 0f && page == currentPage + 1) ||
            (offsetFraction < 0f && page == currentPage - 1)

    /** Queue indices adjacent to [currentIndex] to preload (artwork + palette), in order. */
    fun adjacentIndices(currentIndex: Int, pageCount: Int): List<Int> {
        if (pageCount <= 0) return emptyList()
        return listOfNotNull(
            (currentIndex - 1).takeIf { it in 0 until pageCount },
            (currentIndex + 1).takeIf { it in 0 until pageCount },
        )
    }
}
