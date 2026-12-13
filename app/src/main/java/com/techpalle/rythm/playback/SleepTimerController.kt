package com.techpalle.rythm.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Sleep timer state exposed to the UI. */
sealed interface SleepTimerState {
    data object Off : SleepTimerState

    /** Counting down to a deadline; [remainingMs] decreases over time. */
    data class Running(val remainingMs: Long) : SleepTimerState

    /** Will pause at the end of the current track. */
    data object EndOfTrack : SleepTimerState
}

/** Thin player surface the timer needs; faked in unit tests. */
interface SleepTimerPlayer {
    var volume: Float
    fun pause()
    var pauseAtEndOfMediaItems: Boolean
}

/**
 * Sleep timer owned by the playback controller (not the UI): survives
 * rotation and UI recreation because it lives above the composables, but
 * is not restored after the process is killed. Deadlines use the injected
 * [clock] (elapsed realtime), never accumulated delays. The last 12 seconds
 * fade the volume to 0 before pausing; pausing restores the volume.
 * Starting a new timer replaces the old one; cancelling restores everything.
 */
class SleepTimerController(
    private val player: SleepTimerPlayer,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val tickIntervalMs: Long = 250L,
) {
    private val _state = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var job: Job? = null
    private var deadlineMs: Long = 0L
    private var originalVolume: Float = 1f

    fun start(durationMs: Long) {
        cancel()
        originalVolume = player.volume
        deadlineMs = clock() + durationMs
        _state.value = SleepTimerState.Running(durationMs)
        job = scope.launch { tickLoop() }
    }

    fun startEndOfTrack() {
        cancel()
        player.pauseAtEndOfMediaItems = true
        _state.value = SleepTimerState.EndOfTrack
    }

    fun cancel() {
        job?.cancel()
        job = null
        if (player.pauseAtEndOfMediaItems) player.pauseAtEndOfMediaItems = false
        player.volume = originalVolume
        _state.value = SleepTimerState.Off
    }

    /** Called by the playback controller when the player pauses at track end. */
    fun onEndOfTrackFired() {
        if (_state.value == SleepTimerState.EndOfTrack) {
            player.pauseAtEndOfMediaItems = false
            _state.value = SleepTimerState.Off
        }
    }

    private suspend fun tickLoop() {
        while (true) {
            val remaining = deadlineMs - clock()
            if (remaining <= 0L) {
                finish()
                return
            }
            _state.value = SleepTimerState.Running(remaining)
            if (remaining <= FADE_WINDOW_MS) {
                player.volume = originalVolume * fadeFraction(remaining, FADE_WINDOW_MS)
            }
            delay(tickIntervalMs)
        }
    }

    private fun finish() {
        player.pause()
        player.volume = originalVolume
        job = null
        _state.value = SleepTimerState.Off
    }

    companion object {
        const val FADE_WINDOW_MS = 12_000L

        /** Linear fade factor over the last [windowMs] (1 before the window). */
        fun fadeFraction(remainingMs: Long, windowMs: Long = FADE_WINDOW_MS): Float =
            (remainingMs.toFloat() / windowMs).coerceIn(0f, 1f)
    }
}
