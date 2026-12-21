package com.techpalle.rythm.ui.library

/**
 * Pure staged-selection reducer for every sort surface in the app.
 *
 * The sheet only ever mutates [SortDraft.staged]. The applied choice changes
 * exclusively on [SortStageEvent.Apply]; Cancel, system back, scrim tap and
 * swipe-down all discard the draft because the host simply dismisses without
 * applying. Reopening starts a fresh draft from the currently applied choice.
 */
data class SortDraft(
    val applied: SortChoice,
    val staged: SortChoice,
) {
    val isDirty: Boolean get() = applied != staged
}

sealed interface SortStageEvent {
    data class StageKey(val key: String) : SortStageEvent
    data class StageDirection(val ascending: Boolean) : SortStageEvent
    object Apply : SortStageEvent
    object Cancel : SortStageEvent
    data class Reopen(val applied: SortChoice) : SortStageEvent
}

object StagedSort {
    fun start(applied: SortChoice): SortDraft = SortDraft(applied, applied)

    fun reduce(draft: SortDraft, event: SortStageEvent): SortDraft = when (event) {
        is SortStageEvent.StageKey ->
            draft.copy(staged = draft.staged.copy(key = event.key))

        is SortStageEvent.StageDirection ->
            draft.copy(staged = draft.staged.copy(ascending = event.ascending))

        SortStageEvent.Apply ->
            draft.copy(applied = draft.staged)

        SortStageEvent.Cancel ->
            SortDraft(applied = draft.applied, staged = draft.applied)

        is SortStageEvent.Reopen ->
            SortDraft(applied = event.applied, staged = event.applied)
    }

    /** Convenience for tests and hosts that only need the committed result. */
    fun commit(draft: SortDraft): SortChoice =
        reduce(draft, SortStageEvent.Apply).applied
}
