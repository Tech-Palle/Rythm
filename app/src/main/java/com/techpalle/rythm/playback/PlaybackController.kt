package com.techpalle.rythm.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.DefaultShuffleOrder
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.techpalle.rythm.domain.QueueLogic
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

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
    val queueSource: QueueSource = QueueSource.LIBRARY,
    val queue: List<QueueEntry> = emptyList(),
    /** Timeline indices in actual playback order (identity when shuffle is off). */
    val playbackOrder: List<Int> = emptyList(),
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
    private var queueSource: QueueSource = QueueSource.LIBRARY
    private var pendingRepeat: RepeatMode? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = publish()
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = publish()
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
                pendingRepeat?.let { mode ->
                    controller?.repeatMode = mode.toPlayerRepeatModeValue()
                    pendingRepeat = null
                }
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

    fun playQueue(
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        source: QueueSource = QueueSource.LIBRARY,
    ) {
        if (songs.isEmpty()) return
        val items = songs.map { it.toMediaItem() }
        playItems(items, songs, startIndex, shuffle, source)
    }

    /**
     * Shuffle All entry point: loads [songs] (the whole library) into the
     * queue in original order and starts playing at the first item of a fresh
     * shuffle order. MediaItem building happens on [Dispatchers.Default] so a
     * 10k-song library never blocks the main thread; the controller is handed
     * the finished list once.
     */
    fun shuffleAll(songs: List<Song>) {
        if (songs.isEmpty()) return
        scope.launch {
            val items = withContext(Dispatchers.Default) { songs.map { it.toMediaItem() } }
            playItems(items, songs, 0, shuffle = true, QueueSource.LIBRARY)
        }
    }

    private fun playItems(
        items: List<MediaItem>,
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        source: QueueSource,
    ) {
        if (items.isEmpty()) return
        songsById = songs.associateBy { it.id }
        queueSource = source
        val start = startIndex.coerceIn(items.indices)

        val play = {
            controller?.apply {
                setMediaItems(items, start, C.TIME_UNSET)
                if (shuffle) {
                    // Original order stays in the timeline; only playback
                    // traversal is shuffled, starting at the chosen song.
                    // Turning shuffle off therefore restores the order.
                    setShuffleOrder(
                        DefaultShuffleOrder(start, items.size, Random(System.nanoTime())),
                    )
                    shuffleModeEnabled = true
                } else {
                    shuffleModeEnabled = false
                }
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

    /** Jumps to the queue entry at timeline [index]. */
    fun jumpToQueueIndex(index: Int) {
        controller?.let { c ->
            if (index in 0 until c.mediaItemCount) c.seekTo(index, C.TIME_UNSET)
        }
        publish()
    }

    /** Removes the entry at [index]; removing the current entry advances playback. */
    fun removeQueueItem(index: Int) {
        controller?.let { c ->
            if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
        }
        publish()
    }

    /** Reorders within the queue. No-op while shuffle is on (order is the shuffle order's). */
    fun moveQueueItem(from: Int, to: Int) {
        controller?.let { c ->
            if (!c.shuffleModeEnabled &&
                from in 0 until c.mediaItemCount &&
                to in 0 until c.mediaItemCount &&
                from != to
            ) {
                c.moveMediaItem(from, to)
            }
        }
        publish()
    }

    fun togglePlayPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun skipNext() = controller?.seekToNextMediaItem()

    fun skipPrevious() = controller?.seekToPreviousMediaItem()

    fun toggleShuffle() {
        controller?.let { c ->
            val enabling = !c.shuffleModeEnabled
            if (enabling && c.mediaItemCount > 0) {
                // New shuffle order anchored at the current track so traversal
                // continues from here; earlier items remain reachable in order.
                c.setShuffleOrder(
                    DefaultShuffleOrder(
                        c.currentMediaItemIndex.coerceIn(0, c.mediaItemCount - 1),
                        c.mediaItemCount,
                        Random(System.nanoTime()),
                    ),
                )
            }
            c.shuffleModeEnabled = enabling
        }
    }

    /** Applies [mode] now, or on connect if the controller is not ready yet. */
    fun setRepeatMode(mode: RepeatMode) {
        val c = controller
        if (c != null) {
            c.repeatMode = mode.toPlayerRepeatModeValue()
            publish()
        } else {
            pendingRepeat = mode
        }
    }

    /** Cycles OFF -> ALL -> ONE -> OFF. Returns the new mode for persistence. */
    fun cycleRepeat(): RepeatMode {
        val current = controller?.repeatMode?.toRepeatMode() ?: pendingRepeat ?: _uiState.value.repeat
        val next = QueueLogic.nextRepeatMode(current)
        setRepeatMode(next)
        return next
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
            queueSource = queueSource,
            queue = queueEntries(c),
            playbackOrder = playbackOrderOf(c),
        )
    }

    private fun queueEntries(c: MediaController): List<QueueEntry> {
        val entries = ArrayList<QueueEntry>(c.mediaItemCount)
        for (i in 0 until c.mediaItemCount) {
            val item = c.getMediaItemAt(i)
            val song = songsById[item.mediaId.toLongOrNull()]
            entries += QueueEntry(
                uid = item.mediaMetadata.extras?.getString(QUEUE_UID_KEY) ?: "entry-$i",
                songId = item.mediaId.toLongOrNull() ?: song?.id ?: -1L,
                title = song?.title ?: item.mediaMetadata.title?.toString().orEmpty(),
                artist = song?.artist ?: item.mediaMetadata.artist?.toString().orEmpty(),
                durationMs = song?.durationMs ?: 0L,
                artworkUri = song?.artworkUri,
            )
        }
        return entries
    }

    /** Chains the timeline's shuffle order from its first index; identity when off. */
    private fun playbackOrderOf(c: MediaController): List<Int> {
        val count = c.mediaItemCount
        if (count == 0) return emptyList()
        val shuffleOrder = c.currentTimeline.getShuffleOrder()
        val order = ArrayList<Int>(count)
        val seen = HashSet<Int>()
        var index = shuffleOrder.getFirstIndex()
        while (index != C.INDEX_UNSET && seen.add(index)) {
            order += index
            index = shuffleOrder.getNextIndex(index)
        }
        for (i in 0 until count) {
            if (i !in seen) order += i
        }
        return order
    }

    private fun Int.toRepeatMode() = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }
}
