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
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.PlaybackSettings
import com.techpalle.rythm.domain.PlaybackSnapshot
import com.techpalle.rythm.domain.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Owns the real ExoPlayer instances and bridges persisted PlaybackSettings to
 * them. PlaybackService exposes [player] to MediaSession; settings are observed
 * directly from DataStore so changes apply immediately even with no UI open.
 */
class PlaybackEngine(
    context: Context,
    private val sortPreferences: SortPreferences,
) {
    private val appContext = context.applicationContext
    val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    /**
     * Authoritative player bound to MediaSession (notification, UI, audio
     * focus). Built with a large gapless buffer window and the whole queue as
     * one playlist so auto-advance never stops/re-prepares the player.
     */
    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
        .setHandleAudioBecomingNoisy(true)
        .setLoadControl(gaplessLoadControl())
        .build()

    /**
     * Secondary player used only for the outgoing track during a crossfade.
     * Small playback buffer so the tail starts immediately; never takes audio
     * focus away from the main player.
     */
    private val fadePlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false)
        .setHandleAudioBecomingNoisy(false)
        .setLoadControl(fadeLoadControl())
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val crossfadeController = CrossfadeController(player, fadePlayer)
    private val headsetResumeController = HeadsetResumeController(
        context = appContext,
        player = player,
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
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            crossfadeController.onRepeatModeChanged()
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
        player.addListener(listener)
        scope.launch {
            sortPreferences.observePlaybackSettings().collect(::applySettings)
        }
    }

    private fun applySettings(next: PlaybackSettings) {
        val normalized = next.normalized()
        if (normalized != settings) {
            Log.d(TAG, "applySettings $normalized (was $settings)")
            settings = normalized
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
        scope.cancel()
        player.removeListener(listener)
        headsetResumeController.release()
        crossfadeController.release()
        player.release()
        fadePlayer.release()
    }

    private companion object {
        const val TAG = "RythmPlayback"
        const val SNAPSHOT_INTERVAL_MS = 5_000L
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
