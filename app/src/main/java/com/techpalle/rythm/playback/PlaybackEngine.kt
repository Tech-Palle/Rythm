@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.techpalle.rythm.AppContainer
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.PlaybackSettings
import com.techpalle.rythm.domain.PlaybackSnapshot
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the real ExoPlayer instances and bridges persisted PlaybackSettings to
 * them. PlaybackService exposes [player] to MediaSession; settings are observed
 * directly from DataStore so changes apply immediately even with no UI open.
 */
class PlaybackEngine(
    context: Context,
    container: AppContainer,
    private val playTracker: PlayTracker = PlayTracker(databaseProvider = { null }),
) {
    private val appContext = context.applicationContext
    private val sortPreferences: SortPreferences = container.sortPreferences
    private val outputProfileController: OutputProfileController = container.outputProfileController
    val audioAttributes: AudioAttributes = rythmAudioAttributes
    private val systemAudioEffects = SystemAudioEffectsController(appContext)

    private class Deck(
        val player: ExoPlayer,
        val gain: GainAutomationAudioProcessor,
        val equalizer: EqualizerAudioProcessor,
    )

    /**
     * Two persistent decks. The active deck is bound to the MediaSession
     * (notification, UI, audio focus) and plays the outgoing track; the standby
     * deck preloads the incoming track and plays it in during a crossfade.
     * Both carry the whole queue as one playlist with a native sample-clock
     * gain processor, so either can become the session player instantly.
     */
    private var activeDeck: Deck = buildDeck(handleAudioFocus = true).also { deck ->
        deck.equalizer.updateSettings(EqualizerSettings())
    }
    private var standbyDeck: Deck = buildDeck(handleAudioFocus = false).also { deck ->
        deck.equalizer.updateSettings(EqualizerSettings())
    }

    /** Authoritative MediaSession player (outgoing/current deck). */
    val player: ExoPlayer get() = activeDeck.player

    /** Set by PlaybackService to move the MediaSession to the promoted deck. */
    var onSwapSessionPlayer: ((old: ExoPlayer, new: ExoPlayer) -> Unit)? = null

    private fun buildDeck(handleAudioFocus: Boolean): Deck {
        val gain = GainAutomationAudioProcessor()
        // Gain emits float; the equalizer ends the chain in PCM16 for Media3's
        // PCM16-only SilenceSkippingAudioProcessor.
        val equalizer = EqualizerAudioProcessor(forcePcm16Output = true)
        val p = ExoPlayer.Builder(appContext)
            .setRenderersFactory(
                GainRenderersFactory(appContext, arrayOf(gain, equalizer)),
            )
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .setLoadControl(gaplessLoadControl())
            .build()
        AudioPipelineDiagnostics.onAudioAttributes(audioAttributes)
        p.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                format: androidx.media3.common.Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
            ) {
                AudioPipelineDiagnostics.onDecoderOutput(format)
            }

            override fun onAudioSessionIdChanged(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                audioSessionId: Int,
            ) {
                AudioPipelineDiagnostics.onAudioSessionId(audioSessionId)
                // Only the active deck's session is offered to system effects;
                // the standby deck must not steal or duplicate the announcement.
                if (p === activeDeck.player) {
                    systemAudioEffects.onSessionAvailable(audioSessionId)
                }
            }

            override fun onAudioAttributesChanged(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                audioAttributes: AudioAttributes,
            ) {
                AudioPipelineDiagnostics.onAudioAttributes(audioAttributes)
            }

            override fun onAudioTrackInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig,
            ) {
                AudioPipelineDiagnostics.onAudioTrackInitialized(audioTrackConfig)
            }

            override fun onDownstreamFormatChanged(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData,
            ) {
                val format = mediaLoadData.trackFormat ?: return
                AudioPipelineDiagnostics.onDecoderOutput(format)
            }
        })
        return Deck(p, gain, equalizer)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val crossfadeController = CrossfadeController(
        mainPlayer = activeDeck.player,
        standbyPlayer = standbyDeck.player,
        mainGain = activeDeck.gain,
        standbyGain = standbyDeck.gain,
        mainEqualizer = activeDeck.equalizer,
        standbyEqualizer = standbyDeck.equalizer,
        onSwapSessionPlayer = ::handleDeckSwap,
    )
    private val headsetResumeController = HeadsetResumeController(
        context = appContext,
        playerProvider = { player },
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager,
        isEnabled = { settings.resumeOnHeadsetConnect },
    )
    private val snapshotHandler = Handler(Looper.getMainLooper())
    private val periodicSnapshot = object : Runnable {
        override fun run() {
            if (player.isPlaying) {
                saveSnapshot("periodic")
                snapshotHandler.postDelayed(this, SNAPSHOT_INTERVAL_MS)
            }
        }
    }

    /** True once the player held a real queue in this engine instance. */
    private var hasLoadedQueue = false

    /** Latest master EQ switch; system effects are only announced while on. */
    private var soundEnabled = false

    var settings: PlaybackSettings = PlaybackSettings()
        private set

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            Log.d(
                TAG,
                "onMediaItemTransition reason=$reason index=${player.currentMediaItemIndex} " +
                    "id=${mediaItem?.mediaId} playWhenReady=${player.playWhenReady} " +
                    "isPlaying=${player.isPlaying} state=${player.playbackState} " +
                    "position=${player.currentPosition} duration=${player.duration}",
            )
            crossfadeController.onMediaItemTransition(reason)
            playTracker.onMediaItemTransition(
                newSongId = mediaItem?.trackerSongId(),
                newDurationMs = mediaItem?.trackerDurationMs() ?: 0L,
                reason = reason,
            )
            saveSnapshot("mediaItemTransition")
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Log.d(
                TAG,
                "onIsPlayingChanged isPlaying=$isPlaying playWhenReady=${player.playWhenReady} " +
                    "state=${player.playbackState} index=${player.currentMediaItemIndex} " +
                    "position=${player.currentPosition}",
            )
            crossfadeController.onPlaybackChanged(isPlaying)
            playTracker.onPlayingChanged(isPlaying)
            if (isPlaying) {
                systemAudioEffects.onSessionAvailable(player.audioSessionId)
            }
            snapshotHandler.removeCallbacks(periodicSnapshot)
            if (isPlaying) snapshotHandler.postDelayed(periodicSnapshot, SNAPSHOT_INTERVAL_MS)
            saveSnapshot("isPlaying=$isPlaying")
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            Log.d(
                TAG,
                "onPlayWhenReadyChanged playWhenReady=$playWhenReady reason=$reason " +
                    "state=${player.playbackState} isPlaying=${player.isPlaying}",
            )
            crossfadeController.onPlayWhenReadyChanged(playWhenReady, reason)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            Log.d(
                TAG,
                "onPlaybackStateChanged state=$playbackState isPlaying=${player.isPlaying} " +
                    "playWhenReady=${player.playWhenReady} index=${player.currentMediaItemIndex} " +
                    "position=${player.currentPosition}",
            )
            crossfadeController.onPlaybackStateChanged(playbackState)
            if (playbackState == Player.STATE_ENDED) {
                playTracker.onPlaybackEnded()
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            crossfadeController.onRepeatModeChanged()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            crossfadeController.onShuffleModeChanged()
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            crossfadeController.onPlaybackParametersChanged(playbackParameters)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            Log.d(
                TAG,
                "onPositionDiscontinuity reason=$reason oldIndex=${oldPosition.mediaItemIndex}" +
                    "@${oldPosition.positionMs} newIndex=${newPosition.mediaItemIndex}" +
                    "@${newPosition.positionMs} isPlaying=${player.isPlaying}",
            )
            crossfadeController.onDiscontinuity(
                reason = reason,
                oldIndex = oldPosition.mediaItemIndex,
                newIndex = newPosition.mediaItemIndex,
            )
            saveSnapshot("discontinuity reason=$reason")
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            val count = player.mediaItemCount
            Log.d(TAG, "onTimelineChanged reason=$reason count=$count")
            crossfadeController.onTimelineChanged(reason)
            if (count > 0) {
                hasLoadedQueue = true
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                    saveSnapshot("timeline playlist")
                }
            } else if (hasLoadedQueue) {
                // Queue only becomes empty by explicit removal/clear; persist the
                // empty state so an old snapshot is not resurrected. A fresh engine
                // that has not loaded anything never reaches this branch.
                hasLoadedQueue = false
                saveClearedSnapshot()
            }
        }

        override fun onVolumeChanged(volume: Float) {
            crossfadeController.onVolumeChanged(volume)
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            // Gapless diagnostics: confirms which audio format is decoded and
            // whether encoder delay/padding trimming metadata was parsed.
            for (group in tracks.groups) {
                if (group.type != C.TRACK_TYPE_AUDIO) continue
                for (i in 0 until group.length) {
                    if (!group.isTrackSelected(i)) continue
                    val format = group.getTrackFormat(i)
                    AudioPipelineDiagnostics.onSourceFormat(format)
                    Log.d(
                        TAG,
                        "onTracksChanged audio codec=${format.sampleMimeType} " +
                            "sampleRate=${format.sampleRate} channels=${format.channelCount} " +
                            "encoderDelay=${format.encoderDelay} encoderPadding=${format.encoderPadding} " +
                            "index=${player.currentMediaItemIndex} id=${player.currentMediaItem?.mediaId}",
                    )
                }
            }
        }
    }

    init {
        headsetResumeController.attach()
        activeDeck.player.addListener(listener)
        scope.launch {
            sortPreferences.observePlaybackSettings().collect(::applySettings)
        }
        // Output-profile resolution is process-wide and pushes effective
        // settings to both persistent decks without recreating processors.
        outputProfileController.applySink = ::applySoundSettings
        // Stats heartbeat: accrues listened time only while actually playing and
        // checkpoints every few seconds (see PlayTracker).
        scope.launch {
            while (isActive) {
                delay(STATS_TICK_MS)
                runCatching { playTracker.tick() }
            }
        }
    }

    /**
     * Both persistent decks receive every equalizer change, so the outgoing
     * and incoming tracks during a crossfade (and any track after a deck
     * swap) always share the same live EQ settings. Processors are never
     * rebuilt, so repeated transitions cannot accumulate processing chains.
     */
    private fun applySoundSettings(next: SoundIntelligenceSettings) {
        val normalized = next.normalized()
        soundEnabled = normalized.enabled
        // EQ off is a clean path: no DSP session is announced to system effects.
        systemAudioEffects.updateEnabled(settings.allowSystemSoundEffects && soundEnabled)
        activeDeck.equalizer.updateSettings(normalized)
        standbyDeck.equalizer.updateSettings(normalized)
        AudioPipelineDiagnostics.onProcessorActivity(
            active = normalized.enabled && !normalized.abBypass &&
                (!normalized.isNeutral() || normalized.graphic.limiterEnabled),
            detail = "mode=${normalized.activeMode} enabled=${normalized.enabled} ab=${normalized.abBypass} " +
                "limiter=${normalized.graphic.limiterEnabled}",
        )
        Log.d(
            TAG,
            "applyEqualizerSettings mode=${normalized.activeMode} enabled=${normalized.enabled} " +
                "ab=${normalized.abBypass} graphicPreset=${normalized.graphic.preset} " +
                "parametricFilters=${normalized.parametric.filters.size} " +
                "bass=${normalized.graphic.bassBoost} width=${normalized.graphic.soundstageWidth} " +
                "limiter=${normalized.graphic.limiterEnabled}",
        )
    }

    /**
     * Called by [CrossfadeController] at the end of the fade when the standby
     * deck takes over. Moves the session, audio focus, headset listener and
     * engine callbacks to the new active deck.
     */
    private fun handleDeckSwap(oldPlayer: ExoPlayer, newPlayer: ExoPlayer) {
        if (oldPlayer === newPlayer) return
        if (activeDeck.player !== oldPlayer || standbyDeck.player !== newPlayer) {
            Log.d(
                TAG,
                "handleDeckSwap ignored: unexpected decks active=${activeDeck.player} old=$oldPlayer new=$newPlayer",
            )
            return
        }
        val oldDeck = activeDeck
        val newDeck = standbyDeck
        activeDeck = newDeck
        standbyDeck = oldDeck
        runCatching { oldPlayer.setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false) }
        runCatching { newPlayer.setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true) }
        onSwapSessionPlayer?.invoke(oldPlayer, newPlayer)
        oldPlayer.removeListener(listener)
        newPlayer.addListener(listener)
        // Crossfade handoff: close the outgoing track's event once and make the
        // incoming track the active event from this moment (never double-count
        // the overlap window).
        val incoming = newPlayer.currentMediaItem
        playTracker.onCrossfadeHandoff(
            incomingSongId = incoming?.trackerSongId(),
            incomingDurationMs = incoming?.trackerDurationMs() ?: 0L,
        )
        headsetResumeController.onActivePlayerChanged()
        // Move any system-effect session to the promoted deck.
        systemAudioEffects.close()
        if (settings.allowSystemSoundEffects && newPlayer.audioSessionId > 0) {
            systemAudioEffects.onSessionAvailable(newPlayer.audioSessionId)
        }
        Log.d(
            TAG,
            "deckSwap oldIndex=${oldPlayer.currentMediaItemIndex} newIndex=${newPlayer.currentMediaItemIndex} " +
                "newPos=${newPlayer.currentPosition} state=${newPlayer.playbackState} " +
                "playWhenReady=${newPlayer.playWhenReady}",
        )
        saveSnapshot("deckSwap")
    }

    private fun applySettings(next: PlaybackSettings) {
        val normalized = next.normalized()
        if (normalized != settings) {
            Log.d(TAG, "applySettings $normalized (was $settings)")
            settings = normalized
        }
        systemAudioEffects.updateEnabled(normalized.allowSystemSoundEffects && soundEnabled)
        if (normalized.allowSystemSoundEffects && soundEnabled) {
            val sessionId = player.audioSessionId
            if (sessionId > 0 && player.playbackState != Player.STATE_IDLE) {
                systemAudioEffects.onSessionAvailable(sessionId)
            }
        }
        // Global transition rules: crossfade above Off overrides gapless and
        // blends the tracks; with crossfade Off, gapless On plays seamlessly
        // (native Media3 gapless) and gapless Off inserts a short gap.
        crossfadeController.setFadeSeconds(normalized.effectiveCrossfadeSeconds)
        crossfadeController.setGapless(normalized.gaplessEffective)
    }

    /**
     * Captures the current queue/track/position off the player state and hands
     * it to SortPreferences' serialized IO writer. Never blocks the main thread
     * (onTaskRemoved/release call this directly).
     */
    private fun saveSnapshot(source: String) {
        val snapshot = currentSnapshot()
        if (snapshot == null) {
            Log.d(TAG, "saveSnapshot($source) skipped: empty queue")
            return
        }
        Log.d(
            TAG,
            "saveSnapshot($source) index=${snapshot.currentIndex} pos=${snapshot.positionMs} " +
                "queue=${snapshot.queueIds.size}",
        )
        sortPreferences.enqueuePlaybackSnapshot(snapshot)
    }

    private fun saveClearedSnapshot() {
        val snapshot = PlaybackSnapshot(updatedAtMs = System.currentTimeMillis())
        Log.d(TAG, "saveSnapshot(cleared) queue emptied")
        sortPreferences.enqueuePlaybackSnapshot(snapshot)
    }

    private fun currentSnapshot(): PlaybackSnapshot? {
        val count = player.mediaItemCount
        if (count <= 0) return null
        val ids = ArrayList<Long>(count)
        for (i in 0 until count) {
            val id = player.getMediaItemAt(i).mediaId.toLongOrNull() ?: return null
            ids += id
        }
        if (ids.isEmpty()) return null
        val index = player.currentMediaItemIndex.coerceIn(0, ids.lastIndex)
        val rawPosition = player.currentPosition.coerceAtLeast(0L)
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        // At STATE_ENDED currentPosition sits on the duration; keep resumable.
        val position = if (duration != null) {
            rawPosition.coerceAtMost((duration - 1L).coerceAtLeast(0L))
        } else {
            rawPosition
        }
        val repeat = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        return PlaybackSnapshot(
            queueIds = ids,
            currentIndex = index,
            positionMs = position,
            repeatModeName = repeat.name,
            updatedAtMs = System.currentTimeMillis(),
            internalIds = true,
        )
    }

    /** Called when the task is swiped away; persist state before the service stops. */
    fun saveSnapshotForTaskRemoval() {
        Log.d(
            TAG,
            "saveSnapshotForTaskRemoval count=${player.mediaItemCount} " +
                "index=${player.currentMediaItemIndex} pos=${player.currentPosition} " +
                "playing=${player.isPlaying}",
        )
        snapshotHandler.removeCallbacks(periodicSnapshot)
        saveSnapshot("taskRemoved")
    }

    fun release() {
        Log.d(
            TAG,
            "release count=${player.mediaItemCount} index=${player.currentMediaItemIndex} " +
                "pos=${player.currentPosition}",
        )
        snapshotHandler.removeCallbacks(periodicSnapshot)
        // Hand the final state to the app-wide IO writer before tearing down.
        saveSnapshot("release")
        playTracker.onStopped()
        systemAudioEffects.close()
        scope.cancel()
        outputProfileController.applySink = null
        player.removeListener(listener)
        headsetResumeController.release()
        crossfadeController.release()
        activeDeck.player.release()
        standbyDeck.player.release()
    }

    private companion object {
        const val TAG = "RythmPlayback"
        const val SNAPSHOT_INTERVAL_MS = 5_000L
        const val STATS_TICK_MS = 1_000L
    }
}

/**
 * Buffering spec that keeps the next playlist item ready for gapless playback:
 * large buffer window plus time-based prioritisation.
 */
internal fun gaplessLoadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
    .setBufferDurationsMs(
        /* minBufferMs = */ 50_000,
        /* maxBufferMs = */ 100_000,
        /* bufferForPlaybackMs = */ 1_000,
        /* bufferForPlaybackAfterRebufferMs = */ 1_500,
    )
    .setPrioritizeTimeOverSizeThresholds(true)
    .build()

/**
 * Small low-latency buffer for the outgoing crossfade tail so the secondary
 * player starts within a few frames instead of waiting for a large buffer.
 */
internal fun fadeLoadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
    .setBufferDurationsMs(
        /* minBufferMs = */ 1_000,
        /* maxBufferMs = */ 3_000,
        /* bufferForPlaybackMs = */ 100,
        /* bufferForPlaybackAfterRebufferMs = */ 250,
    )
    .setPrioritizeTimeOverSizeThresholds(true)
    .build()

