@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.PositionAnchor
import com.techpalle.rythm.domain.RepeatMode
import kotlin.math.abs

/**
 * Owns the transition audio effects layered on top of the main (MediaSession)
 * player:
 *
 *  - **Gapless** (crossfade Off, gapless On): the main ExoPlayer playlist
 *    advances natively with encoder delay/padding trim. This controller never
 *    touches volume, position or the timeline at the boundary.
 *  - **Crossfade** (crossfade above Off, overrides gapless): shortly before
 *    the current track ends, the muted outgoing tail is preloaded and aligned
 *    with the main player by nudging its speed. The moment the two positions
 *    match, the tail takes over the outgoing audio at full volume and the main
 *    player moves on to the incoming track. Both tracks then use a single
 *    equal-power S-curve (outgoing to silence, incoming from silence). A
 *    short overlap handoff at matched position avoids the repeat/skip that
 *    caused the audible glitch at the boundary. When no aligned tail can take
 *    over, the main player fades its own tail out and the next track fades in
 *    quickly after the natural boundary: no hard cut.
 *  - **Gap** (crossfade Off, gapless Off): Media3 pauses at the end of each
 *    item and the next one starts after [CrossfadeLogic.GAP_MS], so the gap
 *    is silence between tracks and never cuts the start of the next song.
 *
 * All state changes happen on the main thread. Base volume changes from the
 * sleep timer are tracked so envelopes never overwrite them.
 */
@OptIn(UnstableApi::class)
class CrossfadeController(
    private val mainPlayer: ExoPlayer,
    private val fadePlayer: ExoPlayer,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val tickMs: Long = 25L,
    private val idlePollMs: Long = 250L,
    private val ownAdvanceGraceMs: Long = 1_500L,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private enum class Stage { IDLE, PREPARED, ALIGNING, FADING, THROUGH, THROUGH_IN }

    private var fadeMs = 0L
    private var gapless = true

    private var stage = Stage.IDLE

    // Current song and planned transition
    private var mediaId: String? = null
    private var mediaIndex = -1
    private var trackDurationMs = 0L
    private var fadeStartMs = 0L
    private var latestHandoffMs = 0L
    private var targetIndex = -1
    private var targetMediaId: String? = null
    private var repeatOne = false
    private var failedMediaId: String? = null

    // Preloaded outgoing tail
    private var tailPrepared = false
    private var tailReady = false
    private var tailPlayingForAlign = false
    private var preparedMediaId: String? = null
    private var preparedIndex = -1
    private var preparedStartMs = -1L

    // Own handoff seek tracking
    private var ownAdvancePending = false
    private var ownDiscontinuitySeen = false
    private var ownTransitionSeen = false
    private var ownAdvanceAtMs = 0L
    private var ownTargetIndex = -1
    private var ownTargetMediaId: String? = null
    private var incomingMediaId: String? = null

    // Fade clocks (wall clock; the incoming clock runs only while the session plays)
    private var outClockMs = 1L
    private var outBeganAtMs = 0L
    private var inClockMs = 1L
    private var inElapsedMs = 0L
    private var inRunningSinceMs: Long? = null
    private var fadeFrameCount = 0

    private var throughStartPosMs = 0L
    private var throughEndPosMs = 0L

    // Gap between tracks (gapless off and crossfade off)
    private var gapArmed = false
    private var gapWaiting = false

    private var monitorScheduled = false
    private var alignScheduled = false
    private var fadeScheduled = false

    private val mainAnchor = PositionAnchor()
    private val tailAnchor = PositionAnchor()

    private var baseVolume = 1f
    private val selfAppliedVolumes = ArrayDeque<Float>()

    private val gapResume = Runnable {
        if (!gapWaiting) return@Runnable
        gapWaiting = false
        val gapMode = fadeMs <= 0L && !gapless
        val canContinue = gapMode && hasNextTransition() &&
            mainPlayer.playbackState != Player.STATE_IDLE &&
            mainPlayer.playbackState != Player.STATE_ENDED &&
            !mainPlayer.playWhenReady
        Log.d(
            TAG,
            "gapEnd continue=$canContinue index=${mainPlayer.currentMediaItemIndex} " +
                "state=${mainPlayer.playbackState}",
        )
        if (canContinue) mainPlayer.play()
    }

    private val monitorTick = Runnable { monitorScheduled = false; monitorStep() }
    private val alignTick = Runnable { alignScheduled = false; alignStep() }
    private val fadeTick = Runnable { fadeScheduled = false; fadeStep() }

    private val tailListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (tailPrepared && playbackState == Player.STATE_READY) {
                tailReady = true
                Log.d(TAG, "tailReady id=$preparedMediaId index=$preparedIndex start=$preparedStartMs")
            }
            if (playbackState == Player.STATE_ENDED) {
                when (stage) {
                    Stage.ALIGNING -> startThrough("tail ended while aligning")
                    Stage.FADING -> {
                        Log.d(TAG, "tail ended during fade")
                        releaseTail()
                    }
                    else -> Unit
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val id = preparedMediaId ?: mediaId
            Log.d(TAG, "tail error code=${error.errorCodeName} id=$id stage=$stage")
            if (id != null) failedMediaId = id
            when (stage) {
                Stage.ALIGNING -> startThrough("tail error")
                Stage.FADING -> releaseTail()
                else -> {
                    releaseTail()
                    scheduleMonitor(tickMs)
                }
            }
        }
    }

    init {
        fadePlayer.addListener(tailListener)
    }

    // ---- Settings --------------------------------------------------------

    fun setGapless(enabled: Boolean) {
        if (gapless == enabled) {
            updateGapPolicy()
            return
        }
        Log.d(TAG, "setGapless $enabled")
        gapless = enabled
        if (enabled) cancelGapWait(resume = true)
        updateGapPolicy()
    }

    fun setFadeSeconds(seconds: Float) {
        val nextMs = (seconds * 1000f).toLong().coerceAtLeast(0L)
        if (nextMs == fadeMs) {
            updateGapPolicy()
            return
        }
        Log.d(TAG, "setFadeSeconds $seconds (was ${fadeMs}ms)")
        fadeMs = nextMs
        failedMediaId = null
        cancelTransition("fade setting changed")
        if (fadeMs > 0L) cancelGapWait(resume = true)
        updateGapPolicy()
        if (fadeMs > 0L && mainPlayer.isPlaying && mainPlayer.playWhenReady) scheduleMonitor(0)
    }

    // ---- Engine callbacks ------------------------------------------------

    fun onPlaybackChanged(isPlaying: Boolean) {
        Log.d(TAG, "onPlaybackChanged isPlaying=$isPlaying stage=$stage")
        when (stage) {
            Stage.ALIGNING -> {
                if (isPlaying) {
                    if (!tailPlayingForAlign) {
                        fadePlayer.playbackParameters = PlaybackParameters(mainPlayer.playbackParameters.speed)
                        fadePlayer.play()
                        tailPlayingForAlign = true
                    }
                    scheduleAlign(0)
                } else {
                    if (tailPlayingForAlign) {
                        runCatching { fadePlayer.pause() }
                        tailPlayingForAlign = false
                    }
                    stopAlign()
                }
            }
            Stage.FADING -> {
                if (isPlaying) {
                    startIncomingClockIfNeeded()
                    scheduleFade(0)
                } else {
                    stopIncomingClock()
                    scheduleFade(tickMs)
                }
            }
            Stage.THROUGH, Stage.THROUGH_IN -> if (isPlaying) scheduleFade(0)
            Stage.IDLE -> if (isPlaying && fadeMs > 0L) scheduleMonitor(0)
            Stage.PREPARED -> if (isPlaying) scheduleMonitor(0)
        }
    }

    fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        Log.d(
            TAG,
            "onPlayWhenReadyChanged playWhenReady=$playWhenReady reason=$reason " +
                "stage=$stage gapWaiting=$gapWaiting",
        )
        if (!playWhenReady) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                val shouldGap = CrossfadeLogic.gapPauseAtEnd(
                    gaplessActive = gapless,
                    fadeMs = fadeMs,
                    hasNext = hasNextTransition(),
                    repeatOne = mainPlayer.repeatMode == Player.REPEAT_MODE_ONE,
                )
                if (stage == Stage.IDLE && shouldGap) {
                    startGapWait()
                } else if (hasNextTransition() &&
                    mainPlayer.playbackState != Player.STATE_ENDED &&
                    mainPlayer.playbackState != Player.STATE_IDLE
                ) {
                    // Paused at an item end with no gap required (repeat-one or a race): keep going.
                    handler.post {
                        if (!mainPlayer.playWhenReady &&
                            mainPlayer.playbackState != Player.STATE_ENDED &&
                            mainPlayer.playbackState != Player.STATE_IDLE
                        ) {
                            mainPlayer.play()
                        }
                    }
                }
                return
            }
            cancelGapWait(resume = false)
            cancelTransition("playWhenReady=false reason=$reason")
        } else {
            cancelGapWait(resume = false)
            if ((stage == Stage.IDLE || stage == Stage.PREPARED) && fadeMs > 0L && mainPlayer.isPlaying) {
                scheduleMonitor(0)
            }
        }
    }

    fun onVolumeChanged(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        val idx = selfAppliedVolumes.indexOfFirst { abs(it - v) <= 0.0001f }
        if (idx >= 0) {
            repeat(idx + 1) { selfAppliedVolumes.removeFirst() }
            return
        }
        if (selfAppliedVolumes.isNotEmpty()) selfAppliedVolumes.clear()
        Log.d(TAG, "external volume=$v (was $baseVolume, stage=$stage)")
        baseVolume = v
        if (stage == Stage.THROUGH || stage == Stage.THROUGH_IN) {
            handler.post { scheduleFade(0) }
        }
    }

    /**
     * Engine callback for position discontinuities. Returns true when the
     * discontinuity was caused by this controller's own crossfade handoff.
     */
    fun onDiscontinuity(reason: Int, oldIndex: Int, newIndex: Int): Boolean {
        if (stage == Stage.FADING) {
            if (consumeOwnDiscontinuity(reason, newIndex)) {
                Log.d(TAG, "own handoff discontinuity reason=$reason old=$oldIndex new=$newIndex")
                return true
            }
            endTransition("discontinuity reason=$reason old=$oldIndex new=$newIndex")
            return false
        }
        if (stage != Stage.IDLE) {
            endTransition("discontinuity reason=$reason old=$oldIndex new=$newIndex")
            return false
        }
        if (gapWaiting && reason == Player.DISCONTINUITY_REASON_SEEK) {
            cancelGapWait(resume = false)
        }
        if (tailPrepared || preparedMediaId != null) releaseTail()
        updateGapPolicy()
        scheduleMonitor(0)
        return false
    }

    fun onMediaItemTransition(reason: Int) {
        val index = mainPlayer.currentMediaItemIndex
        val id = mainPlayer.currentMediaItem?.mediaId
        Log.d(
            TAG,
            "onMediaItemTransition reason=$reason index=$index id=$id stage=$stage " +
                "gapWaiting=$gapWaiting",
        )
        if (gapWaiting) cancelGapWait(resume = false)
        when (stage) {
            Stage.FADING -> {
                if (consumeOwnTransition(reason, index)) {
                    incomingMediaId = id
                    return
                }
                endTransition("transition reason=$reason index=$index")
            }
            Stage.THROUGH -> {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                ) {
                    startQuickFadeIn()
                } else {
                    endTransition("transition during fade-out reason=$reason")
                }
            }
            Stage.THROUGH_IN, Stage.ALIGNING, Stage.PREPARED -> {
                endTransition("transition reason=$reason index=$index")
            }
            Stage.IDLE -> {
                if (tailPrepared || preparedMediaId != null) releaseTail()
                updateGapPolicy()
                if (fadeMs > 0L) scheduleMonitor(0)
            }
        }
    }

    fun onTimelineChanged(reason: Int) {
        if (stage == Stage.ALIGNING && reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
            endTransition("playlist changed while aligning")
            return
        }
        if (stage == Stage.FADING || stage == Stage.THROUGH || stage == Stage.THROUGH_IN) {
            if (mainPlayer.mediaItemCount == 0) {
                endTransition("queue emptied")
                return
            }
            if (stage == Stage.FADING && incomingMediaId != null &&
                mainPlayer.currentMediaItem?.mediaId != incomingMediaId
            ) {
                endTransition("current item changed during fade")
            }
            return
        }
        if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) return
        if (stage == Stage.PREPARED) {
            val item = mainPlayer.currentMediaItem
            val index = mainPlayer.currentMediaItemIndex
            if (item == null || item.mediaId != preparedMediaId || index != preparedIndex) {
                endTransition("playlist changed while preparing")
            }
        }
        if (mainPlayer.mediaItemCount == 0) cancelGapWait(resume = false)
        updateGapPolicy()
        if (fadeMs > 0L) scheduleMonitor(0)
    }

    fun onRepeatModeChanged() {
        Log.d(TAG, "onRepeatModeChanged mode=${mainPlayer.repeatMode} stage=$stage")
        updateGapPolicy()
        if (stage == Stage.IDLE || stage == Stage.PREPARED) scheduleMonitor(0)
    }

    fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_IDLE -> {
                cancelGapWait(resume = false)
                if (stage != Stage.IDLE) endTransition("player idle")
            }
            Player.STATE_ENDED -> {
                cancelGapWait(resume = false)
                if (stage != Stage.IDLE) endTransition("playback ended")
                updateGapPolicy()
            }
            Player.STATE_READY -> {
                if ((stage == Stage.IDLE || stage == Stage.PREPARED) &&
                    fadeMs > 0L && mainPlayer.playWhenReady
                ) {
                    scheduleMonitor(0)
                }
            }
        }
    }

    fun release() {
        stopMonitor()
        stopAlign()
        stopFade()
        handler.removeCallbacks(gapResume)
        gapWaiting = false
        runCatching { mainPlayer.pauseAtEndOfMediaItems = false }
        releaseTail()
        fadePlayer.removeListener(tailListener)
        handler.removeCallbacksAndMessages(null)
    }

    // ---- Monitor (schedules preload, alignment and gap policy) -----------

    private fun scheduleMonitor(delayMs: Long = 0L) {
        if (monitorScheduled || fadeMs <= 0L) return
        if (stage != Stage.IDLE && stage != Stage.PREPARED) return
        if (!mainPlayer.playWhenReady) return
        monitorScheduled = true
        handler.postDelayed(monitorTick, delayMs.coerceAtLeast(8L))
    }

    private fun stopMonitor() {
        monitorScheduled = false
        handler.removeCallbacks(monitorTick)
    }

    private fun nextTargetIndex(): Int {
        val repeat = when (mainPlayer.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        return CrossfadeLogic.nextTransitionIndex(
            currentIndex = mainPlayer.currentMediaItemIndex,
            itemCount = mainPlayer.mediaItemCount,
            repeatMode = repeat,
        )
    }

    private fun hasNextTransition(): Boolean = nextTargetIndex() >= 0

    private fun monitorStep() {
        if (fadeMs <= 0L || (stage != Stage.IDLE && stage != Stage.PREPARED)) return
        if (!mainPlayer.playWhenReady) return
        if (!mainPlayer.isPlaying) {
            scheduleMonitor(tickMs)
            return
        }
        val item = mainPlayer.currentMediaItem
        val index = mainPlayer.currentMediaItemIndex
        val duration = mainPlayer.duration
        val position = mainPlayer.currentPosition
        val target = nextTargetIndex()
        if (item == null || target < 0 || duration == C.TIME_UNSET || duration <= 0L ||
            !CrossfadeLogic.canStartFade(duration, fadeMs, hasNext = true, playWhenReady = true)
        ) {
            if (tailPrepared || preparedMediaId != null) releaseTail()
            if (stage == Stage.PREPARED) stage = Stage.IDLE
            scheduleMonitor(idlePollMs)
            return
        }
        if (mediaId != item.mediaId || mediaIndex != index) {
            if (stage != Stage.IDLE) releaseTail()
            stage = Stage.IDLE
            mediaId = item.mediaId
            mediaIndex = index
            failedMediaId = null
        }
        trackDurationMs = duration
        fadeStartMs = CrossfadeLogic.fadeStartPositionMs(duration, fadeMs)
        latestHandoffMs = CrossfadeLogic.latestHandoffPositionMs(duration, fadeMs)
        targetIndex = target
        targetMediaId = mainPlayer.getMediaItemAt(target).mediaId
        repeatOne = mainPlayer.repeatMode == Player.REPEAT_MODE_ONE
        if (position >= fadeStartMs) {
            startThrough("fade window reached without an aligned tail")
            return
        }
        val alignStart = CrossfadeLogic.alignStartPositionMs(fadeStartMs)
        val prepareStart = CrossfadeLogic.prepareStartPositionMs(alignStart)
        if (preparedMediaId != item.mediaId || preparedIndex != index) {
            if (failedMediaId != item.mediaId && position >= prepareStart) {
                prepareTail(item, index, CrossfadeLogic.tailStartPositionMs(alignStart, position))
            }
        }
        if (stage == Stage.PREPARED && tailReady && position >= alignStart) {
            beginAlign()
            return
        }
        val delay = when {
            position >= alignStart -> tickMs
            position >= prepareStart -> minOf(idlePollMs, alignStart - position).coerceAtLeast(8L)
            else -> minOf(idlePollMs, prepareStart - position).coerceAtLeast(8L)
        }
        scheduleMonitor(delay)
    }

    // ---- Outgoing tail preload and alignment ------------------------------

    private fun prepareTail(item: MediaItem, index: Int, startMs: Long) {
        Log.d(TAG, "prepareTail id=${item.mediaId} index=$index start=$startMs")
        releaseTail()
        preparedMediaId = item.mediaId
        preparedIndex = index
        preparedStartMs = startMs
        runCatching {
            fadePlayer.setMediaItem(item, startMs)
            fadePlayer.volume = 0f
            fadePlayer.playbackParameters = PlaybackParameters(mainPlayer.playbackParameters.speed)
            fadePlayer.prepare()
            tailPrepared = true
            tailReady = false
            tailPlayingForAlign = false
            stage = Stage.PREPARED
        }.onFailure {
            Log.d(TAG, "prepareTail failed: ${it.message}")
            failedMediaId = item.mediaId
            releaseTail()
            stage = Stage.IDLE
        }
    }

    private fun beginAlign() {
        val item = mainPlayer.currentMediaItem ?: return
        if (stage != Stage.PREPARED || !tailReady || !mainPlayer.playWhenReady) return
        stopMonitor()
        stage = Stage.ALIGNING
        mediaId = item.mediaId
        mediaIndex = mainPlayer.currentMediaItemIndex
        trackDurationMs = mainPlayer.duration
        fadeStartMs = CrossfadeLogic.fadeStartPositionMs(trackDurationMs, fadeMs)
        latestHandoffMs = CrossfadeLogic.latestHandoffPositionMs(trackDurationMs, fadeMs)
        repeatOne = mainPlayer.repeatMode == Player.REPEAT_MODE_ONE
        targetIndex = nextTargetIndex()
        targetMediaId = if (targetIndex in 0 until mainPlayer.mediaItemCount) {
            mainPlayer.getMediaItemAt(targetIndex).mediaId
        } else {
            null
        }
        val speed = mainPlayer.playbackParameters.speed
        val now = clock()
        mainAnchor.reset()
        tailAnchor.reset()
        mainAnchor.estimate(mainPlayer.currentPosition, now, speed)
        tailAnchor.estimate(fadePlayer.currentPosition, now, speed)
        fadePlayer.volume = 0f
        fadePlayer.playbackParameters = PlaybackParameters(speed)
        fadePlayer.play()
        tailPlayingForAlign = true
        Log.d(
            TAG,
            "beginAlign id=${item.mediaId} mainPos=${mainPlayer.currentPosition} " +
                "tailPos=${fadePlayer.currentPosition} fadeStart=$fadeStartMs latest=$latestHandoffMs",
        )
        scheduleAlign(0)
    }

    private fun scheduleAlign(delayMs: Long = tickMs) {
        if (alignScheduled || stage != Stage.ALIGNING) return
        alignScheduled = true
        handler.postDelayed(alignTick, delayMs.coerceAtLeast(1L))
    }

    private fun stopAlign() {
        alignScheduled = false
        handler.removeCallbacks(alignTick)
    }

    private fun alignStep() {
        if (stage != Stage.ALIGNING) return
        if (!mainPlayer.playWhenReady) {
            endTransition("align playWhenReady=false")
            return
        }
        if (fadePlayer.playbackState == Player.STATE_ENDED) {
            startThrough("tail ended while aligning")
            return
        }
        val item = mainPlayer.currentMediaItem
        if (item == null || item.mediaId != mediaId || mainPlayer.currentMediaItemIndex != mediaIndex) {
            endTransition("song changed while aligning")
            return
        }
        val now = clock()
        val speed = mainPlayer.playbackParameters.speed
        val mainPos = mainAnchor.estimate(mainPlayer.currentPosition, now, speed)
        val tailSpeed = fadePlayer.playbackParameters.speed
        val tailPos = tailAnchor.estimate(fadePlayer.currentPosition, now, tailSpeed)
        if (!mainPlayer.isPlaying) {
            if (tailPlayingForAlign) {
                runCatching { fadePlayer.pause() }
                tailPlayingForAlign = false
            }
            stopAlign()
            return
        }
        if (!tailPlayingForAlign) {
            fadePlayer.playbackParameters = PlaybackParameters(speed)
            fadePlayer.play()
            tailPlayingForAlign = true
        }
        if (trackDurationMs <= mainPos) {
            startThrough("song ended while aligning")
            return
        }
        val delta = tailPos - mainPos
        val earliest = CrossfadeLogic.earliestHandoffPositionMs(fadeStartMs, fadeMs)
        if (CrossfadeLogic.isAligned(delta) && mainPos >= earliest) {
            handOff(mainPos, delta)
            return
        }
        if (mainPos >= latestHandoffMs) {
            if (CrossfadeLogic.isAligned(delta, CrossfadeLogic.LATE_ALIGN_TOLERANCE_MS)) {
                handOff(mainPos, delta)
            } else {
                startThrough("tail could not align in time")
            }
            return
        }
        val nudged = CrossfadeLogic.nudgedSpeed(speed, delta)
        if (abs(fadePlayer.playbackParameters.speed - nudged) > 0.001f) {
            fadePlayer.playbackParameters = PlaybackParameters(nudged)
        }
        scheduleAlign(tickMs)
    }

    /**
     * The tail is level with the session player, so the song changes hands
     * without a repeat or a skip: the tail keeps the outgoing song at full
     * volume while the session player goes muted to the next item.
     */
    private fun handOff(mainPosMs: Long, deltaMs: Long) {
        if (stage != Stage.ALIGNING) return
        val speed = mainPlayer.playbackParameters.speed
        val remainingAudioMs = ((trackDurationMs - mainPosMs) / speed).toLong().coerceAtLeast(1L)
        outClockMs = remainingAudioMs.coerceAtMost(fadeMs).coerceAtLeast(1L)
        inClockMs = fadeMs.coerceAtLeast(1L)
        val now = clock()
        baseVolume = mainPlayer.volume.coerceIn(0f, 1f)
        selfAppliedVolumes.clear()
        cancelGapWait(resume = false)
        stopMonitor()
        stopAlign()
        stopFade()
        fadePlayer.playbackParameters = PlaybackParameters(speed)
        fadePlayer.volume = baseVolume
        tailPlayingForAlign = true
        applyMainVolume(0f)
        ownAdvancePending = true
        ownDiscontinuitySeen = false
        ownTransitionSeen = false
        ownAdvanceAtMs = now
        ownTargetIndex = targetIndex
        ownTargetMediaId = targetMediaId
        incomingMediaId = targetMediaId
        val target = targetIndex
        val loop = repeatOne || mainPlayer.repeatMode == Player.REPEAT_MODE_ONE
        stage = Stage.FADING
        outBeganAtMs = now
        inElapsedMs = 0L
        inRunningSinceMs = if (mainPlayer.isPlaying) now else null
        fadeFrameCount = 0
        Log.d(
            TAG,
            "handOff id=$mediaId delta=$deltaMs mainPos=$mainPosMs outClock=$outClockMs " +
                "inClock=$inClockMs target=$target loop=$loop baseVol=$baseVolume",
        )
        runCatching {
            if (loop) {
                mainPlayer.seekTo(mainPlayer.currentMediaItemIndex, 0L)
            } else {
                mainPlayer.seekTo(target, 0L)
            }
            mainPlayer.play()
        }.onFailure {
            Log.d(TAG, "handOff seek failed: ${it.message}")
            endTransition("handoff failed")
            return
        }
        scheduleFade(0)
    }

    // ---- Fade envelope ---------------------------------------------------

    private fun scheduleFade(delayMs: Long = tickMs) {
        if (fadeScheduled) return
        if (stage != Stage.FADING && stage != Stage.THROUGH && stage != Stage.THROUGH_IN) return
        fadeScheduled = true
        handler.postDelayed(fadeTick, delayMs.coerceAtLeast(1L))
    }

    private fun stopFade() {
        fadeScheduled = false
        handler.removeCallbacks(fadeTick)
    }

    private fun startIncomingClockIfNeeded() {
        if (inRunningSinceMs == null) inRunningSinceMs = clock()
    }

    private fun stopIncomingClock() {
        val since = inRunningSinceMs ?: return
        inElapsedMs += (clock() - since).coerceAtLeast(0L)
        inRunningSinceMs = null
    }

    private fun incomingElapsedMs(nowMs: Long): Long =
        inElapsedMs + (inRunningSinceMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L)

    private fun fadeStep() {
        val now = clock()
        when (stage) {
            Stage.FADING -> {
                val outProgress = CrossfadeLogic.normalizedProgress(now - outBeganAtMs, outClockMs)
                val inProgress = CrossfadeLogic.normalizedProgress(incomingElapsedMs(now), inClockMs)
                if (tailPrepared) {
                    if (outProgress >= 1f || fadePlayer.playbackState == Player.STATE_ENDED) {
                        Log.d(TAG, "tail done outProgress=$outProgress inProgress=$inProgress")
                        applyTailVolume(0f)
                        releaseTail()
                    } else {
                        applyTailVolume(baseVolume * CrossfadeLogic.outgoingVolume(outProgress))
                    }
                }
                applyMainVolume(baseVolume * CrossfadeLogic.incomingVolume(inProgress))
                if (fadeFrameCount % 20 == 0) {
                    Log.d(
                        TAG,
                        "fade out=$outProgress in=$inProgress mainVol=${mainPlayer.volume} " +
                            "tailVol=${fadePlayer.volume} mainPos=${mainPlayer.currentPosition} " +
                            "tailPos=${fadePlayer.currentPosition}",
                    )
                }
                fadeFrameCount++
                if (!tailPrepared && inProgress >= 1f) {
                    endTransition("fade complete")
                } else {
                    scheduleFade(tickMs)
                }
            }
            Stage.THROUGH -> {
                if (mainPlayer.playbackState == Player.STATE_ENDED) {
                    endTransition("queue ended during fade-out")
                    return
                }
                val progress = CrossfadeLogic.positionProgress(
                    mainPlayer.currentPosition,
                    throughStartPosMs,
                    throughEndPosMs,
                )
                applyMainVolume(baseVolume * CrossfadeLogic.outgoingVolume(progress))
                scheduleFade(tickMs)
            }
            Stage.THROUGH_IN -> {
                val progress = CrossfadeLogic.normalizedProgress(incomingElapsedMs(now), inClockMs)
                applyMainVolume(baseVolume * CrossfadeLogic.incomingVolume(progress))
                if (progress >= 1f) {
                    endTransition("fade-in complete")
                } else {
                    scheduleFade(tickMs)
                }
            }
            else -> Unit
        }
    }

    /**
     * No aligned tail could carry the song, so the session player fades its
     * own tail out until the natural boundary. The next song then fades in
     * over [CrossfadeLogic.QUICK_FADE_IN_MS] when the boundary fires.
     */
    private fun startThrough(reason: String) {
        if (stage == Stage.FADING || stage == Stage.THROUGH_IN) return
        val pos = mainPlayer.currentPosition
        val duration = mainPlayer.duration
        val item = mainPlayer.currentMediaItem
        if (item == null || !mainPlayer.playWhenReady ||
            duration == C.TIME_UNSET || duration <= pos + 150L
        ) {
            Log.d(TAG, "fadeThrough skipped: $reason pos=$pos duration=$duration")
            stopMonitor()
            stopAlign()
            stopFade()
            releaseTail()
            clearOwnAdvance()
            stage = Stage.IDLE
            return
        }
        stopMonitor()
        stopAlign()
        stopFade()
        releaseTail()
        clearOwnAdvance()
        baseVolume = mainPlayer.volume.coerceIn(0f, 1f)
        selfAppliedVolumes.clear()
        throughStartPosMs = pos
        throughEndPosMs = duration
        inClockMs = CrossfadeLogic.QUICK_FADE_IN_MS
        inElapsedMs = 0L
        inRunningSinceMs = null
        stage = Stage.THROUGH
        Log.d(TAG, "fadeThrough reason=$reason pos=$pos duration=$duration")
        scheduleFade(0)
    }

    private fun startQuickFadeIn() {
        stopFade()
        // Keep baseVolume (mainPlayer.volume is currently 0 from the fade-out).
        // The outgoing volume is already at zero; start the incoming silent.
        applyMainVolume(0f)
        inClockMs = CrossfadeLogic.QUICK_FADE_IN_MS
        inElapsedMs = 0L
        inRunningSinceMs = clock()
        stage = Stage.THROUGH_IN
        Log.d(TAG, "quickFadeIn id=${mainPlayer.currentMediaItem?.mediaId}")
        scheduleFade(0)
    }

    // ---- Common cleanup --------------------------------------------------

    private fun cancelTransition(reason: String) {
        if (stage == Stage.IDLE) {
            clearOwnAdvance()
            updateGapPolicy()
            return
        }
        endTransition(reason)
    }

    private fun endTransition(reason: String) {
        Log.d(
            TAG,
            "endTransition reason=$reason stage=$stage mainPos=${mainPlayer.currentPosition} " +
                "baseVol=$baseVolume",
        )
        stopMonitor()
        stopAlign()
        stopFade()
        releaseTail()
        clearOwnAdvance()
        stage = Stage.IDLE
        incomingMediaId = null
        applyMainVolume(baseVolume)
        updateGapPolicy()
        if (fadeMs > 0L && mainPlayer.isPlaying && mainPlayer.playWhenReady) scheduleMonitor(0)
    }

    private fun releaseTail() {
        stopAlign()
        val hadTail = tailPrepared || preparedMediaId != null ||
            fadePlayer.mediaItemCount > 0 || fadePlayer.playbackState != Player.STATE_IDLE
        tailPrepared = false
        tailReady = false
        tailPlayingForAlign = false
        preparedMediaId = null
        preparedIndex = -1
        preparedStartMs = -1L
        if (!hadTail) return
        runCatching {
            fadePlayer.volume = 0f
            fadePlayer.playbackParameters = PlaybackParameters(1f)
            fadePlayer.pause()
            fadePlayer.stop()
            fadePlayer.clearMediaItems()
        }.onFailure {
            Log.d(TAG, "releaseTail failed: ${it.message}")
        }
    }

    // ---- Own handoff signal tracking -------------------------------------

    private fun clearOwnAdvance() {
        ownAdvancePending = false
        ownDiscontinuitySeen = false
        ownTransitionSeen = false
    }

    private fun consumeOwnDiscontinuity(reason: Int, newIndex: Int): Boolean {
        if (!ownAdvancePending && !ownTransitionSeen) return false
        val now = clock()
        if (now - ownAdvanceAtMs > ownAdvanceGraceMs) {
            clearOwnAdvance()
            return false
        }
        val reasonOk = reason == Player.DISCONTINUITY_REASON_SEEK ||
            reason == Player.DISCONTINUITY_REASON_SKIP ||
            reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
        val indexOk = newIndex == ownTargetIndex ||
            (ownTargetMediaId != null && mainPlayer.currentMediaItem?.mediaId == ownTargetMediaId)
        if (!reasonOk || !indexOk) return false
        if (ownAdvancePending) {
            ownAdvancePending = false
            ownDiscontinuitySeen = true
            ownAdvanceAtMs = now
            return true
        }
        if (ownTransitionSeen) {
            ownTransitionSeen = false
            ownAdvanceAtMs = now
            return true
        }
        return false
    }

    private fun consumeOwnTransition(reason: Int, index: Int): Boolean {
        if (!ownAdvancePending && !ownDiscontinuitySeen) return false
        val now = clock()
        if (now - ownAdvanceAtMs > ownAdvanceGraceMs) {
            clearOwnAdvance()
            return false
        }
        val reasonOk = reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
        val indexOk = index == ownTargetIndex ||
            (ownTargetMediaId != null && mainPlayer.currentMediaItem?.mediaId == ownTargetMediaId)
        if (!reasonOk || !indexOk) return false
        if (ownAdvancePending) {
            ownAdvancePending = false
            ownTransitionSeen = true
            ownAdvanceAtMs = now
            return true
        }
        if (ownDiscontinuitySeen) {
            ownDiscontinuitySeen = false
            ownAdvanceAtMs = now
            return true
        }
        return false
    }

    // ---- Gap between tracks (crossfade Off, gapless Off) -----------------

    private fun updateGapPolicy() {
        val shouldArm = CrossfadeLogic.gapPauseAtEnd(
            gaplessActive = gapless,
            fadeMs = fadeMs,
            hasNext = hasNextTransition(),
            repeatOne = mainPlayer.repeatMode == Player.REPEAT_MODE_ONE,
        )
        if (gapArmed != shouldArm) {
            gapArmed = shouldArm
            runCatching { mainPlayer.pauseAtEndOfMediaItems = shouldArm }
            Log.d(TAG, "gapPolicy armed=$shouldArm gapMode=${fadeMs <= 0L && !gapless}")
        }
        if (gapWaiting && !shouldArm) {
            cancelGapWait(resume = hasNextTransition())
        }
    }

    private fun startGapWait() {
        if (gapWaiting) return
        gapWaiting = true
        handler.removeCallbacks(gapResume)
        Log.d(TAG, "gapStart ms=${CrossfadeLogic.GAP_MS} index=${mainPlayer.currentMediaItemIndex}")
        handler.postDelayed(gapResume, CrossfadeLogic.GAP_MS)
    }

    private fun cancelGapWait(resume: Boolean) {
        if (!gapWaiting) return
        gapWaiting = false
        handler.removeCallbacks(gapResume)
        Log.d(TAG, "gapCancel resume=$resume")
        if (resume &&
            !mainPlayer.playWhenReady &&
            mainPlayer.playbackState != Player.STATE_IDLE &&
            mainPlayer.playbackState != Player.STATE_ENDED
        ) {
            mainPlayer.play()
        }
    }

    // ---- Volume helpers --------------------------------------------------

    private fun applyMainVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        if (abs(mainPlayer.volume - v) <= 0.0001f) return
        selfAppliedVolumes.addLast(v)
        while (selfAppliedVolumes.size > 128) selfAppliedVolumes.removeFirst()
        mainPlayer.volume = v
    }

    private fun applyTailVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        if (abs(fadePlayer.volume - v) <= 0.0001f) return
        fadePlayer.volume = v
    }

    private companion object {
        const val TAG = "RythmCrossfade"
    }
}
