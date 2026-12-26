package com.techpalle.rythm

import com.techpalle.rythm.ui.player.ArtworkPagerLogic
import com.techpalle.rythm.ui.player.ArtworkPagerSync
import com.techpalle.rythm.ui.player.PagerAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkPagerLogicTest {

    private val queue = listOf("a", "b", "c", "d", "e")
    private val otherQueue = listOf("f", "g", "h")

    private fun syncOnQueue(index: Int, page: Int = index): ArtworkPagerSync {
        val sync = ArtworkPagerSync()
        val action = sync.onPlaybackChanged(index, queue, isScrollingNow = false, pagerCurrentPage = page)
        if (action is PagerAction.JumpToPage) {
            // Simulate the pager landing on the requested page.
            sync.onSettled(page)
        }
        // Re-run on the settled page so the tracker knows where the pager rests.
        sync.onSettled(page)
        return sync
    }

    @Test
    fun `first sync aligns a pager restored on another page`() {
        val sync = ArtworkPagerSync()
        assertEquals(
            PagerAction.JumpToPage(3),
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 1),
        )
        assertEquals(null, sync.pendingTarget)
        assertEquals(null, sync.inFlightTarget)
    }

    @Test
    fun `first sync stays put when pager matches playback`() {
        val sync = ArtworkPagerSync()
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 3),
        )
        assertEquals(null, sync.onSettled(3))
    }

    @Test
    fun `settled page different from playback is requested after debounce`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertEquals(3, sync.pendingTarget)
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(3, sync.inFlightTarget)
        assertNull(sync.pendingTarget)
    }

    @Test
    fun `latest settled selection replaces earlier pending one`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertEquals(4, sync.onSettled(4))
        assertEquals(4, sync.pendingTarget)
        assertFalse(sync.onDebounceElapsed(3))
        assertTrue(sync.onDebounceElapsed(4))
        assertEquals(4, sync.inFlightTarget)
    }

    @Test
    fun `settling on playback page or in-flight request needs no request`() {
        val sync = syncOnQueue(1)
        assertEquals(2, sync.onSettled(2))
        assertTrue(sync.onDebounceElapsed(2))
        assertEquals(2, sync.inFlightTarget)
        // User drags away and returns to the requested page before confirmation.
        assertNull(sync.onSettled(2))
        assertNull(sync.pendingTarget)
        assertFalse(sync.onDebounceElapsed(2))
    }

    @Test
    fun `own request confirmation does not move or re-request the pager`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        // The user has already swiped onward to 4 before playback confirms 3.
        assertEquals(4, sync.onSettled(4))
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertNull(sync.inFlightTarget)
        assertEquals(4, sync.pendingTarget)
        assertTrue(sync.onDebounceElapsed(4))
        assertEquals(4, sync.inFlightTarget)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(4, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertNull(sync.inFlightTarget)
        assertNull(sync.onSettled(4))
    }

    @Test
    fun `stale intermediate playback index is ignored while a newer request is in flight`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(4, sync.onSettled(4))
        assertTrue(sync.onDebounceElapsed(4))
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertEquals(4, sync.inFlightTarget)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(4, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertNull(sync.inFlightTarget)
    }

    @Test
    fun `external playback change jumps the pager without triggering a request`() {
        val sync = syncOnQueue(2)
        assertEquals(
            PagerAction.JumpToPage(3),
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 2),
        )
        // Pager lands on the new page, which is now playback truth.
        assertNull(sync.onSettled(3))
        assertFalse(sync.onDebounceElapsed(3))
    }

    @Test
    fun `external change for the whole queue jumps to a non adjacent page`() {
        val sync = syncOnQueue(0, page = 0)
        assertEquals(
            PagerAction.JumpToPage(4),
            sync.onPlaybackChanged(4, queue, isScrollingNow = false, pagerCurrentPage = 0),
        )
    }

    @Test
    fun `external change during a user drag does not yank the pager`() {
        val sync = syncOnQueue(2)
        sync.onScrollStateChanged(true)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = true, pagerCurrentPage = 2),
        )
        // The newer gesture settles on 4 and requests it.
        assertEquals(4, sync.onSettled(4))
        assertTrue(sync.onDebounceElapsed(4))
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(4, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertNull(sync.inFlightTarget)
    }

    @Test
    fun `returning to new playback truth during a drag needs no request`() {
        val sync = syncOnQueue(2)
        sync.onScrollStateChanged(true)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = true, pagerCurrentPage = 2),
        )
        assertNull(sync.onSettled(3))
        assertNull(sync.pendingTarget)
    }

    @Test
    fun `external change before debounce wins over the pending selection`() {
        val sync = syncOnQueue(1)
        assertEquals(4, sync.onSettled(4))
        assertEquals(
            PagerAction.JumpToPage(3),
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 4),
        )
        assertNull(sync.pendingTarget)
        assertFalse(sync.onDebounceElapsed(4))
    }

    @Test
    fun `pending selection matching new playback page is confirmed without a jump`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 3),
        )
        assertNull(sync.pendingTarget)
        assertFalse(sync.onDebounceElapsed(3))
    }

    @Test
    fun `starting a new scroll cancels the pending selection`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        sync.onScrollStateChanged(true)
        assertNull(sync.pendingTarget)
        assertFalse(sync.onDebounceElapsed(3))
    }

    @Test
    fun `request timeout snaps the pager back to playback truth`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(PagerAction.JumpToPage(1), sync.onRequestTimeout(3))
        assertNull(sync.inFlightTarget)
    }

    @Test
    fun `timeout of a superseded request does nothing`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(4, sync.onSettled(4))
        assertTrue(sync.onDebounceElapsed(4))
        assertEquals(PagerAction.None, sync.onRequestTimeout(3))
        assertEquals(4, sync.inFlightTarget)
    }

    @Test
    fun `timeout with a newer pending selection is deferred`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(4, sync.onSettled(4))
        assertEquals(PagerAction.None, sync.onRequestTimeout(3))
        assertEquals(4, sync.pendingTarget)
    }

    @Test
    fun `confirmation after user returned to old page realigns the pager`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        // User swipes back to the page playback still reports as current.
        sync.onScrollStateChanged(true)
        assertNull(sync.onSettled(1))
        assertEquals(
            PagerAction.JumpToPage(3),
            sync.onPlaybackChanged(3, queue, isScrollingNow = false, pagerCurrentPage = 1),
        )
        assertNull(sync.inFlightTarget)
    }

    @Test
    fun `queue replacement resets pending work and aligns with the new queue`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        assertEquals(
            PagerAction.JumpToPage(0),
            sync.onPlaybackChanged(0, otherQueue, isScrollingNow = false, pagerCurrentPage = 3),
        )
        assertNull(sync.inFlightTarget)
        assertNull(sync.pendingTarget)
        assertEquals(PagerAction.None, sync.onPlaybackChanged(0, otherQueue, false, 0))
    }

    @Test
    fun `queue replacement on the same numeric page needs no jump`() {
        val sync = syncOnQueue(2)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(2, otherQueue, isScrollingNow = false, pagerCurrentPage = 2),
        )
        assertNull(sync.onSettled(2))
    }

    @Test
    fun `queue replacement during a drag defers to the settled gesture`() {
        val sync = syncOnQueue(2)
        sync.onScrollStateChanged(true)
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(1, otherQueue, isScrollingNow = true, pagerCurrentPage = 2),
        )
        // Settles on the page the new queue says is current: nothing to request.
        assertNull(sync.onSettled(1))
        // Or settles elsewhere: requests that page from the new queue.
        assertEquals(2, sync.onSettled(2))
        assertTrue(sync.onDebounceElapsed(2))
    }

    @Test
    fun `invalid playback index clears pending state`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertEquals(
            PagerAction.None,
            sync.onPlaybackChanged(-1, emptyList(), isScrollingNow = false, pagerCurrentPage = 3),
        )
        assertNull(sync.pendingTarget)
        assertNull(sync.inFlightTarget)
    }

    @Test
    fun `settled page matched to in-flight target does not re-request`() {
        val sync = syncOnQueue(1)
        assertEquals(3, sync.onSettled(3))
        assertTrue(sync.onDebounceElapsed(3))
        // Scroll state churn without a page change.
        sync.onScrollStateChanged(true)
        assertNull(sync.onSettled(3))
        assertFalse(sync.onDebounceElapsed(3))
        assertEquals(3, sync.inFlightTarget)
    }

    @Test
    fun `page visibility shows current and entering neighbour only`() {
        assertTrue(ArtworkPagerLogic.isPageVisible(2, currentPage = 2, offsetFraction = 0f))
        assertFalse(ArtworkPagerLogic.isPageVisible(3, currentPage = 2, offsetFraction = 0f))
        assertFalse(ArtworkPagerLogic.isPageVisible(1, currentPage = 2, offsetFraction = 0f))

        assertTrue(ArtworkPagerLogic.isPageVisible(2, currentPage = 2, offsetFraction = 0.2f))
        assertTrue(ArtworkPagerLogic.isPageVisible(3, currentPage = 2, offsetFraction = 0.2f))
        assertFalse(ArtworkPagerLogic.isPageVisible(1, currentPage = 2, offsetFraction = 0.2f))

        assertTrue(ArtworkPagerLogic.isPageVisible(2, currentPage = 2, offsetFraction = -0.2f))
        assertTrue(ArtworkPagerLogic.isPageVisible(1, currentPage = 2, offsetFraction = -0.2f))
        assertFalse(ArtworkPagerLogic.isPageVisible(3, currentPage = 2, offsetFraction = -0.2f))

        // Past the halfway point the neighbour becomes the current page.
        assertTrue(ArtworkPagerLogic.isPageVisible(3, currentPage = 3, offsetFraction = -0.1f))
        assertTrue(ArtworkPagerLogic.isPageVisible(2, currentPage = 3, offsetFraction = -0.1f))
        assertFalse(ArtworkPagerLogic.isPageVisible(4, currentPage = 3, offsetFraction = -0.1f))
    }

    @Test
    fun `adjacent indices surround the current page within bounds`() {
        assertEquals(listOf(1, 3), ArtworkPagerLogic.adjacentIndices(2, 5))
        assertEquals(listOf(1), ArtworkPagerLogic.adjacentIndices(0, 5))
        assertEquals(listOf(3), ArtworkPagerLogic.adjacentIndices(4, 5))
        assertEquals(emptyList<Int>(), ArtworkPagerLogic.adjacentIndices(0, 1))
        assertEquals(emptyList<Int>(), ArtworkPagerLogic.adjacentIndices(0, 0))
    }
}
