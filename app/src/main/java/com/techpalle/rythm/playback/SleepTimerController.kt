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

/**
 * The two options offered by the Sleep Timer sheet. Defaults preserve the
 * pre-sheet behaviour (fade in the last 12 seconds, pause at the deadline).
 */
data class SleepTimerOptions(
    val finishCurrentSong: Boolean = false,
    val fadeOut: Boolean = true,
)

/** Thin player surface the timer needs; faked in unit tests. */
interface SleepTimerPlayer {
    var volume: Float
    fun pause()
    val currentMediaId: String?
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
    private var targetMediaId: String? = null
    private var options = SleepTimerOptions()

    fun start(durationMs: Long, options: SleepTimerOptions = SleepTimerOptions()) {
        // Cancel first (restores the previous timer's volume), but capture
        // the volume to restore to before cancel stomps it.
        val volumeBefore = player.volume
        val hadActiveTimer = job != null || _state.value != SleepTimerState.Off
        val volumeToRestore = if (hadActiveTimer) originalVolume else volumeBefore
        cancel()
        originalVolume = volumeToRestore
        player.volume = originalVolume
        this.options = options
        deadlineMs = clock() + durationMs
        _state.value = SleepTimerState.Running(durationMs)
        job = scope.launch { tickLoop() }
    }

    fun startEndOfTrack() {
        cancel()
        options = options.copy(finishCurrentSong = true)
        targetMediaId = player.currentMediaId
        _state.value = SleepTimerState.EndOfTrack
    }

    fun cancel() {
        job?.cancel()
        job = null
        targetMediaId = null
        options = SleepTimerOptions()
        player.volume = originalVolume
        _state.value = SleepTimerState.Off
    }

    /**
     * The target track ended naturally (auto-advance, repeat loop, or queue
     * end). Pauses playback and clears the timer. Called by the playback
     * controller from Media3 transition events — Media3 1.11's public
     * `Player` API has no pause-at-end flag to delegate this to.
     */
    fun onEndOfTrackFired() {
        if (_state.value == SleepTimerState.EndOfTrack) {
            player.pause()
            targetMediaId = null
            options = SleepTimerOptions()
            _state.value = SleepTimerState.Off
        }
    }

    /** User skipped away manually: clear the timer without pausing the new track. */
    fun onTrackSkipped() {
        if (_state.value == SleepTimerState.EndOfTrack) {
            targetMediaId = null
            options = SleepTimerOptions()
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
            if (options.fadeOut && remaining <= FADE_WINDOW_MS) {
                player.volume = originalVolume * fadeFraction(remaining, FADE_WINDOW_MS)
            }
            delay(tickIntervalMs)
        }
    }

    private fun finish() {
        player.volume = originalVolume
        job = null
        if (options.finishCurrentSong) {
            // The sheet's "Finish the current song" option: wait for the
            // current track to end, then pause via onEndOfTrackFired().
            targetMediaId = player.currentMediaId
            _state.value = SleepTimerState.EndOfTrack
        } else {
            player.pause()
            _state.value = SleepTimerState.Off
        }
    }

    companion object {
        const val FADE_WINDOW_MS = 12_000L

        /** Linear fade factor over the last [windowMs] (1 before the window). */
        fun fadeFraction(remainingMs: Long, windowMs: Long = FADE_WINDOW_MS): Float =
            (remainingMs.toFloat() / windowMs).coerceIn(0f, 1f)
    }
}
