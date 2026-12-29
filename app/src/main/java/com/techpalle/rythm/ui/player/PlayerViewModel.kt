package com.techpalle.rythm.ui.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.LibraryFilterRepository
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.PlaybackController
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.playback.SleepTimerOptions
import com.techpalle.rythm.playback.SleepTimerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PlayerEvent {
    data class PlayQueue(
        val songs: List<Song>,
        val startIndex: Int,
        val shuffle: Boolean = false,
        val source: QueueSource = QueueSource.LIBRARY,
    ) : PlayerEvent

    data class ShuffleAll(val songs: List<Song>) : PlayerEvent

    data class PlayNext(val song: Song) : PlayerEvent
    data class AddToQueue(val song: Song) : PlayerEvent
    data class SongsDeleted(val songIds: Set<Long>) : PlayerEvent
    data object TogglePlayPause : PlayerEvent
    data object Next : PlayerEvent
    data object Previous : PlayerEvent
    data object ToggleShuffle : PlayerEvent
    data object CycleRepeat : PlayerEvent
    data class SeekTo(val positionMs: Long) : PlayerEvent
    data class JumpToQueue(val index: Int) : PlayerEvent
    data class RemoveQueueItem(val index: Int) : PlayerEvent
    data class MoveQueueItem(val from: Int, val to: Int) : PlayerEvent
    data class StartSleepTimer(
        val durationMs: Long,
        val options: SleepTimerOptions = SleepTimerOptions(),
    ) : PlayerEvent
    data object StartSleepEndOfTrack : PlayerEvent
    data object CancelSleepTimer : PlayerEvent
    data class SetPlayerSkin(val name: String) : PlayerEvent
}

class PlayerViewModel(
    private val controller: PlaybackController,
    private val sortPreferences: SortPreferences,
    private val libraryFilter: LibraryFilterRepository,
) : ViewModel() {

    val uiState: kotlinx.coroutines.flow.StateFlow<PlayerUiState> = controller.uiState

    val playerSkinName: kotlinx.coroutines.flow.StateFlow<String> = sortPreferences.observePlayerSkin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "FULL_BLEED")

    private val positionCollectors = MutableStateFlow(0)

    val sleepTimerState: kotlinx.coroutines.flow.StateFlow<SleepTimerState> =
        controller.sleepTimer.state

    /** Live position for progress UI; ticks only while playing and collected. */
    val positionMs: kotlinx.coroutines.flow.Flow<Long> = controller.positionMs
        .onStart { positionCollectors.update { it + 1 } }
        .onCompletion { positionCollectors.update { it - 1 } }

    init {
        // Restore the persisted repeat mode once; the controller stays the
        // source of truth afterwards (DataStore only seeds the start value).
        viewModelScope.launch {
            controller.setRepeatMode(sortPreferences.observeRepeatMode().first())
        }

        // Keep the live queue aligned with the same shared filter as every
        // library screen. The currently playing excluded track may finish.
        // Collect persisted settings directly so the placeholder FilteredLibrary
        // default is never applied to an existing queue.
        viewModelScope.launch {
            libraryFilter.settings
                .distinctUntilChanged()
                .collect { settings -> controller.applyLibraryFilter(settings) }
        }

        var tickerJob: Job? = null
        viewModelScope.launch {
            combine(
                uiState.map { it.isPlaying }.distinctUntilChanged(),
                positionCollectors,
            ) { playing, collectors -> playing && collectors > 0 }
                .collect { active ->
                    tickerJob?.cancel()
                    if (active) {
                        tickerJob = launch {
                            while (true) {
                                delay(POSITION_TICK_MS)
                                controller.refreshPosition()
                            }
                        }
                    }
                }
        }
    }

    private var appOpenRestoreHandled = false

    /**
     * Fresh-launch restore, called once the library is loaded and permission is
     * granted (only for a fresh launch, not rotation/background return).
     *
     * The last song/position is always restored so nothing is lost whether the
     * toggle is on or off; only [PlaybackSettings.resumeOnAppOpen] decides
     * whether playback starts automatically. If the service still holds the
     * queue from a swiped-away session, that session is kept: a playing queue
     * continues untouched and a paused one is resumed only when the toggle is on.
     */
    fun maybeRestoreOnAppOpen(availableSongs: List<Song>) {
        if (appOpenRestoreHandled) {
            Log.d("RythmRestore", "maybeRestoreOnAppOpen skipped: already handled for this launch")
            return
        }
        appOpenRestoreHandled = true
        viewModelScope.launch {
            val settings = sortPreferences.observePlaybackSettings().first()
            val snapshot = sortPreferences.observePlaybackSnapshot().first()
            Log.d(
                "RythmRestore",
                "maybeRestoreOnAppOpen resumeOnAppOpen=${settings.resumeOnAppOpen} " +
                    "available=${availableSongs.size} snapshot=$snapshot resumable=${snapshot.isResumable()}",
            )
            val connected = controller.awaitConnected()
            Log.d("RythmRestore", "controller connected=$connected")
            if (!connected) return@launch
            if (controller.hasActiveQueue()) {
                val active = controller.isPlaybackActive()
                Log.d(
                    "RythmRestore",
                    "existing queue in service active=$active resumeOnAppOpen=${settings.resumeOnAppOpen}",
                )
                if (settings.resumeOnAppOpen && !active) {
                    Log.d("RythmRestore", "resuming existing paused queue on fresh launch")
                    controller.play()
                }
                return@launch
            }
            if (!snapshot.isResumable()) {
                Log.d("RythmRestore", "nothing to restore")
                return@launch
            }
            val restored = controller.restoreSnapshot(
                snapshot = snapshot,
                availableSongs = availableSongs,
                play = settings.resumeOnAppOpen,
            )
            Log.d("RythmRestore", "restoreSnapshot returned $restored play=${settings.resumeOnAppOpen}")
        }
    }

    fun onEvent(event: PlayerEvent) {
        when (event) {
            is PlayerEvent.PlayQueue -> controller.playQueue(
                event.songs,
                event.startIndex,
                event.shuffle,
                event.source,
            )
            is PlayerEvent.ShuffleAll -> controller.shuffleAll(event.songs)
            is PlayerEvent.PlayNext -> controller.playNext(event.song)
            is PlayerEvent.AddToQueue -> controller.addToQueue(event.song)
            is PlayerEvent.SongsDeleted -> controller.removeFromQueue(event.songIds)
            PlayerEvent.TogglePlayPause -> controller.togglePlayPause()
            PlayerEvent.Next -> controller.skipNext()
            PlayerEvent.Previous -> controller.skipPrevious()
            PlayerEvent.ToggleShuffle -> controller.toggleShuffle()
            PlayerEvent.CycleRepeat -> {
                val mode = controller.cycleRepeat()
                viewModelScope.launch { sortPreferences.saveRepeatMode(mode) }
            }
            is PlayerEvent.SeekTo -> controller.seekTo(event.positionMs)
            is PlayerEvent.JumpToQueue -> controller.jumpToQueueIndex(event.index)
            is PlayerEvent.RemoveQueueItem -> controller.removeQueueItem(event.index)
            is PlayerEvent.MoveQueueItem -> controller.moveQueueItem(event.from, event.to)
            is PlayerEvent.StartSleepTimer -> controller.sleepTimer.start(event.durationMs, event.options)
            PlayerEvent.StartSleepEndOfTrack -> controller.sleepTimer.startEndOfTrack()
            PlayerEvent.CancelSleepTimer -> controller.sleepTimer.cancel()
            is PlayerEvent.SetPlayerSkin -> viewModelScope.launch { sortPreferences.savePlayerSkin(event.name) }
        }
    }
}

private const val POSITION_TICK_MS = 400L
