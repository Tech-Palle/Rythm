package com.techpalle.rythm.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Pure transition math shared by the playback engine and the crossfade picker UI. */
object CrossfadeLogic {

    /** The muted outgoing tail starts lining up with the session player this long before the fade. */
    const val ALIGN_LEAD_MS = 2_500L

    /** The tail is prepared this long before the align window opens. */
    const val PREPARE_LEAD_MS = 3_000L

    /** The tail starts this far ahead of the session so a small speed nudge can level it. */
    const val HEAD_START_MS = 120L

    /** Positions this close are the same moment of the song; the handoff is inaudible. */
    const val ALIGN_TOLERANCE_MS = 15L

    /** At the last handoff point a slightly larger gap still takes over. */
    const val LATE_ALIGN_TOLERANCE_MS = 30L

    /** The furthest the muted tail speed moves from normal while catching up. */
    const val MAX_NUDGE = 0.15f

    /** The nudge closes the gap over about this long. */
    const val NUDGE_HORIZON_MS = 700f

    /** A lined-up tail takes over no sooner than this before the fade starts. */
    const val HANDOFF_EARLY_MS = 400L

    /** The least fade the tail waits for after the usual handoff point. */
    const val MIN_OUT_MS = 1_500L

    /** With no outgoing tail, the next song still fades in over this long. */
    const val QUICK_FADE_IN_MS = 400L

    /** Pause between tracks when both crossfade and gapless are Off. */
    const val GAP_MS = 250L

    /** Only fade when there is a next track and the current one is longer than the overlap. */
    fun canStartFade(
        durationMs: Long,
        fadeMs: Long,
        hasNext: Boolean,
        playWhenReady: Boolean,
    ): Boolean = fadeMs > 0L && playWhenReady && hasNext && durationMs > fadeMs

    fun fadeStartPositionMs(durationMs: Long, fadeMs: Long): Long =
        (durationMs - fadeMs).coerceAtLeast(0L)

    /**
     * Fade duration actually available once the overlap really begins.
     * Normally equals [fadeMs]; it shrinks when the outgoing tail has less
     * remaining audio or the incoming track ends earlier, so the ramp always
     * completes with the audio instead of cutting off abruptly.
     */
    fun effectiveFadeMs(
        fadeMs: Long,
        outgoingRemainingMs: Long,
        incomingRemainingMs: Long,
    ): Long {
        if (fadeMs <= 0L) return 0L
        val outgoing = outgoingRemainingMs.coerceAtLeast(0L)
        val incoming = incomingRemainingMs.coerceAtLeast(0L)
        return fadeMs.coerceAtMost(outgoing).coerceAtMost(incoming).coerceAtLeast(0L)
    }

    /**
     * A preloaded outgoing tail is only reused when its start position is
     * aligned tightly with where the main player was muted.
     */
    fun canReusePreload(positionMs: Long, preloadStartMs: Long, toleranceMs: Long): Boolean {
        if (preloadStartMs < 0L || toleranceMs < 0L) return false
        val delta = positionMs - preloadStartMs
        return delta in 0L..toleranceMs
    }

    /**
     * Timeline index the incoming track should start at for the current
     * repeat mode, or -1 when there is no next track.
     */
    fun nextTransitionIndex(
        currentIndex: Int,
        itemCount: Int,
        repeatMode: RepeatMode,
    ): Int {
        if (currentIndex < 0 || itemCount <= 0 || currentIndex >= itemCount) return -1
        if (repeatMode == RepeatMode.ONE) return currentIndex
        return when {
            currentIndex + 1 < itemCount -> currentIndex + 1
            repeatMode == RepeatMode.ALL -> 0
            else -> -1
        }
    }

    fun normalizedProgress(elapsedMs: Long, fadeMs: Long): Float =
        if (fadeMs <= 0L) 1f else (elapsedMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)

    /** Smooth S-curve used by both the player ramp and the picker visual. */
    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /**
     * Equal-power fade curves with smoothstep timing. Incoming + outgoing
     * squared sums to 1 at every instant, so blending two uncorrelated tracks
     * keeps constant perceived loudness instead of dipping in the middle.
     */
    fun incomingVolume(progress: Float): Float {
        val eased = smoothstep(progress)
        return sin(eased * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
    }

    fun outgoingVolume(progress: Float): Float {
        val eased = smoothstep(progress)
        return cos(eased * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
    }

    /** Position where the muted tail begins lining up with the session player. */
    fun alignStartPositionMs(fadeStartMs: Long): Long =
        (fadeStartMs - ALIGN_LEAD_MS).coerceAtLeast(0L)

    /** Position before which the tail should be prepared and buffered. */
    fun prepareStartPositionMs(alignStartMs: Long): Long =
        (alignStartMs - PREPARE_LEAD_MS).coerceAtLeast(0L)

    /** Where the muted tail starts so it can be nudged level with the session player. */
    fun tailStartPositionMs(alignStartMs: Long, currentPositionMs: Long): Long =
        maxOf(alignStartMs, currentPositionMs.coerceAtLeast(0L)) + HEAD_START_MS

    /** First position the aligned tail may take over: just before the fade starts. */
    fun earliestHandoffPositionMs(fadeStartMs: Long, fadeMs: Long): Long {
        val early = minOf(HANDOFF_EARLY_MS, (fadeMs / 2).coerceAtLeast(0L))
        return (fadeStartMs - early).coerceAtLeast(0L)
    }

    /** Last position the tail may take over and still leave a useful fade. */
    fun latestHandoffPositionMs(durationMs: Long, fadeMs: Long): Long {
        val minFade = minOf(fadeMs, MIN_OUT_MS)
        return (durationMs - minFade).coerceAtLeast(0L)
    }

    /**
     * Muted tail speed while it lines up: a tail [deltaMs] ahead of the
     * session player slows down, one behind speeds up, by what closes the gap
     * over [NUDGE_HORIZON_MS] (clamped to [MAX_NUDGE]).
     */
    fun nudgedSpeed(baseSpeed: Float, deltaMs: Long): Float {
        if (abs(deltaMs) <= ALIGN_TOLERANCE_MS) return baseSpeed
        val correction = (-deltaMs / NUDGE_HORIZON_MS).coerceIn(-MAX_NUDGE, MAX_NUDGE)
        return baseSpeed * (1f + correction)
    }

    fun isAligned(deltaMs: Long, toleranceMs: Long = ALIGN_TOLERANCE_MS): Boolean =
        abs(deltaMs) <= toleranceMs

    /**
     * Global transition rules: crossfade above Off replaces both gapless and
     * the short gap. When crossfade is Off and gapless is Off, Media3 pauses
     * at the end of the song for [GAP_MS] before the next one starts. Gapless
     * (crossfade Off) never pauses between tracks. Repeat-one stays seamless.
     */
    fun gapPauseAtEnd(
        gaplessActive: Boolean,
        fadeMs: Long,
        hasNext: Boolean,
        repeatOne: Boolean,
    ): Boolean = !gaplessActive && fadeMs <= 0L && hasNext && !repeatOne

    /** Fade-out progress of the session player's own tail during a fallback fade. */
    fun positionProgress(positionMs: Long, startMs: Long, endMs: Long): Float {
        val span = endMs - startMs
        if (span <= 0L) return 1f
        return ((positionMs - startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Extends a coarse player position reading between updates. ExoPlayer refreshes
 * the position it reports in steps of up to ~250 ms on some devices; comparing
 * two players without extending their readings would make alignment jumpy.
 */
class PositionAnchor {
    private var lastPositionMs = Long.MIN_VALUE
    private var movedAtMs = 0L

    fun reset() {
        lastPositionMs = Long.MIN_VALUE
        movedAtMs = 0L
    }

    fun estimate(positionMs: Long, nowMs: Long, speed: Float): Long {
        if (positionMs != lastPositionMs) {
            lastPositionMs = positionMs
            movedAtMs = nowMs
        }
        if (lastPositionMs == Long.MIN_VALUE) return positionMs.coerceAtLeast(0L)
        return (lastPositionMs + ((nowMs - movedAtMs) * speed).toLong()).coerceAtLeast(0L)
    }
}
