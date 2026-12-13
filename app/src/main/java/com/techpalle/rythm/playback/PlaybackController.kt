package com.techpalle.rythm.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.techpalle.rythm.domain.QueueLogic
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val queueSize: Int = 0,
    val currentIndex: Int = -1,
    val isBuffering: Boolean = false,
)

/**
 * Async MediaController wrapper. The UI observes [uiState] and sends commands;
 * it never touches ExoPlayer directly.
 */
class PlaybackController(context: Context) {

    private val appContext = context.applicationContext
    private val token = SessionToken(
        appContext,
        ComponentName(appContext, PlaybackService::class.java),
    )
    private val future: ListenableFuture<MediaController> =
        MediaController.Builder(appContext, token).buildAsync()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    /**
     * Live playback position, separate from [uiState] so the 400 ms ticker
     * never recomposes state observers. Updated by [refreshPosition] while
     * playing, and immediately on pause/seek/track events via [publish].
     */
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private var controller: MediaController? = null
    private var songsById: Map<Long, Song> = emptyMap()
    private var pendingQueue: (() -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = publish()
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = publish()
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = publish()
        override fun onRepeatModeChanged(repeatMode: Int) = publish()
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) = publish()
    }

    init {
        future.addListener(
            {
                controller = runCatching { future.get() }.getOrNull()
                controller?.addListener(listener)
                pendingQueue?.invoke()
                pendingQueue = null
                publish()
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun release() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(future)
        controller = null
    }

    fun playQueue(songs: List<Song>, startIndex: Int, shuffle: Boolean, repeat: RepeatMode = RepeatMode.OFF) {
        songsById = songs.associateBy { it.id }
        val start = if (songs.isEmpty()) 0 else startIndex.coerceIn(songs.indices)
        val queue = QueueLogic.buildQueue(songs, start, shuffle)
        val items = queue.map { it.toMediaItem() }

        val play = {
            controller?.apply {
                setMediaItems(items, if (shuffle) 0 else start, C.TIME_UNSET)
                shuffleModeEnabled = shuffle
                this.repeatMode = repeat.toPlayerRepeatMode()
                prepare()
                play()
            }
            Unit
        }
        if (controller == null) pendingQueue = play else play()
    }

    /** Inserts [song] directly after the current item, leaving playback untouched. */
    fun playNext(song: Song) {
        val play = {
            controller?.let { c ->
                songsById = songsById + (song.id to song)
                if (c.mediaItemCount == 0) {
                    playQueue(listOf(song), 0, false)
                } else {
                    val index = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
                    c.addMediaItem(index, song.toMediaItem())
                }
            }
            Unit
        }
        if (controller == null) pendingQueue = play else play()
    }

    /** Removes deleted songs from the queue. Removing the current item advances to the next. */
    fun removeFromQueue(songIds: Set<Long>) {
        val act = {
            controller?.let { c ->
                val indices = (0 until c.mediaItemCount)
                    .filter { c.getMediaItemAt(it).mediaId.toLongOrNull() in songIds }
                    .sortedDescending()
                indices.forEach { c.removeMediaItem(it) }
                songsById = songsById - songIds
            }
            Unit
        }
        if (controller == null) pendingQueue = act else act()
    }

    fun togglePlayPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun skipNext() = controller?.seekToNextMediaItem()

    fun skipPrevious() = controller?.seekToPreviousMediaItem()

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let { c ->
            c.repeatMode = when (c.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        refreshPosition()
    }

    /** Reads the latest position into [positionMs]; called on a short tick while playing. */
    fun refreshPosition() {
        val c = controller ?: return
        _positionMs.value = c.currentPosition.coerceAtLeast(0)
    }

    /** Full state republish (listener events). */
    fun refresh() = publish()

    private fun publish() {
        val c = controller ?: return
        val song = c.currentMediaItem?.mediaId?.toLongOrNull()?.let(songsById::get)
        val duration = if (c.duration == C.TIME_UNSET) song?.durationMs ?: 0L else c.duration
        _positionMs.value = c.currentPosition.coerceAtLeast(0)
        _uiState.value = PlayerUiState(
            currentSong = song,
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = duration.coerceAtLeast(0),
            shuffle = c.shuffleModeEnabled,
            repeat = c.repeatMode.toRepeatMode(),
            queueSize = c.mediaItemCount,
            currentIndex = c.currentMediaItemIndex,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
        )
    }

    private fun RepeatMode.toPlayerRepeatMode() = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toRepeatMode() = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }
}
