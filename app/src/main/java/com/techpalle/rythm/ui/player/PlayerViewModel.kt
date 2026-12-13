package com.techpalle.rythm.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.PlaybackController
import com.techpalle.rythm.playback.PlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface PlayerEvent {
    data class PlayQueue(
        val songs: List<Song>,
        val startIndex: Int,
        val shuffle: Boolean = false,
        val repeat: RepeatMode = RepeatMode.OFF,
    ) : PlayerEvent

    data class PlayNext(val song: Song) : PlayerEvent
    data class SongsDeleted(val songIds: Set<Long>) : PlayerEvent
    data object TogglePlayPause : PlayerEvent
    data object Next : PlayerEvent
    data object Previous : PlayerEvent
    data object ToggleShuffle : PlayerEvent
    data object CycleRepeat : PlayerEvent
    data class SeekTo(val positionMs: Long) : PlayerEvent
}

class PlayerViewModel(
    private val controller: PlaybackController,
) : ViewModel() {

    val uiState: kotlinx.coroutines.flow.StateFlow<PlayerUiState> = controller.uiState

    init {
        viewModelScope.launch {
            while (true) {
                delay(500)
                controller.refresh()
            }
        }
    }

    fun onEvent(event: PlayerEvent) {
        when (event) {
            is PlayerEvent.PlayQueue -> controller.playQueue(
                event.songs,
                event.startIndex,
                event.shuffle,
                event.repeat,
            )
            is PlayerEvent.PlayNext -> controller.playNext(event.song)
            is PlayerEvent.SongsDeleted -> controller.removeFromQueue(event.songIds)
            PlayerEvent.TogglePlayPause -> controller.togglePlayPause()
            PlayerEvent.Next -> controller.skipNext()
            PlayerEvent.Previous -> controller.skipPrevious()
            PlayerEvent.ToggleShuffle -> controller.toggleShuffle()
            PlayerEvent.CycleRepeat -> controller.cycleRepeat()
            is PlayerEvent.SeekTo -> controller.seekTo(event.positionMs)
        }
    }
}
