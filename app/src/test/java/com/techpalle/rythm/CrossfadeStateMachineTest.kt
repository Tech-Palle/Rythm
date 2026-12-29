package com.techpalle.rythm

import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.CrossfadePhase
import com.techpalle.rythm.domain.CrossfadeStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossfadeStateMachineTest {

    @Test
    fun `full transition lifecycle moves through every phase with a unique id`() {
        val machine = CrossfadeStateMachine()
        assertEquals(CrossfadePhase.IDLE, machine.phase)
        assertFalse(machine.isActive)

        val id = machine.beginPrepare()
        assertNotNull(id)
        assertEquals(1L, id)
        assertEquals(CrossfadePhase.PREPARING_NEXT, machine.phase)
        assertTrue(machine.isActive)

        assertTrue(machine.markNextReady(id!!))
        assertEquals(CrossfadePhase.NEXT_READY, machine.phase)
        assertTrue(machine.markScheduled(id))
        assertEquals(CrossfadePhase.TRANSITION_SCHEDULED, machine.phase)
        assertTrue(machine.isFadingOrScheduled)
        assertTrue(machine.startFade(id))
        assertEquals(CrossfadePhase.FADING, machine.phase)
        assertTrue(machine.markCompleting(id))
        assertEquals(CrossfadePhase.COMPLETING, machine.phase)
        assertTrue(machine.markComplete(id))
        assertEquals(CrossfadePhase.COMPLETE, machine.phase)
        assertTrue(machine.isTerminal)
        assertFalse(machine.isActive)

        assertTrue(machine.acknowledgeTerminal())
        assertEquals(CrossfadePhase.IDLE, machine.phase)

        val second = machine.beginPrepare()
        assertEquals(2L, second)
    }

    @Test
    fun `only one transition can be active and starting again is idempotent`() {
        val machine = CrossfadeStateMachine()
        val id = machine.beginPrepare()!!
        assertNull(machine.beginPrepare())
        assertTrue(machine.markNextReady(id))
        assertNull(machine.beginPrepare())
        assertTrue(machine.markScheduled(id))
        assertNull(machine.beginPrepare())
        assertTrue(machine.startFade(id))
        assertNull(machine.beginPrepare())
        assertTrue(machine.markCompleting(id))
        assertNull(machine.beginPrepare())
        assertTrue(machine.markComplete(id))
        assertEquals(CrossfadePhase.COMPLETE, machine.phase)
    }

    @Test
    fun `startFade is idempotent for the same id and rejects stale ids`() {
        val machine = CrossfadeStateMachine()
        val id = machine.beginPrepare()!!
        assertTrue(machine.markNextReady(id))
        assertTrue(machine.markScheduled(id))
        assertTrue(machine.startFade(id))
        assertTrue(machine.startFade(id))
        assertTrue(machine.startFade(id))
        assertEquals(CrossfadePhase.FADING, machine.phase)
        assertFalse(machine.startFade(id + 1))
        assertFalse(machine.markScheduled(id))
        assertTrue(machine.markCompleting(id))
        assertFalse(machine.markCompleting(id))
        assertTrue(machine.markComplete(id))
        assertFalse(machine.startFade(id))
    }

    @Test
    fun `out of order phase events are rejected`() {
        val machine = CrossfadeStateMachine()
        assertFalse(machine.markNextReady(1L))
        assertFalse(machine.markScheduled(1L))
        assertFalse(machine.startFade(1L))
        assertFalse(machine.markComplete(1L))
        assertFalse(machine.acknowledgeTerminal())

        val id = machine.beginPrepare()!!
        assertFalse(machine.markScheduled(id))
        assertFalse(machine.startFade(id))
        assertFalse(machine.markCompleting(id))
        assertFalse(machine.markComplete(id))
        assertTrue(machine.markNextReady(id))
        assertFalse(machine.markNextReady(id))
        assertFalse(machine.startFade(id))
    }

    @Test
    fun `abort records reason and stale callbacks from older transitions are ignored`() {
        val machine = CrossfadeStateMachine()
        val first = machine.beginPrepare()!!
        assertTrue(machine.abort("incoming load failed", first))
        assertEquals(CrossfadePhase.ABORTED, machine.phase)
        assertEquals("incoming load failed", machine.abortReason)
        assertTrue(machine.isTerminal)
        assertFalse(machine.abort("second abort"))
        assertTrue(machine.acknowledgeTerminal())
        assertEquals(CrossfadePhase.IDLE, machine.phase)

        val second = machine.beginPrepare()!!
        assertEquals(2L, second)
        assertNull(machine.abortReason)
        // Every late callback for the aborted first transition is stale.
        assertFalse(machine.markNextReady(first))
        assertFalse(machine.markScheduled(first))
        assertFalse(machine.startFade(first))
        assertFalse(machine.markComplete(first))
        assertFalse(machine.abort("stale abort", first))
        assertEquals(CrossfadePhase.PREPARING_NEXT, machine.phase)
        assertEquals(second, machine.transitionId)

        // A stale error callback carrying the old id cannot abort the new one.
        assertFalse(machine.abort("late incoming error", first))
        assertTrue(machine.isActive)
    }

    @Test
    fun `abort is rejected when nothing is active`() {
        val machine = CrossfadeStateMachine()
        assertFalse(machine.abort("nothing"))
        assertEquals(CrossfadePhase.IDLE, machine.phase)
        val id = machine.beginPrepare()!!
        assertTrue(machine.markNextReady(id))
        assertTrue(machine.abort("user seek"))
        assertEquals("user seek", machine.abortReason)
        // Terminal abort recycles into a new transition id.
        assertEquals(2L, machine.beginPrepare())
    }

    @Test
    fun `planner and state machine support late fade and graceful fallback`() {
        val machine = CrossfadeStateMachine()
        val id = machine.beginPrepare()!!
        assertTrue(machine.markNextReady(id))
        // Plenty remaining: scheduled plan is valid and completes.
        val normal = CrossfadeLogic.planDualFade(10_000L, 180_000L, 180_000L, 4_000L)
        assertNotNull(normal)
        assertTrue(machine.markScheduled(id))
        assertTrue(machine.startFade(id))
        assertTrue(machine.markCompleting(id))
        assertTrue(machine.markComplete(id))
        machine.acknowledgeTerminal()

        // Late fade: planner shortens it, then abort restores the outgoing deck.
        val lateId = machine.beginPrepare()!!
        assertTrue(machine.markNextReady(lateId))
        val late = CrossfadeLogic.planDualFade(56_000L, 60_000L, 180_000L, 6_000L)
        assertNotNull(late)
        assertEquals(2_900L, late!!.fadeDurationMs)
        assertTrue(machine.markScheduled(lateId))
        assertTrue(machine.startFade(lateId))
        assertTrue(machine.abort("incoming buffering"))
        assertEquals(CrossfadePhase.ABORTED, machine.phase)

        // No feasible plan: controller aborts before scheduling and leaves the
        // outgoing track to Media3's native transition.
        machine.acknowledgeTerminal()
        val fallbackId = machine.beginPrepare()!!
        assertTrue(machine.markNextReady(fallbackId))
        assertNull(CrossfadeLogic.planDualFade(59_700L, 60_000L, 180_000L, 2_000L))
        assertTrue(machine.abort("no feasible dual fade plan"))
        assertEquals(CrossfadePhase.ABORTED, machine.phase)
    }
}
