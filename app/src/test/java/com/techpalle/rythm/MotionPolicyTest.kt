package com.techpalle.rythm

import com.techpalle.rythm.ui.motion.MotionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPolicyTest {

    // ---- N. toast policy ----
    @Test
    fun toast_auto_dismisses_after_about_four_seconds() {
        assertEquals(4_000L, MotionPolicy.durationMs(withUndo = false))
        assertEquals(4_000L, MotionPolicy.durationMs(withUndo = true))
        assertFalse(MotionPolicy.shouldAutoDismiss(3_999L, false))
        assertTrue(MotionPolicy.shouldAutoDismiss(4_000L, false))
        assertTrue(MotionPolicy.shouldAutoDismiss(4_500L, true))
    }

    @Test
    fun new_toast_replaces_old_immediately_and_undo_commits_on_dismiss() {
        assertEquals("next", MotionPolicy.resolveReplacement("old", "next"))
        assertTrue(MotionPolicy.undoCommitsOnDismiss())
    }

    // ---- P. menu dismissal (regression: Play next from Search left the sheet open) ----
    @Test
    fun every_menu_action_dismisses_in_the_shared_component() {
        val actions = MotionPolicy.allActions()
        assertEquals(12, actions.size)
        actions.forEach { assertTrue(MotionPolicy.dismissAfter(it)) }
    }

    // ---- Q. album play ----
    @Test
    fun album_play_disabled_when_empty_toggles_when_playing() {
        assertEquals(MotionPolicy.AlbumPlay.Disabled, MotionPolicy.albumPlay(0, false))
        assertEquals(MotionPolicy.AlbumPlay.Disabled, MotionPolicy.albumPlay(-1, true))
        assertEquals(MotionPolicy.AlbumPlay.TogglePause, MotionPolicy.albumPlay(5, true))
        assertEquals(MotionPolicy.AlbumPlay.PlayFromStart, MotionPolicy.albumPlay(5, false))
    }

    // ---- R. add-to-playlist membership ----
    @Test
    fun add_to_playlist_membership_prevents_duplicates() {
        val state = MotionPolicy.membership(listOf(1L, 2L, 3L), setOf(2L))
        assertEquals(
            listOf(
                MotionPolicy.Membership(1L, false),
                MotionPolicy.Membership(2L, true),
                MotionPolicy.Membership(3L, false),
            ),
            state,
        )
        assertFalse(MotionPolicy.shouldAdd(alreadyIn = true))
        assertTrue(MotionPolicy.shouldAdd(alreadyIn = false))
        assertTrue(MotionPolicy.shouldAdd(alreadyIn = true, allowDuplicates = true))
    }
}
