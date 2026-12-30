package com.techpalle.rythm.playback

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.techpalle.rythm.domain.LibraryFilter
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.QueueFilterLogic
import com.techpalle.rythm.domain.QueueLogic
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    private val connection = CompletableDeferred<Boolean>()
    private var songsById: Map<Long, Song> = emptyMap()
    private var pendingQueue: (() -> Unit)? = null
    private var queueSource: QueueSource = QueueSource.LIBRARY
    private var pendingRepeat: RepeatMode? = null

    /** Queue as loaded, in original order; the timeline may hold a shuffled permutation of it. */
    private var queueSongs: List<Song> = emptyList()
    private var queueShuffled: Boolean = false
    private var libraryFilterSettings = LibraryFilterSettings(
        ignoreShortClipsSeconds = 0,
    )
    private var reconcilingQueue: Boolean = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val sleepTimerPlayer = object : SleepTimerPlayer {
        override var volume: Float
            get() = controller?.volume ?: 1f
            set(value) {
                controller?.volume = value
            }

        override fun pause() {
            controller?.pause()
        }

        override val currentMediaId: String?
            get() = controller?.currentMediaItem?.mediaId
    }

    /** Sleep timer owned here (above the UI); survives rotation, not process death. */
    val sleepTimer = SleepTimerController(
        player = sleepTimerPlayer,
        scope = scope,
        clock = { android.os.SystemClock.elapsedRealtime() },
    )

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                sleepTimer.onEndOfTrackFired()
            }
            publish()
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = publish()
        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                -> sleepTimer.onEndOfTrackFired()
                Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> sleepTimer.onTrackSkipped()
            }
            // Once an excluded track stops being current it is removed too, so
            // skip-previous / repeat cannot bring it back. Deferred to avoid
            // mutating the timeline inside the player callback.
            if (!reconcilingQueue) scope.launch { reconcileQueueWithFilter() }
            publish()
        }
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
                Log.d(TAG, "controller connected=${controller != null} pendingQueue=${pendingQueue != null} pendingRepeat=$pendingRepeat")
                controller?.addListener(listener)
                pendingRepeat?.let { mode ->
                    controller?.repeatMode = mode.toPlayerRepeatModeValue()
                    pendingRepeat = null
                }
                pendingQueue?.invoke()
                pendingQueue = null
                reconcileQueueWithFilter()
                publish()
                connection.complete(controller != null)
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    /** Suspends until the MediaController is connected (or [timeoutMs] elapses). */
    suspend fun awaitConnected(timeoutMs: Long = 5_000L): Boolean =
        withTimeoutOrNull(timeoutMs) { connection.await() } ?: false

    /** True when the service player already holds a queue (e.g. playback survived task swipe). */
    fun hasActiveQueue(): Boolean = (controller?.mediaItemCount ?: 0) > 0

    /** True when the existing queue is already playing or has play intent. */
    fun isPlaybackActive(): Boolean {
        val c = controller ?: return false
        return c.isPlaying || c.playWhenReady
    }

    /** Starts/resumes the existing queue (used when reopening on a paused session). */
    fun play() {
        controller?.play()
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
        // Enforce the shared filter here too, in case the caller held a list
        // captured just before the filter changed. The selected song is kept
        // when it survives; otherwise playback starts at the first allowed song.
        val selectedId = songs[startIndex.coerceIn(songs.indices)].id
        val allowed = LibraryFilter.filter(songs, libraryFilterSettings)
        if (allowed.isEmpty()) return
        val resolvedStart = allowed.indexOfFirst { it.id == selectedId }.let { if (it >= 0) it else 0 }
        val ordered = if (shuffle) QueueLogic.buildQueue(allowed, resolvedStart, shuffle = true) else allowed
        val items = ordered.map { it.toMediaItem() }
        playItems(items, allowed, if (shuffle) 0 else resolvedStart, shuffle, source)
    }

    /**
     * Shuffle All entry point: loads [songs] (the whole library) into the
     * queue in original order and starts playing at the first item of a fresh
     * shuffle order. MediaItem building happens on [Dispatchers.Default] so a
     * 10k-song library never blocks the main thread; the controller is handed
     * the finished list once.
     */
    fun shuffleAll(songs: List<Song>) {
        val allowed = LibraryFilter.filter(songs, libraryFilterSettings)
        if (allowed.isEmpty()) return
        scope.launch {
            val items = withContext(Dispatchers.Default) {
                QueueLogic.buildQueue(allowed, 0, shuffle = true).map { it.toMediaItem() }
            }
            playItems(items, allowed, 0, shuffle = true, QueueSource.LIBRARY)
        }
    }

    private fun playItems(
        items: List<MediaItem>,
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        source: QueueSource,
        startPositionMs: Long = C.TIME_UNSET,
    ) {
        if (items.isEmpty()) return
        songsById = songs.associateBy { it.id }
        queueSource = source
        queueSongs = songs
        queueShuffled = shuffle
        val start = startIndex.coerceIn(items.indices)

        val play = {
            controller?.apply {
                setMediaItems(items, start, startPositionMs)
                // Playback order is managed by the timeline order itself
                // (Media3 1.11 exposes no public shuffle-order API), so the
                // player's own shuffle mode stays off.
                shuffleModeEnabled = false
                prepare()
                play()
            }
            Unit
        }
        if (controller == null) pendingQueue = play else play()
    }

    /**
     * Applies the shared library filter to the live queue. Excluded upcoming
     * entries are removed immediately; an excluded currently playing track is
     * kept until it finishes, then removed on the next transition so playback
     * continues with valid tracks.
     */
    fun applyLibraryFilter(settings: LibraryFilterSettings) {
        val normalized = settings.normalized()
        if (normalized == libraryFilterSettings) return
        libraryFilterSettings = normalized
        reconcileQueueWithFilter()
    }

    private fun reconcileQueueWithFilter() {
        val c = controller ?: return
        if (reconcilingQueue) return
        val count = c.mediaItemCount
        val currentIndex = c.currentMediaItemIndex
        val currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
        val includedFlags = (0 until count).map { index ->
            val id = c.getMediaItemAt(index).mediaId.toLongOrNull()
            val song = id?.let(songsById::get)
            song == null || LibraryFilter.isIncluded(song, libraryFilterSettings)
        }
        val indices = QueueFilterLogic.indicesToRemove(includedFlags, currentIndex)
        val retainedQueueSongs = QueueFilterLogic.filterQueueSongs(
            queueSongs = queueSongs,
            settings = libraryFilterSettings,
            currentSongId = currentId,
        )
        if (indices.isEmpty() && retainedQueueSongs == queueSongs) return
        Log.d(TAG, "reconcileQueueWithFilter removing=$indices currentIndex=$currentIndex")
        reconcilingQueue = true
        try {
            indices.sortedDescending().forEach { c.removeMediaItem(it) }
            queueSongs = retainedQueueSongs
        } finally {
            reconcilingQueue = false
        }
    }

    /** Inserts [song] directly after the current item, leaving playback untouched. */
    fun playNext(song: Song) {
        if (!LibraryFilter.isIncluded(song, libraryFilterSettings)) return
        val play = {
            controller?.let { c ->
                songsById = songsById + (song.id to song)
                if (c.mediaItemCount == 0) {
                    playQueue(listOf(song), 0, false)
                } else {
                    val currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
                    val originalIndex = queueSongs.indexOfFirst { it.id == currentId }
                    queueSongs = queueSongs.toMutableList().apply {
                        add(if (originalIndex >= 0) originalIndex + 1 else size, song)
                    }
                    val index = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
                    c.addMediaItem(index, song.toMediaItem())
                }
            }
            Unit
        }
        if (controller == null) pendingQueue = play else play()
    }

    /**
     * Appends [song] to the END of the current playback order. With shuffle on the Media3
     * timeline already holds the shuffled order, so adding at mediaItemCount keeps it last in
     * playback order. Duplicates are allowed; an empty queue starts playback like Play.
     */
    fun addToQueue(song: Song) {
        if (!LibraryFilter.isIncluded(song, libraryFilterSettings)) return
        val play = {
            controller?.let { c ->
                songsById = songsById + (song.id to song)
                if (c.mediaItemCount == 0) {
                    playQueue(listOf(song), 0, false)
                } else {
                    queueSongs = queueSongs + song
                    c.addMediaItem(c.mediaItemCount, song.toMediaItem())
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
                queueSongs = queueSongs.filter { it.id !in songIds }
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
            if (!queueShuffled &&
                from in 0 until c.mediaItemCount &&
                to in 0 until c.mediaItemCount &&
                from != to
            ) {
                c.moveMediaItem(from, to)
            }
        }
        publish()
    }

    /**
     * Restores a previously saved queue/track/position. Missing/filtered songs
     * are skipped. [play] = true starts playback; false restores the song paused
     * at the saved position. Must be called after the controller is connected;
     * returns false when nothing playable remains or the player already holds a
     * queue (so an existing session is never overwritten).
     */
    fun restoreSnapshot(
        snapshot: com.techpalle.rythm.domain.PlaybackSnapshot,
        availableSongs: List<Song>,
        play: Boolean,
    ): Boolean {
        if (!snapshot.isResumable()) return false
        val c = controller
        if (c == null) {
            Log.d(TAG, "restoreSnapshot skipped: controller not connected")
            return false
        }
        if (c.mediaItemCount > 0) {
            Log.d(TAG, "restoreSnapshot skipped: player already has queue count=${c.mediaItemCount}")
            return false
        }
        val byId = availableSongs.associateBy { it.id }
        val byMediaStoreId = availableSongs.groupBy { it.mediaStoreId }
        // New snapshots carry internal song ids; v1.0.0 snapshots carry MediaStore
        // ids. Resolve the advertised kind first, then fall back to the other so a
        // half-migrated state still restores the right track.
        fun resolve(id: Long): Song? = if (snapshot.internalIds) {
            byId[id] ?: byMediaStoreId[id]?.singleOrNull()
        } else {
            byMediaStoreId[id]?.singleOrNull() ?: byId[id]
        }
        val currentRawId = snapshot.queueIds.getOrNull(snapshot.currentIndex.coerceIn(0, snapshot.queueIds.lastIndex))
        val currentId = currentRawId?.let(::resolve)?.id
        val filtered = LibraryFilter.filter(
            snapshot.queueIds.mapNotNull(::resolve),
            libraryFilterSettings,
        )
        if (filtered.isEmpty()) {
            Log.d(TAG, "restoreSnapshot skipped: no available/filtered songs remain")
            return false
        }
        val startIndex = when {
            currentId != null -> filtered.indexOfFirst { it.id == currentId }.let { if (it >= 0) it else 0 }
            else -> snapshot.currentIndex.coerceIn(0, filtered.lastIndex)
        }
        val position = if (filtered.getOrNull(startIndex)?.id == currentId) snapshot.positionMs.coerceAtLeast(0L) else C.TIME_UNSET
        val items = filtered.map { it.toMediaItem() }
        songsById = filtered.associateBy { it.id }
        queueSource = QueueSource.LIBRARY
        queueSongs = filtered
        queueShuffled = false
        val repeat = snapshot.repeatMode()
        Log.d(TAG, "restoreSnapshot ids=${snapshot.queueIds} index=${snapshot.currentIndex} pos=${snapshot.positionMs} -> restored=${filtered.map { it.id }} start=$startIndex position=$position play=$play")
        c.repeatMode = repeat.toPlayerRepeatModeValue()
        c.setMediaItems(items, startIndex, position)
        c.shuffleModeEnabled = false
        c.prepare()
        if (play) c.play() else c.pause()
        Log.d(TAG, "restoreSnapshot commands sent count=${c.mediaItemCount} index=${c.currentMediaItemIndex} playWhenReady=${c.playWhenReady}")
        publish()
        return true
    }

    fun togglePlayPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun skipNext() {
        val c = controller ?: return
        c.seekToNextMediaItem()
        if (!c.playWhenReady) c.play()
    }

    fun skipPrevious() {
        val c = controller ?: return
        c.seekToPreviousMediaItem()
        if (!c.playWhenReady) c.play()
    }

    /**
     * Toggles shuffle by rebuilding the timeline: shuffled permutation with
     * the current song first when enabling, original order at the current
     * song when disabling. Position within the track is preserved.
     */
    fun toggleShuffle() {
        val c = controller ?: return
        if (queueSongs.isEmpty() || c.mediaItemCount == 0) return
        val currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
        val currentPosition = c.currentPosition.coerceAtLeast(0)
        val originalIndex = queueSongs.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        if (queueShuffled) {
            val items = queueSongs.map { it.toMediaItem() }
            playItems(
                items, queueSongs, originalIndex,
                shuffle = false, queueSource, startPositionMs = currentPosition,
            )
        } else {
            val ordered = QueueLogic.buildQueue(queueSongs, originalIndex, shuffle = true)
            val items = ordered.map { it.toMediaItem() }
            playItems(
                items, queueSongs, 0,
                shuffle = true, queueSource, startPositionMs = currentPosition,
            )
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
        val playingUi = c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_BUFFERING)
        _uiState.value = PlayerUiState(
            currentSong = song,
            isPlaying = playingUi,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = duration.coerceAtLeast(0),
            shuffle = queueShuffled,
            repeat = c.repeatMode.toRepeatMode(),
            queueSize = c.mediaItemCount,
            currentIndex = c.currentMediaItemIndex,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            queueSource = queueSource,
            queue = queueEntries(c),
            // The timeline itself is in playback order (shuffle is baked into
            // it), so the traversal order is the identity mapping.
            playbackOrder = List(c.mediaItemCount) { it },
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

    private fun Int.toRepeatMode() = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    private companion object {
        const val TAG = "RythmController"
    }
}
