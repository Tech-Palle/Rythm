package com.techpalle.rythm

import com.techpalle.rythm.ui.library.SortChoice
import com.techpalle.rythm.ui.library.SortDraft
import com.techpalle.rythm.ui.library.SortStageEvent
import com.techpalle.rythm.ui.library.StagedSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SortStagingTest {
    private val applied = SortChoice("title", true)

    @Test
    fun `selection is staged and not applied until Apply`() {
        val draft = StagedSort.start(applied)
        val staged = StagedSort.reduce(draft, SortStageEvent.StageKey("artist"))
        assertEquals("title", staged.applied.key)
        assertEquals("artist", staged.staged.key)
        assertTrue(staged.isDirty)
        assertEquals(SortChoice("artist", true), StagedSort.commit(staged))
    }

    @Test
    fun `direction alone is staged`() {
        val staged = StagedSort.reduce(StagedSort.start(applied), SortStageEvent.StageDirection(false))
        assertTrue(staged.applied.ascending)
        assertFalse(staged.staged.ascending)
    }

    @Test
    fun `cancel discards every staged change`() {
        var draft = StagedSort.start(applied)
        draft = StagedSort.reduce(draft, SortStageEvent.StageKey("album"))
        draft = StagedSort.reduce(draft, SortStageEvent.StageDirection(false))
        val cancelled = StagedSort.reduce(draft, SortStageEvent.Cancel)
        assertEquals(SortDraft(applied, applied), cancelled)
        assertFalse(cancelled.isDirty)
    }

    @Test
    fun `reopen resets draft to the currently applied choice`() {
        val committed = StagedSort.reduce(
            StagedSort.reduce(StagedSort.start(applied), SortStageEvent.StageKey("year")),
            SortStageEvent.Apply,
        )
        val reopened = StagedSort.reduce(committed, SortStageEvent.Reopen(committed.applied))
        assertEquals(committed.applied, reopened.staged)
        assertFalse(reopened.isDirty)
    }

    @Test
    fun `multiple stages keep the last value per field`() {
        var draft = StagedSort.start(applied)
        draft = StagedSort.reduce(draft, SortStageEvent.StageKey("artist"))
        draft = StagedSort.reduce(draft, SortStageEvent.StageKey("album"))
        draft = StagedSort.reduce(draft, SortStageEvent.StageDirection(false))
        assertEquals("album", draft.staged.key)
        assertFalse(draft.staged.ascending)
        assertEquals("title", draft.applied.key)
    }
}
