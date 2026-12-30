@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.CrossfadePhase
import com.techpalle.rythm.domain.CrossfadeStateMachine
import com.techpalle.rythm.domain.RepeatMode

/**
 * Dual-deck crossfade engine.
 *
 * The deck bound to the MediaSession ("main") always plays the outgoing track
 * and keeps running untouched until the fade has completed. A second "standby"
 * deck preloads the next queue item well before the boundary; when the fade
 * window opens both decks play simultaneously. Gain envelopes are applied by
 * each deck's [GainAutomationAudioProcessor] in the decoded sample clock, so
 * there is no timer writing player volumes. When the outgoing ramp reaches
 * silence the standby deck is promoted to the session player via
 * [onSwapSessionPlayer] and the old main becomes the next standby.
 *
 * All state changes happen on the main thread. Pause/resume, seeks, skips,
 * queue edits, volume/mute, incoming failures, buffering and audio-focus
 * pauses are routed through the explicit [CrossfadeStateMachine]; stale
 * callbacks are ignored by transition id and target validation.
 */
@OptIn(UnstableApi::class)
class CrossfadeController(
    mainPlayer: ExoPlayer,
    standbyPlayer: ExoPlayer,
    mainGain: GainAutomationAudioProcessor,
    standbyGain: GainAutomationAudioProcessor,
    mainEqualizer: EqualizerAudioProcessor,
    standbyEqualizer: EqualizerAudioProcessor,
    private val onSwapSessionPlayer: (old: ExoPlayer, new: ExoPlayer) -> Unit,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val idlePollMs: Long = 500L,
) {
    private var mainPlayer: ExoPlayer = mainPlayer
    private var standbyPlayer: ExoPlayer = standbyPlayer
    private var mainGain: GainAutomationAudioProcessor = mainGain
    private var standbyGain: GainAutomationAudioProcessor = standbyGain
    private var mainEqualizer: EqualizerAudioProcessor = mainEqualizer
    private var standbyEqualizer: EqualizerAudioProcessor = standbyEqualizer

    private data class TargetKey(
        val mainIndex: Int,
        val mainItem: MediaItem,
        val targetIndex: Int,
        val targetItem: MediaItem,
    )

    val state = CrossfadeStateMachine()

    private var fadeMs = 0L
    private var gapless = true
    private var released = false
    private var standbyListenerSuppressed = false

    private var preparedKey: TargetKey? = null
    private var activeKey: TargetKey? = null
    private var activePlan: CrossfadeLogic.DualFadePlan? = null
    private var failedKey: TargetKey? = null

    private var gapArmed = false
    private var gapWaiting = false
    private var checkScheduled = false

    private val checkRunnable = Runnable {
        checkScheduled = false
        checkNow()
    }

    private val gapResume = Runnable {
        if (!gapWaiting) return@Runnable
        gapWaiting = false
        val gapMode = fadeMs <= 0L && !gapless
        val canContinue = gapMode && hasNextTransition() &&
            mainPlayer.playbackState != Player.STATE_IDLE &&
            mainPlayer.playbackState != Player.STATE_ENDED &&
            !mainPlayer.playWhenReady
        Log.d(TAG, "gapEnd continue=$canContinue index=${mainPlayer.currentMediaItemIndex}")
        if (canContinue) mainPlayer.play()
    }

    // ---- Player.Listener for the active (MediaSession) deck ---------------

    private val mainListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            onPlaybackChanged(isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            onPlayWhenReadyChangedInternal(playWhenReady, reason)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            onPlaybackStateChangedInternal(playbackState)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            onMediaItemTransitionInternal(reason)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            onDiscontinuityInternal(reason, oldPosition.mediaItemIndex, newPosition.mediaItemIndex)
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            onTimelineChangedInternal(reason)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            onRepeatModeChangedInternal()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            onShuffleModeChangedInternal()
        }

        override fun onVolumeChanged(volume: Float) {
            onVolumeChangedInternal(volume)
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            if (standbyPlayer.mediaItemCount > 0 &&
                standbyPlayer.playbackParameters != playbackParameters
            ) {
                standbyPlayer.playbackParameters = playbackParameters
            }
        }
    }

    // ---- Player.Listener for the standby (incoming) deck ------------------

    private val standbyListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            onStandbyPlaybackStateChanged(playbackState)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (standbyListenerSuppressed) return
            val key = activeKey ?: return
            if (state.phase != CrossfadePhase.FADING &&
                state.phase != CrossfadePhase.TRANSITION_SCHEDULED
            ) {
                return
            }
            if (standbyPlayer.currentMediaItemIndex != key.targetIndex ||
                standbyPlayer.currentMediaItem != key.targetItem
            ) {
                markFailed(key)
                abortActive("incoming item changed during transition", scheduleNext = false)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (standbyListenerSuppressed) return
            Log.d(
                TAG,
                "standby error code=${error.errorCodeName} phase=${state.phase} " +
                    "id=${state.transitionId}",
            )
            preparedKey?.let(::markFailed) ?: activeKey?.let(::markFailed)
            abortActive("incoming load failed: ${error.errorCodeName}", scheduleNext = false)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (standbyListenerSuppressed) return
            // A slide to false while fading without our pause means the
            // incoming deck stopped on its own; recover the outgoing deck.
            if (!playWhenReady &&
                state.phase == CrossfadePhase.FADING &&
                mainPlayer.isPlaying &&
                reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
            ) {
                abortActive("incoming stopped during fade", scheduleNext = false)
            }
        }
    }

    init {
        mainPlayer.addListener(mainListener)
        standbyPlayer.addListener(standbyListener)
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
        Log.d(TAG, "setFadeSeconds $seconds (was ${fadeMs}ms phase=${state.phase})")
        fadeMs = nextMs
        failedKey = null
        when (state.phase) {
            // An audible fade keeps its frozen plan (no mid-ramp gain jump);
            // the new duration applies to every later transition.
            CrossfadePhase.FADING, CrossfadePhase.COMPLETING -> Unit
            else -> if (state.isActive) {
                abortActive("fade setting changed", scheduleNext = false)
            }
        }
        if (fadeMs <= 0L) {
            if (state.isActive) abortActive("crossfade disabled", scheduleNext = false)
            mainGain.clearSchedule()
            mainEqualizer.clearCrossfadeFade()
            clearStandbyIfIdle()
        } else {
            cancelGapWait(resume = true)
        }
        updateGapPolicy()
        if (fadeMs > 0L) scheduleCheck(0)
    }

    // ---- Engine callbacks for the active deck ----------------------------

    fun onPlaybackChanged(isPlaying: Boolean) {
        Log.d(TAG, "onPlaybackChanged isPlaying=$isPlaying phase=${state.phase}")
        if (state.phase == CrossfadePhase.FADING) {
            if (isPlaying) {
                ensureStandbyPlaying()
                scheduleCheck(0)
            } else {
                val plan = activePlan
                if (plan != null && mainPlayer.currentPosition >= plan.fadeEndPositionMs) {
                    checkFading()
                } else {
                    runCatching { if (standbyPlayer.playWhenReady) standbyPlayer.pause() }
                }
            }
        } else if (isPlaying) {
            scheduleCheck(0)
        }
    }

    fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        onPlayWhenReadyChangedInternal(playWhenReady, reason)
    }

    fun onVolumeChanged(volume: Float) {
        onVolumeChangedInternal(volume)
    }

    fun onDiscontinuity(reason: Int, oldIndex: Int, newIndex: Int): Boolean {
        return onDiscontinuityInternal(reason, oldIndex, newIndex)
    }

    fun onMediaItemTransition(reason: Int) {
        onMediaItemTransitionInternal(reason)
    }

    fun onTimelineChanged(reason: Int) {
        onTimelineChangedInternal(reason)
    }

    fun onRepeatModeChanged() {
        onRepeatModeChangedInternal()
    }

    fun onShuffleModeChanged() {
        onShuffleModeChangedInternal()
    }

    fun onPlaybackStateChanged(playbackState: Int) {
        onPlaybackStateChangedInternal(playbackState)
    }

    fun onPlaybackParametersChanged(parameters: PlaybackParameters) {
        if (standbyPlayer.mediaItemCount > 0 &&
            standbyPlayer.playbackParameters != parameters
        ) {
            standbyPlayer.playbackParameters = parameters
        }
    }

    fun release() {
        if (released) return
        released = true
        cancelCheck()
        handler.removeCallbacks(gapResume)
        gapWaiting = false
        gapArmed = false
        runCatching {
            mainGain.clearSchedule()
            standbyGain.clearSchedule()
            mainEqualizer.clearCrossfadeFade()
            standbyEqualizer.clearCrossfadeFade()
            mainPlayer.pauseAtEndOfMediaItems = false
            standbyPlayer.pauseAtEndOfMediaItems = false
            mainPlayer.removeListener(mainListener)
            standbyPlayer.removeListener(standbyListener)
        }
    }

    // ---- Internal engine callbacks ---------------------------------------

    private fun onPlayWhenReadyChangedInternal(playWhenReady: Boolean, reason: Int) {
        Log.d(
            TAG,
            "onPlayWhenReadyChanged pwr=$playWhenReady reason=$reason phase=${state.phase} " +
                "gapWaiting=$gapWaiting",
        )
        if (playWhenReady) {
            cancelGapWait(resume = false)
            if (fadeMs > 0L) scheduleCheck(0)
            return
        }
        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
            when (state.phase) {
                CrossfadePhase.FADING -> {
                    checkFading()
                    return
                }
                CrossfadePhase.TRANSITION_SCHEDULED,
                CrossfadePhase.NEXT_READY,
                CrossfadePhase.PREPARING_NEXT,
                -> {
                    abortActive("outgoing ended during transition", scheduleNext = false)
                    handler.post {
                        if (!mainPlayer.playWhenReady &&
                            mainPlayer.playbackState != Player.STATE_IDLE &&
                            mainPlayer.playbackState != Player.STATE_ENDED
                        ) {
                            mainPlayer.play()
                        }
                    }
                    return
                }
                else -> Unit
            }
            val shouldGap = CrossfadeLogic.gapPauseAtEnd(
                gaplessActive = gapless,
                fadeMs = fadeMs,
                hasNext = hasNextTransition(),
                repeatOne = mainPlayer.repeatMode == Player.REPEAT_MODE_ONE,
            )
            if (state.phase == CrossfadePhase.IDLE && shouldGap) {
                startGapWait()
            } else if (fadeMs <= 0L && hasNextTransition() &&
                mainPlayer.playbackState != Player.STATE_ENDED &&
                mainPlayer.playbackState != Player.STATE_IDLE
            ) {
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
        // User/app pause: keep an active transition frozen at its current
        // media position so resume continues the same plan.
        cancelGapWait(resume = false)
    }

    private fun onVolumeChangedInternal(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        if (standbyPlayer.volume != v) standbyPlayer.volume = v
    }

    private fun onDiscontinuityInternal(reason: Int, oldIndex: Int, newIndex: Int): Boolean {
        Log.d(
            TAG,
            "discontinuity reason=$reason old=$oldIndex new=$newIndex phase=${state.phase}",
        )
        if (state.phase == CrossfadePhase.FADING || state.isActive) {
            abortActive("discontinuity reason=$reason old=$oldIndex new=$newIndex", scheduleNext = false)
        } else if (preparedKey != null) {
            releaseStandby()
        }
        mainGain.clearSchedule()
        mainEqualizer.clearCrossfadeFade()
        if (gapWaiting && reason == Player.DISCONTINUITY_REASON_SEEK) {
            cancelGapWait(resume = false)
        }
        failedKey = null
        updateGapPolicy()
        if (fadeMs > 0L) scheduleCheck(0)
        return false
    }

    private fun onMediaItemTransitionInternal(reason: Int) {
        Log.d(
            TAG,
            "mediaItemTransition reason=$reason index=${mainPlayer.currentMediaItemIndex} " +
                "phase=${state.phase}",
        )
        if (gapWaiting) cancelGapWait(resume = false)
        if (state.isActive) {
            abortActive("main item transition reason=$reason", scheduleNext = false)
        } else if (preparedKey != null) {
            releaseStandby()
        }
        mainGain.clearSchedule()
        mainEqualizer.clearCrossfadeFade()
        failedKey = null
        updateGapPolicy()
        if (fadeMs > 0L) scheduleCheck(0)
    }

    private fun onTimelineChangedInternal(reason: Int) {
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
            Log.d(
                TAG,
                "timeline playlist changed count=${mainPlayer.mediaItemCount} phase=${state.phase}",
            )
            if (state.isActive || preparedKey != null) {
                abortActive("queue modified", scheduleNext = false)
            }
            mainGain.clearSchedule()
            mainEqualizer.clearCrossfadeFade()
            failedKey = null
            if (gapWaiting && mainPlayer.mediaItemCount == 0) cancelGapWait(resume = false)
            updateGapPolicy()
            if (fadeMs > 0L) scheduleCheck(0)
        } else if (mainPlayer.mediaItemCount == 0) {
            if (state.isActive || preparedKey != null) {
                abortActive("queue emptied", scheduleNext = false)
            }
            cancelGapWait(resume = false)
            updateGapPolicy()
        }
    }

    private fun onRepeatModeChangedInternal() {
        Log.d(TAG, "repeatMode=${mainPlayer.repeatMode} phase=${state.phase}")
        if (state.phase == CrossfadePhase.FADING || state.phase == CrossfadePhase.COMPLETING) {
            standbyPlayer.repeatMode = mainPlayer.repeatMode
        } else if (state.isActive) {
            abortActive("repeat mode changed", scheduleNext = false)
        }
        updateGapPolicy()
        if (fadeMs > 0L) scheduleCheck(0)
    }

    private fun onShuffleModeChangedInternal() {
        Log.d(TAG, "shuffle=${mainPlayer.shuffleModeEnabled} phase=${state.phase}")
        if (state.phase == CrossfadePhase.FADING || state.phase == CrossfadePhase.COMPLETING) {
            standbyPlayer.shuffleModeEnabled = mainPlayer.shuffleModeEnabled
        } else if (state.isActive) {
            abortActive("shuffle mode changed", scheduleNext = false)
        }
        if (fadeMs > 0L) scheduleCheck(0)
    }

    private fun onPlaybackStateChangedInternal(playbackState: Int) {
        when (playbackState) {
            Player.STATE_READY -> if (fadeMs > 0L) scheduleCheck(0)
            Player.STATE_BUFFERING -> {
                if (state.phase == CrossfadePhase.FADING) {
                    runCatching { if (standbyPlayer.playWhenReady) standbyPlayer.pause() }
                }
            }
            Player.STATE_ENDED -> {
                cancelGapWait(resume = false)
                if (state.phase == CrossfadePhase.FADING) {
                    checkFading()
                } else if (state.isActive) {
                    abortActive("outgoing state ended", scheduleNext = false)
                }
                updateGapPolicy()
            }
            Player.STATE_IDLE -> {
                cancelGapWait(resume = false)
                if (state.phase == CrossfadePhase.FADING) {
                    checkFading()
                } else if (state.isActive) {
                    abortActive("outgoing player idle", scheduleNext = false)
                }
                updateGapPolicy()
            }
        }
    }

    private fun onStandbyPlaybackStateChanged(playbackState: Int) {
        if (standbyListenerSuppressed || released) return
        Log.d(TAG, "standby state=$playbackState phase=${state.phase} id=${state.transitionId}")
        if (!state.isActive) return
        when (state.phase) {
            CrossfadePhase.PREPARING_NEXT -> when (playbackState) {
                Player.STATE_READY -> onStandbyReady()
                Player.STATE_ENDED -> {
                    preparedKey?.let(::markFailed)
                    abortActive("incoming ended while preparing", scheduleNext = false)
                }
                Player.STATE_IDLE -> {
                    // stop()/clear during setup is suppressed; an unsolicited
                    // idle while preparing means the incoming deck failed.
                    abortActive("incoming idle while preparing", scheduleNext = false)
                }
            }
            CrossfadePhase.NEXT_READY,
            CrossfadePhase.TRANSITION_SCHEDULED,
            CrossfadePhase.FADING,
            -> when (playbackState) {
                Player.STATE_READY -> Unit
                Player.STATE_BUFFERING -> {
                    if (state.phase != CrossfadePhase.NEXT_READY) {
                        markFailedIfActive()
                        abortActive("incoming buffering", scheduleNext = false)
                    }
                }
                Player.STATE_ENDED -> {
                    markFailedIfActive()
                    abortActive("incoming ended", scheduleNext = false)
                }
                Player.STATE_IDLE -> {
                    markFailedIfActive()
                    abortActive("incoming idle", scheduleNext = false)
                }
            }
            else -> Unit
        }
    }

    private fun onStandbyReady() {
        if (state.phase != CrossfadePhase.PREPARING_NEXT) return
        val key = preparedKey
        if (key == null || !validatePreparedKey(key)) {
            abortActive("prepared target stale", scheduleNext = true)
            return
        }
        val id = state.transitionId
        if (!state.markNextReady(id)) return
        Log.d(TAG, "nextReady id=$id target=${key.targetIndex} item=${key.targetItem.mediaId}")
        scheduleCheck(0)
    }

    private fun markFailedIfActive() {
        val key = activeKey ?: preparedKey
        if (key != null) markFailed(key)
    }

    private fun markFailed(key: TargetKey) {
        failedKey = key
        Log.d(TAG, "markFailed target=${key.targetIndex} item=${key.targetItem.mediaId}")
    }

    // ---- Look-ahead scheduler --------------------------------------------

    private fun scheduleCheck(delayMs: Long) {
        if (released) return
        handler.removeCallbacks(checkRunnable)
        checkScheduled = true
        handler.postDelayed(checkRunnable, delayMs.coerceAtLeast(0L))
    }

    private fun cancelCheck() {
        checkScheduled = false
        handler.removeCallbacks(checkRunnable)
    }

    private fun checkNow() {
        if (released) return
        if (state.phase == CrossfadePhase.COMPLETE || state.phase == CrossfadePhase.ABORTED) {
            state.acknowledgeTerminal()
        }
        when (state.phase) {
            CrossfadePhase.IDLE -> evaluatePrepare()
            CrossfadePhase.PREPARING_NEXT -> checkPreparing()
            CrossfadePhase.NEXT_READY -> checkNextReady()
            CrossfadePhase.TRANSITION_SCHEDULED -> checkScheduledFadeStart()
            CrossfadePhase.FADING -> checkFading()
            else -> Unit
        }
    }

    private fun wallDelayMs(mediaRemainingMs: Long): Long {
        if (mediaRemainingMs <= 0L) return 0L
        val speed = mainPlayer.playbackParameters.speed.takeIf { it > 0.01f } ?: 1f
        return (mediaRemainingMs / speed).toLong().coerceAtLeast(1L)
    }

    private fun nextTargetIndex(): Int {
        val count = mainPlayer.mediaItemCount
        if (count <= 0) return -1
        val index = mainPlayer.currentMediaItemIndex
        if (index < 0 || index >= count) return -1
        if (mainPlayer.repeatMode == Player.REPEAT_MODE_ONE) return index
        val next = mainPlayer.nextMediaItemIndex
        return if (next == C.INDEX_UNSET || next < 0 || next >= count) -1 else next
    }

    private fun hasNextTransition(): Boolean = nextTargetIndex() >= 0

    private fun currentTargetKey(): TargetKey? {
        val mainItem = mainPlayer.currentMediaItem ?: return null
        val target = nextTargetIndex()
        if (target < 0 || target >= mainPlayer.mediaItemCount) return null
        return TargetKey(
            mainIndex = mainPlayer.currentMediaItemIndex,
            mainItem = mainItem,
            targetIndex = target,
            targetItem = mainPlayer.getMediaItemAt(target),
        )
    }

    private fun validatePreparedKey(key: TargetKey): Boolean {
        return mainPlayer.currentMediaItemIndex == key.mainIndex &&
            mainPlayer.currentMediaItem == key.mainItem &&
            currentTargetKey() == key &&
            standbyPlayer.currentMediaItemIndex == key.targetIndex &&
            standbyPlayer.currentMediaItem == key.targetItem
    }

    private fun validateActiveMain(key: TargetKey): Boolean {
        return mainPlayer.currentMediaItemIndex == key.mainIndex &&
            mainPlayer.currentMediaItem == key.mainItem
    }

    private fun validateStandbyTarget(key: TargetKey): Boolean {
        return standbyPlayer.currentMediaItemIndex == key.targetIndex &&
            standbyPlayer.currentMediaItem == key.targetItem
    }

    // ---- Preparation and scheduling --------------------------------------

    private fun evaluatePrepare() {
        if (fadeMs <= 0L || released) return
        if (preparedKey != null) {
            // Any earlier transition is gone; make sure no stale deck remains.
            releaseStandby()
        }
        if (!mainPlayer.playWhenReady) return
        if (mainPlayer.playbackState == Player.STATE_BUFFERING) {
            scheduleCheck(idlePollMs)
            return
        }
        if (mainPlayer.playbackState != Player.STATE_READY) return
        val duration = mainPlayer.duration
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        if (duration == C.TIME_UNSET || duration <= 0L) {
            scheduleCheck(idlePollMs)
            return
        }
        val key = currentTargetKey() ?: return
        if (failedKey == key) return
        val fadeStart = CrossfadeLogic.fadeStartPositionMs(duration, fadeMs)
        val prepareStart = CrossfadeLogic.prepareStartPositionMs(fadeStart)
        val minRemaining = CrossfadeLogic.LATE_ARM_LEAD_MS +
            CrossfadeLogic.MIN_CROSSFADE_MS + CrossfadeLogic.END_MARGIN_MS
        if (duration - position < minRemaining) return
        if (position < prepareStart) {
            scheduleCheck(wallDelayMs(prepareStart - position))
            return
        }
        startPrepare(key)
    }

    private fun startPrepare(key: TargetKey) {
        Log.d(
            TAG,
            "startPrepare target=${key.targetIndex} item=${key.targetItem.mediaId} " +
                "mainIndex=${key.mainIndex} pos=${mainPlayer.currentPosition} fadeMs=$fadeMs",
        )
        standbyListenerSuppressed = true
        try {
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
            standbyPlayer.repeatMode = mainPlayer.repeatMode
            standbyPlayer.shuffleModeEnabled = mainPlayer.shuffleModeEnabled
            standbyPlayer.playbackParameters = mainPlayer.playbackParameters
            standbyPlayer.volume = mainPlayer.volume
            standbyPlayer.pauseAtEndOfMediaItems = false
            standbyGain.clearSchedule()
            standbyEqualizer.clearCrossfadeFade()
            val count = mainPlayer.mediaItemCount
            val items = ArrayList<MediaItem>(count)
            for (i in 0 until count) items += mainPlayer.getMediaItemAt(i)
            standbyPlayer.setMediaItems(items, key.targetIndex, 0L)
            runCatching { standbyPlayer.setShuffleOrder(mainPlayer.shuffleOrder) }
            val id = state.beginPrepare()
            if (id == null) {
                standbyPlayer.clearMediaItems()
                return
            }
            preparedKey = key
            // Provisional incoming ramp so even a sink that pre-processes
            // frames before play never passes them at unity; the exact
            // effective duration replaces it when the fade is armed.
            standbyGain.setSchedule(FadeSchedule.fadeIn(fadeMs * 1000L))
            standbyPlayer.prepare()
            Log.d(TAG, "prepare id=$id target=${key.targetIndex}")
        } catch (t: Throwable) {
            Log.d(TAG, "prepare failed: ${t.message}")
            markFailed(key)
            standbyListenerSuppressed = false
            abortActive("prepare failed: ${t.message}", scheduleNext = false)
            return
        } finally {
            standbyListenerSuppressed = false
        }
        if (preparedKey == null) return
        // Timeout: give up if the incoming deck is not ready by the latest
        // point at which a shortened fade still fits.
        val duration = mainPlayer.duration
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        if (duration != C.TIME_UNSET && duration > 0L) {
            val deadline = duration - (CrossfadeLogic.LATE_ARM_LEAD_MS +
                CrossfadeLogic.MIN_CROSSFADE_MS + CrossfadeLogic.END_MARGIN_MS)
            scheduleCheck(wallDelayMs((deadline - position).coerceAtLeast(1L)))
        } else {
            scheduleCheck(idlePollMs)
        }
    }

    private fun checkPreparing() {
        if (standbyPlayer.playbackState == Player.STATE_READY) {
            onStandbyReady()
            return
        }
        if (!mainPlayer.playWhenReady) return
        val key = preparedKey ?: return
        if (!validatePreparedKey(key)) {
            abortActive("prepared target stale", scheduleNext = true)
            return
        }
        val duration = mainPlayer.duration
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        if (duration == C.TIME_UNSET || duration <= 0L) {
            scheduleCheck(idlePollMs)
            return
        }
        val deadline = duration - (CrossfadeLogic.LATE_ARM_LEAD_MS +
            CrossfadeLogic.MIN_CROSSFADE_MS + CrossfadeLogic.END_MARGIN_MS)
        if (position >= deadline) {
            abortActive("incoming not ready before fade window", scheduleNext = false)
            return
        }
        scheduleCheck(wallDelayMs(deadline - position))
    }

    private fun checkNextReady() {
        val key = preparedKey ?: run {
            abortActive("prepared target missing", scheduleNext = false)
            return
        }
        if (!validatePreparedKey(key)) {
            abortActive("prepared target stale", scheduleNext = true)
            return
        }
        if (!mainPlayer.playWhenReady) return
        val duration = mainPlayer.duration
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        if (duration == C.TIME_UNSET || duration <= 0L) {
            abortActive("outgoing duration unknown", scheduleNext = false)
            return
        }
        val fadeStart = CrossfadeLogic.fadeStartPositionMs(duration, fadeMs)
        val armStart = CrossfadeLogic.armStartPositionMs(fadeStart)
        if (position < armStart) {
            scheduleCheck(wallDelayMs(armStart - position))
            return
        }
        if (standbyPlayer.playbackState != Player.STATE_READY) {
            markFailed(key)
            abortActive("incoming not ready to arm", scheduleNext = false)
            return
        }
        val rawIncomingDuration = standbyPlayer.duration
        val incomingDuration = if (rawIncomingDuration == C.TIME_UNSET) {
            null
        } else {
            rawIncomingDuration
        }
        val plan = CrossfadeLogic.planDualFade(
            positionMs = position,
            outgoingDurationMs = duration,
            incomingDurationMs = incomingDuration,
            requestedFadeMs = fadeMs,
        )
        if (plan == null) {
            abortActive("no feasible dual fade plan", scheduleNext = false)
            return
        }
        val id = state.transitionId
        activeKey = key
        activePlan = plan
        mainGain.setSchedule(
            FadeSchedule.fadeOut(
                startPositionUs = plan.fadeStartPositionMs * 1000L,
                durationUs = plan.fadeDurationMs * 1000L,
            ),
        )
        standbyGain.setSchedule(
            FadeSchedule.fadeIn(durationUs = plan.fadeDurationMs * 1000L),
        )
        // Split the limiter ceiling between the two decks for the fade window
        // so their summed output cannot exceed the limiter ceiling.
        mainEqualizer.setCrossfadeFade(
            role = EqualizerDsp.FadeRole.OUTGOING,
            startPositionUs = plan.fadeStartPositionMs * 1000L,
            durationUs = plan.fadeDurationMs * 1000L,
        )
        standbyEqualizer.setCrossfadeFade(
            role = EqualizerDsp.FadeRole.INCOMING,
            startPositionUs = 0L,
            durationUs = plan.fadeDurationMs * 1000L,
        )
        applyPauseAtEnd()
        if (!state.markScheduled(id)) {
            abortActive("schedule state changed", scheduleNext = false)
            return
        }
        Log.d(
            TAG,
            "scheduled id=$id start=${plan.fadeStartPositionMs} duration=${plan.fadeDurationMs} " +
                "trigger=${plan.triggerPositionMs} pos=$position incomingDuration=$incomingDuration",
        )
        scheduleCheck(wallDelayMs((plan.triggerPositionMs - position).coerceAtLeast(0L)))
    }

    private fun checkScheduledFadeStart() {
        val key = activeKey
        val plan = activePlan
        if (key == null || plan == null) {
            abortActive("missing fade plan", scheduleNext = false)
            return
        }
        if (!validateActiveMain(key) || currentTargetKey() != key) {
            abortActive("outgoing target changed before fade", scheduleNext = true)
            return
        }
        if (!validateStandbyTarget(key)) {
            markFailed(key)
            abortActive("incoming target changed before fade", scheduleNext = false)
            return
        }
        if (!mainPlayer.playWhenReady) return
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        if (position < plan.triggerPositionMs) {
            scheduleCheck(wallDelayMs(plan.triggerPositionMs - position))
            return
        }
        if (standbyPlayer.playbackState != Player.STATE_READY) {
            markFailed(key)
            abortActive("incoming not ready at fade start", scheduleNext = false)
            return
        }
        if (!mainPlayer.isPlaying) {
            scheduleCheck(100L)
            return
        }
        standbyPlayer.volume = mainPlayer.volume
        standbyPlayer.playbackParameters = mainPlayer.playbackParameters
        val id = state.transitionId
        if (!state.startFade(id)) {
            abortActive("stale fade start", scheduleNext = false)
            return
        }
        Log.d(
            TAG,
            "fadeStart id=$id pos=$position outgoingStart=${plan.fadeStartPositionMs} " +
                "duration=${plan.fadeDurationMs} outgoingIndex=${key.mainIndex} " +
                "incomingIndex=${key.targetIndex}",
        )
        try {
            standbyPlayer.play()
        } catch (t: Throwable) {
            Log.d(TAG, "incoming play rejected: ${t.message}")
            markFailed(key)
            abortActive("incoming play rejected", scheduleNext = false)
            return
        }
        if (standbyPlayer.playbackState == Player.STATE_ENDED ||
            standbyPlayer.playbackState == Player.STATE_IDLE
        ) {
            markFailed(key)
            abortActive("incoming unavailable after play", scheduleNext = false)
            return
        }
        scheduleCheck(nextFadeCheckDelay())
    }

    private fun ensureStandbyPlaying() {
        if (state.phase != CrossfadePhase.FADING || !mainPlayer.isPlaying) return
        if (standbyPlayer.playbackState != Player.STATE_READY) return
        if (!standbyPlayer.playWhenReady) {
            runCatching { standbyPlayer.play() }.onFailure {
                Log.d(TAG, "incoming play retry rejected: ${it.message}")
                markFailedIfActive()
                abortActive("incoming play rejected", scheduleNext = false)
            }
        }
    }

    private fun nextFadeCheckDelay(): Long {
        val plan = activePlan ?: return 50L
        val remaining = plan.fadeEndPositionMs - mainPlayer.currentPosition.coerceAtLeast(0L)
        return minOf(wallDelayMs(remaining.coerceAtLeast(0L)), 500L).coerceAtLeast(20L)
    }

    private fun checkFading() {
        if (state.phase != CrossfadePhase.FADING) return
        val key = activeKey
        val plan = activePlan
        if (key == null || plan == null) {
            abortActive("missing active fade plan", scheduleNext = false)
            return
        }
        if (!validateActiveMain(key)) {
            abortActive("outgoing item changed during fade", scheduleNext = false)
            return
        }
        if (!validateStandbyTarget(key)) {
            markFailed(key)
            abortActive("incoming item changed during fade", scheduleNext = false)
            return
        }
        val position = mainPlayer.currentPosition.coerceAtLeast(0L)
        val reachedEnd = position >= plan.fadeEndPositionMs ||
            mainPlayer.playbackState == Player.STATE_ENDED
        if (reachedEnd) {
            val standbyReady = standbyPlayer.playbackState == Player.STATE_READY
            if (!standbyReady) {
                markFailed(key)
                abortActive("incoming unavailable at completion", scheduleNext = false)
                return
            }
            completeTransition()
            return
        }
        if (mainPlayer.playWhenReady && mainPlayer.isPlaying) {
            ensureStandbyPlaying()
            scheduleCheck(nextFadeCheckDelay())
        } else if (mainPlayer.playWhenReady) {
            // Outgoing is buffering; wait for playback (or a listener event).
            scheduleCheck(100L)
        }
        // Paused: no polling; onPlaybackChanged(true) resumes the check.
    }

    private fun completeTransition() {
        val key = activeKey
        val id = state.transitionId
        if (key == null) {
            abortActive("missing completion key", scheduleNext = false)
            return
        }
        if (!validateActiveMain(key)) {
            abortActive("outgoing item changed before completion", scheduleNext = false)
            return
        }
        if (!validateStandbyTarget(key) ||
            (standbyPlayer.playbackState != Player.STATE_READY &&
                standbyPlayer.playbackState != Player.STATE_BUFFERING)
        ) {
            markFailed(key)
            abortActive("incoming unavailable before completion", scheduleNext = false)
            return
        }
        if (standbyPlayer.playbackState == Player.STATE_BUFFERING) {
            markFailed(key)
            abortActive("incoming buffering before completion", scheduleNext = false)
            return
        }
        if (!state.markCompleting(id)) {
            abortActive("completion state mismatch", scheduleNext = false)
            return
        }
        val oldMain = mainPlayer
        val newMain = standbyPlayer
        val oldGain = mainGain
        val newGain = standbyGain
        val oldEqualizer = mainEqualizer
        val newEqualizer = standbyEqualizer
        val oldWasPlayingIntent = oldMain.playWhenReady
        Log.d(
            TAG,
            "completeSwap id=$id oldIndex=${oldMain.currentMediaItemIndex} " +
                "newIndex=${newMain.currentMediaItemIndex} newPos=${newMain.currentPosition} " +
                "oldPos=${oldMain.currentPosition}",
        )

        // Detach role listeners before mutating players so stop/clear events
        // from the outgoing deck cannot be mistaken for active playback.
        oldMain.removeListener(mainListener)
        newMain.removeListener(standbyListener)
        standbyListenerSuppressed = true
        try {
            // Incoming ramp has reached unity; clearing to unity is seamless.
            newGain.clearSchedule()
            newEqualizer.clearCrossfadeFade()
            newMain.pauseAtEndOfMediaItems = false
            newMain.repeatMode = oldMain.repeatMode
            newMain.shuffleModeEnabled = oldMain.shuffleModeEnabled
            newMain.playbackParameters = oldMain.playbackParameters
            newMain.volume = oldMain.volume
            if (!oldWasPlayingIntent) {
                // User paused at the exact boundary: promote in paused state.
                runCatching { newMain.pause() }
            } else if (newMain.playbackState == Player.STATE_READY && !newMain.playWhenReady) {
                runCatching { newMain.play() }
            }
            // Keep the outgoing fade-out envelope (gain 0 at its end) until
            // after the session has moved away from the deck.
            onSwapSessionPlayer(oldMain, newMain)
            runCatching {
                oldMain.pause()
                oldMain.stop()
            }
            oldGain.clearSchedule()
            oldEqualizer.clearCrossfadeFade()
            runCatching { oldMain.clearMediaItems() }
            oldMain.pauseAtEndOfMediaItems = false
        } finally {
            standbyListenerSuppressed = false
        }

        mainPlayer = newMain
        standbyPlayer = oldMain
        mainGain = newGain
        standbyGain = oldGain
        mainEqualizer = newEqualizer
        standbyEqualizer = oldEqualizer
        preparedKey = null
        activeKey = null
        activePlan = null

        mainPlayer.addListener(mainListener)
        standbyPlayer.addListener(standbyListener)
        state.markComplete(id)
        state.acknowledgeTerminal()
        applyPauseAtEnd()
        Log.d(TAG, "transitionComplete id=$id nowIndex=${mainPlayer.currentMediaItemIndex}")
        scheduleCheck(0)
    }

    private fun abortActive(reason: String, scheduleNext: Boolean) {
        val wasActive = state.isActive
        val phase = state.phase
        val plan = activePlan
        val reachedEnd = phase == CrossfadePhase.FADING &&
            plan != null &&
            mainPlayer.currentPosition >= plan.fadeEndPositionMs
        val id = state.transitionId
        if (wasActive) {
            state.abort(reason, id)
            Log.d(TAG, "abort id=$id reason=$reason phase=$phase")
        } else {
            Log.d(TAG, "abort(release) reason=$reason phase=$phase")
        }
        // If an incoming failure happens right after the outgoing ramp hit
        // silence, leave the fade-out schedule in place for the last few
        // milliseconds instead of blasting the tail back to unity.
        if (!reachedEnd) mainGain.clearSchedule()
        mainEqualizer.clearCrossfadeFade()
        standbyGain.clearSchedule()
        standbyEqualizer.clearCrossfadeFade()
        preparedKey = null
        activeKey = null
        activePlan = null
        standbyListenerSuppressed = true
        try {
            if (standbyPlayer.playWhenReady) standbyPlayer.pause()
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
            standbyPlayer.pauseAtEndOfMediaItems = false
        } catch (t: Throwable) {
            Log.d(TAG, "standby reset failed: ${t.message}")
        } finally {
            standbyListenerSuppressed = false
        }
        applyPauseAtEnd()
        if (state.phase == CrossfadePhase.ABORTED) state.acknowledgeTerminal()
        if (scheduleNext && fadeMs > 0L) scheduleCheck(0)
    }

    private fun releaseStandby() {
        if (state.isActive) {
            abortActive("release standby", scheduleNext = false)
            return
        }
        preparedKey = null
        activeKey = null
        activePlan = null
        standbyGain.clearSchedule()
        standbyEqualizer.clearCrossfadeFade()
        standbyListenerSuppressed = true
        try {
            if (standbyPlayer.playWhenReady) standbyPlayer.pause()
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
            standbyPlayer.pauseAtEndOfMediaItems = false
        } catch (t: Throwable) {
            Log.d(TAG, "release standby failed: ${t.message}")
        } finally {
            standbyListenerSuppressed = false
        }
    }

    private fun clearStandbyIfIdle() {
        if (state.isActive) return
        releaseStandby()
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
            applyPauseAtEnd()
            Log.d(TAG, "gapPolicy armed=$shouldArm gapMode=${fadeMs <= 0L && !gapless}")
        }
        if (gapWaiting && !shouldArm) {
            cancelGapWait(resume = hasNextTransition())
        }
    }

    private fun applyPauseAtEnd() {
        val desired = gapArmed || state.isFadingOrScheduled
        if (mainPlayer.pauseAtEndOfMediaItems != desired) {
            runCatching { mainPlayer.pauseAtEndOfMediaItems = desired }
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

    private companion object {
        const val TAG = "RythmCrossfade"
    }
}
