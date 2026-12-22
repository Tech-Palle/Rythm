package com.techpalle.rythm

import com.techpalle.rythm.ui.motion.MotionLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression + curve tests for the motion pass. */
class MotionLogicTest {

    @Test
    fun collapseFraction_is_restorable_from_offset_only() {
        val f = MotionLogic.collapseFraction(106f, 300f, 64f, 24f)
        assertEquals(0.5f, f, 0.001f)
        assertEquals(0f, MotionLogic.collapseFraction(-20f, 300f, 64f, 24f), 0.001f)
        assertEquals(1f, MotionLogic.collapseFraction(999f, 300f, 64f, 24f), 0.001f)
        assertEquals(1f, MotionLogic.collapseFraction(0f, 0f, 0f, 0f), 0.001f)
    }

    @Test
    fun title_handoff_never_shows_both_titles_at_full_strength() {
        assertEquals(0f, MotionLogic.barTitleAlpha(0.65f), 0.001f)
        assertEquals(1f, MotionLogic.barTitleAlpha(0.95f), 0.001f)
        // The big title starts leaving earlier so the two titles crossfade.
        assertEquals(1f, MotionLogic.bigTitleAlpha(0.35f), 0.001f)
        assertEquals(0f, MotionLogic.bigTitleAlpha(0.85f), 0.001f)
        assertTrue(MotionLogic.bigTitleAlpha(0.65f) > 0f)
        assertTrue(MotionLogic.bigTitleAlpha(0.65f) < 1f)
        for (i in 0..100) {
            val f = i / 100f
            assertTrue(MotionLogic.titleOverlap(f) <= 1.0001f)
        }
        assertEquals(12f, MotionLogic.barTitleOffsetDp(0.65f), 0.001f)
        assertEquals(0f, MotionLogic.barTitleOffsetDp(0.95f), 0.001f)
    }

    @Test
    fun reduced_motion_disables_parallax_and_zoom_but_keeps_crossfade() {
        assertEquals(0f, MotionLogic.heroParallaxPx(0.5f, 300f, true), 0.001f)
        assertTrue(MotionLogic.heroParallaxPx(0.5f, 300f, false) < 0f)
        assertEquals(1f, MotionLogic.heroZoom(-80f, 300f, true), 0.001f)
        assertEquals(1.12f, MotionLogic.heroZoom(-300f, 300f, false), 0.001f)
        assertEquals(0.5f, MotionLogic.barTitleAlpha(0.8f), 0.001f)
    }

    @Test
    fun hide_on_scroll_thresholds_and_always_visible_cases() {
        var s = MotionLogic.nextHideState(
            MotionLogic.HideState(), 30f, false, false, false, false, false, false
        )
        assertFalse(s.visible)
        assertEquals(0f, s.accumulatedDp, 0.001f)

        s = MotionLogic.nextHideState(s, -10f, false, false, false, false, false, false)
        assertTrue(s.visible)

        // below threshold keeps previous state and accumulates
        s = MotionLogic.nextHideState(s, 5f, false, false, false, false, false, false)
        assertTrue(s.visible)
        assertEquals(5f, s.accumulatedDp, 0.001f)

        assertTrue(
            MotionLogic.nextHideState(
                MotionLogic.HideState(false), 100f, false, false, false, true, false, false
            ).visible
        )
        assertTrue(
            MotionLogic.nextHideState(
                MotionLogic.HideState(false), 100f, false, true, false, false, false, false
            ).visible
        )
        assertTrue(
            MotionLogic.nextHideState(
                MotionLogic.HideState(false), 100f, false, false, true, false, false, false
            ).visible
        )
        assertTrue(
            MotionLogic.nextHideState(
                MotionLogic.HideState(false), 100f, false, false, false, false, true, false
            ).visible
        )
        assertTrue(
            MotionLogic.nextHideState(
                MotionLogic.HideState(false), 100f, false, false, false, false, false, true
            ).visible
        )
    }

    @Test
    fun bottom_overscroll_has_resistance_and_cap() {
        assertEquals(160f, MotionLogic.overscrollCap(1000f), 0.001f)
        assertEquals(75f, MotionLogic.overscrollCap(300f), 0.001f)
        assertEquals(80f, MotionLogic.overscrollOffset(160f, 1000f), 0.001f)
        assertEquals(160f, MotionLogic.overscrollOffset(1000f, 1000f), 0.001f)
    }

    @Test
    fun pager_indicator_maps_offset_and_stretches_only_with_motion() {
        assertEquals(250f, MotionLogic.indicatorPosition(2, 0.5f, 100f), 0.001f)
        assertEquals(1f, MotionLogic.indicatorStretch(0f, false), 0.001f)
        assertEquals(1.2f, MotionLogic.indicatorStretch(0.5f, false), 0.001f)
        assertEquals(1f, MotionLogic.indicatorStretch(0.5f, true), 0.001f)
        assertEquals(-4f, MotionLogic.indicatorJiggle(-50f, false), 0.001f)
        assertEquals(0f, MotionLogic.indicatorJiggle(50f, true), 0.001f)
        assertEquals(1f, MotionLogic.pageBlendAlpha(0f), 0.001f)
        assertEquals(0.6f, MotionLogic.pageBlendAlpha(1f), 0.001f)
        assertEquals(1f, MotionLogic.pageBlendScale(0f, false), 0.001f)
        assertTrue(MotionLogic.pageBlendScale(1f, false) < 1f)
    }

    @Test
    fun sort_highlight_rectangles_never_intersect() {
        val pitch = 56f
        val order = MotionLogic.optionOverlay(0, pitch)
        val firstTop = MotionLogic.firstOptionTop(0f, pitch)
        val firstBase = MotionLogic.optionOverlay(0, pitch)
        val secondBase = MotionLogic.optionOverlay(1, pitch)
        val first = MotionLogic.Rect(firstBase.top + firstTop, firstBase.bottom + firstTop)
        val second = MotionLogic.Rect(secondBase.top + firstTop, secondBase.bottom + firstTop)
        assertFalse(order.intersects(first))
        assertFalse(first.intersects(second))
        assertEquals(40f, order.height, 0.001f)
        assertTrue(first.top >= order.bottom + 16f)
    }

    @Test
    fun add_to_queue_appends_end_allows_duplicates_and_handles_empty() {
        val q = listOf(MotionLogic.QueueItem("a"), MotionLogic.QueueItem("b"))
        val added = MotionLogic.addToQueue(q, MotionLogic.QueueItem("a"))
        assertEquals(listOf("a", "b", "a"), added.queue.map { it.uid })
        assertFalse(added.startPlayback)
        val empty = MotionLogic.addToQueue(emptyList(), MotionLogic.QueueItem("x"))
        assertEquals(listOf("x"), empty.queue.map { it.uid })
        assertTrue(empty.startPlayback)
        val unavailable = MotionLogic.addToQueue(q, MotionLogic.QueueItem("z", false))
        assertEquals(q, unavailable.queue)
        assertFalse(unavailable.startPlayback)
    }

    @Test
    fun play_next_inserts_after_current_and_paused_stays_highlighted() {
        val q = listOf(
            MotionLogic.QueueItem("a"),
            MotionLogic.QueueItem("b"),
            MotionLogic.QueueItem("c"),
        )
        assertEquals(
            listOf("a", "b", "x", "c"),
            MotionLogic.playNext(q, "b", MotionLogic.QueueItem("x")).queue.map { it.uid },
        )
        assertEquals("now", MotionLogic.highlightedUid("now", false))
        assertEquals("now", MotionLogic.highlightedUid("now", true))
        assertTrue(MotionLogic.isHighlighted("now", "now", false))
        assertFalse(MotionLogic.isHighlighted("other", "now", true))
        assertEquals(1, MotionLogic.resolveDuplicateHighlight(listOf("a", "b", "a"), "b"))
        assertEquals(0, MotionLogic.resolveDuplicateHighlight(listOf("a", "b", "a"), "a"))
    }

    @Test
    fun list_bottom_padding_includes_nav_mini_and_extra() {
        assertEquals(24f + 88f + 64f + 16f, MotionLogic.listBottomPaddingDp(24f, true, true), 0.001f)
        assertEquals(24f + 0f + 64f + 16f, MotionLogic.listBottomPaddingDp(24f, false, true), 0.001f)
        assertEquals(24f + 0f + 0f + 16f, MotionLogic.listBottomPaddingDp(24f, false, false), 0.001f)
    }

    @Test
    fun sort_option_overlays_never_intersect_order_buttons_or_each_other() {
        val orderRect = MotionLogic.orderOverlay(0, orderRowTopDp = 0f, orderRowPitchDp = 52f)
        val firstTop = MotionLogic.firstOptionTop(orderRowTopDp = 0f, orderRowHeightDp = 52f)
        val optionRects = (0..5)
            .map { MotionLogic.optionOverlay(it, rowPitchDp = 56f) }
            .map { MotionLogic.Rect(it.top + firstTop, it.bottom + firstTop) }

        optionRects.forEach { assertFalse(orderRect.intersects(it)) }
        optionRects.indices.forEach { i ->
            ((i + 1) until optionRects.size).forEach { j ->
                assertFalse(optionRects[i].intersects(optionRects[j]))
            }
        }
        // Overlay stays inside its 48dp row.
        optionRects.forEach { assertEquals(40f, it.height, 0.001f) }
    }

    @Test
    fun hero_pull_zoom_clamps_to_1_12() {
        assertEquals(1f, MotionLogic.heroZoom(0f, 300f, false), 0.001f)
        assertTrue(MotionLogic.heroZoom(-100f, 300f, false) > 1f)
        assertEquals(1.12f, MotionLogic.heroZoom(-1000f, 300f, false), 0.001f)
        assertEquals(1.12f, MotionLogic.HERO_MAX_ZOOM, 0.001f)
    }
}
