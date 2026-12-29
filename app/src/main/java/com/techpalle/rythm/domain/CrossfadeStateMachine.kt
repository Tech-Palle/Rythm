package com.techpalle.rythm.domain

/** Centralized lifecycle of a single deck-to-deck crossfade. */
enum class CrossfadePhase {
    IDLE,
    PREPARING_NEXT,
    NEXT_READY,
    TRANSITION_SCHEDULED,
    FADING,
    COMPLETING,
    COMPLETE,
    ABORTED,
}

/**
 * Pure transition state machine. Every event carries the transition id it
 * belongs to; events for an older transition are rejected as stale. Starting a
 * transition is idempotent while one is active and only one transition can be
 * active at a time.
 */
class CrossfadeStateMachine {

    var phase: CrossfadePhase = CrossfadePhase.IDLE
        private set

    /** Id of the most recently started transition (0 before the first one). */
    var transitionId: Long = 0L
        private set

    var abortReason: String? = null
        private set

    private var nextId: Long = 1L

    val isActive: Boolean
        get() = when (phase) {
            CrossfadePhase.PREPARING_NEXT,
            CrossfadePhase.NEXT_READY,
            CrossfadePhase.TRANSITION_SCHEDULED,
            CrossfadePhase.FADING,
            CrossfadePhase.COMPLETING,
            -> true
            else -> false
        }

    val isTerminal: Boolean
        get() = phase == CrossfadePhase.COMPLETE || phase == CrossfadePhase.ABORTED

    /** True while gain envelopes may be applied or armed for this transition. */
    val isFadingOrScheduled: Boolean
        get() = phase == CrossfadePhase.TRANSITION_SCHEDULED ||
            phase == CrossfadePhase.FADING ||
            phase == CrossfadePhase.COMPLETING

    /**
     * Starts a new transition and returns its unique id. Returns null while a
     * transition is active (idempotent: callers cannot start a second one);
     * terminal COMPLETE/ABORTED states are recycled into a fresh prepare.
     */
    fun beginPrepare(): Long? {
        if (isActive) return null
        val id = nextId
        nextId += 1L
        transitionId = id
        abortReason = null
        phase = CrossfadePhase.PREPARING_NEXT
        return id
    }

    fun markNextReady(id: Long): Boolean =
        advance(id, CrossfadePhase.PREPARING_NEXT, CrossfadePhase.NEXT_READY)

    fun markScheduled(id: Long): Boolean =
        advance(id, CrossfadePhase.NEXT_READY, CrossfadePhase.TRANSITION_SCHEDULED)

    /**
     * Moves a scheduled transition to FADING. Idempotent: repeating the call
     * for the transition that is already fading succeeds without effect.
     */
    fun startFade(id: Long): Boolean {
        if (id != transitionId || id == 0L) return false
        if (phase == CrossfadePhase.FADING) return true
        return advance(id, CrossfadePhase.TRANSITION_SCHEDULED, CrossfadePhase.FADING)
    }

    fun markCompleting(id: Long): Boolean =
        advance(id, CrossfadePhase.FADING, CrossfadePhase.COMPLETING)

    fun markComplete(id: Long): Boolean =
        advance(id, CrossfadePhase.COMPLETING, CrossfadePhase.COMPLETE)

    /**
     * Aborts the active transition. Returns true when the state changed. The
     * optional [id] lets stale asynchronous failure callbacks be ignored.
     */
    fun abort(reason: String, id: Long? = null): Boolean {
        if (!isActive) return false
        if (id != null && id != transitionId) return false
        abortReason = reason
        phase = CrossfadePhase.ABORTED
        return true
    }

    /** Returns a terminal COMPLETE/ABORTED machine to IDLE. */
    fun acknowledgeTerminal(): Boolean {
        if (!isTerminal) return false
        phase = CrossfadePhase.IDLE
        return true
    }

    private fun advance(id: Long, from: CrossfadePhase, to: CrossfadePhase): Boolean {
        if (id == 0L || id != transitionId) return false
        if (phase != from) return false
        phase = to
        return true
    }
}
