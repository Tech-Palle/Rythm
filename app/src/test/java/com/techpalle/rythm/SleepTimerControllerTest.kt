package com.techpalle.rythm

import com.techpalle.rythm.playback.SleepTimerController
import com.techpalle.rythm.playback.SleepTimerOptions
import com.techpalle.rythm.playback.SleepTimerPlayer
import com.techpalle.rythm.playback.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTimerPlayer : SleepTimerPlayer {
    override var volume: Float = 1f
    var paused: Boolean = false
    override var currentMediaId: String? = "song-1"

    override fun pause() {
        paused = true
    }
}

class SleepTimerControllerTest {

    private suspend fun awaitTrue(timeoutMs: Long = 3000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition() && System.currentTimeMillis() - start < timeoutMs) {
            delay(10)
        }
        assertTrue("condition not met within ${timeoutMs}ms", condition())
    }

    private fun controller(
        player: FakeTimerPlayer,
        clock: () -> Long,
    ) = SleepTimerController(
        player = player,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        clock = clock,
        tickIntervalMs = 10L,
    )

    @Test
    fun `fade fraction is linear over the last 12 seconds`() {
        assertEquals(1f, SleepTimerController.fadeFraction(20_000), 0.001f)
        assertEquals(1f, SleepTimerController.fadeFraction(12_000), 0.001f)
        assertEquals(0.5f, SleepTimerController.fadeFraction(6_000), 0.001f)
        assertEquals(0f, SleepTimerController.fadeFraction(0), 0.001f)
        assertEquals(0f, SleepTimerController.fadeFraction(-500), 0.001f)
    }

    @Test
    fun `preset timer pauses at the deadline and restores volume`() = runBlocking {
        var now = 0L
        val player = FakeTimerPlayer()
        val timer = controller(player) { now }

        timer.start(1_000)
        assertTrue(timer.state.value is SleepTimerState.Running)
        now = 1_001
        awaitTrue { player.paused && timer.state.value == SleepTimerState.Off }
        assertEquals(1f, player.volume, 0.001f)
    }

    @Test
    fun `volume fades in the last 12 seconds and cancel restores it`() = runBlocking {
        var now = 0L
        val player = FakeTimerPlayer().apply { volume = 0.8f }
        val timer = controller(player) { now }

        timer.start(60_000)
        now = 54_000 // 6 s remaining -> half volume
        awaitTrue { player.volume < 0.79f }
        assertEquals(0.4f, player.volume, 0.05f)

        timer.cancel()
        assertEquals(0.8f, player.volume, 0.001f)
        assertEquals(SleepTimerState.Off, timer.state.value)
        assertFalse(player.paused)
    }

    @Test
    fun `end of track pauses and clears when the track ends`() {
        val player = FakeTimerPlayer()
        val timer = controller(player) { 0L }

        timer.startEndOfTrack()
        assertEquals(SleepTimerState.EndOfTrack, timer.state.value)
        assertFalse(player.paused)

        timer.onEndOfTrackFired()
        assertTrue(player.paused)
        assertEquals(SleepTimerState.Off, timer.state.value)
    }

    @Test
    fun `manual skip clears end of track without pausing`() {
        val player = FakeTimerPlayer()
        val timer = controller(player) { 0L }

        timer.startEndOfTrack()
        timer.onTrackSkipped()
        assertFalse(player.paused)
        assertEquals(SleepTimerState.Off, timer.state.value)
    }

    @Test
    fun `starting a new timer replaces the old one`() = runBlocking {
        var now = 0L
        val player = FakeTimerPlayer().apply { volume = 0.8f }
        val timer = controller(player) { now }

        timer.start(60_000)
        now = 55_000 // inside fade window
        awaitTrue { player.volume < 0.79f }

        timer.start(60_000) // replaces: volume restored, new deadline from now
        assertEquals(0.8f, player.volume, 0.001f)
        val running = timer.state.value
        assertTrue(running is SleepTimerState.Running)
        assertEquals(60_000L, (running as SleepTimerState.Running).remainingMs)

        now = 55_000 + 60_001
        awaitTrue { player.paused && timer.state.value == SleepTimerState.Off }
    }

    @Test
    fun `cancel clears end-of-track mode`() {
        val player = FakeTimerPlayer()
        val timer = controller(player) { 0L }

        timer.startEndOfTrack()
        timer.cancel()
        assertFalse(player.paused)
        assertEquals(SleepTimerState.Off, timer.state.value)
    }

    @Test
    fun `finish current song waits for the track to end instead of pausing`() = runBlocking {
        var now = 0L
        val player = FakeTimerPlayer()
        val timer = controller(player) { now }

        timer.start(
            1_000,
            SleepTimerOptions(finishCurrentSong = true, fadeOut = false),
        )
        now = 1_001
        awaitTrue { timer.state.value == SleepTimerState.EndOfTrack }
        assertFalse(player.paused)

        timer.onEndOfTrackFired()
        assertTrue(player.paused)
        assertEquals(SleepTimerState.Off, timer.state.value)
    }

    @Test
    fun `fade out switch off keeps the volume constant`() = runBlocking {
        var now = 0L
        val player = FakeTimerPlayer().apply { volume = 0.8f }
        val timer = controller(player) { now }

        timer.start(
            60_000,
            SleepTimerOptions(finishCurrentSong = false, fadeOut = false),
        )
        now = 54_000 // inside the fade window, but fading is switched off
        awaitTrue { (timer.state.value as? SleepTimerState.Running)?.remainingMs != 60_000L }

        assertEquals(0.8f, player.volume, 0.001f)
        now = 54_001 + 6_000
        awaitTrue { player.paused }
    }
}
