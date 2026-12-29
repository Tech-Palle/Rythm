package com.techpalle.rythm.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure transition math shared by the playback engine and the crossfade picker UI.
 *
 * The audio engine renders crossfades with two independent decks: the outgoing
 * deck keeps playing to its natural end while the incoming deck starts at its
 * beginning. Both envelopes are functions of the decoded sample position (the
 * audio clock), scheduled ahead of time and applied by the audio pipeline. No
 * wall-clock volume tweening is used.
 */
object CrossfadeLogic {

    /** How early the incoming deck starts preparing before the planned fade. */
    const val PREPARE_LEAD_MS = 5_000L

    /** How early the outgoing sample-clock fade schedule is armed. Must exceed
     * the sink's processed-ahead buffer so no unity frames slip past the ramp. */
    const val ARM_LEAD_MS = 1_500L

    /** If the plan is armed later than [ARM_LEAD_MS] before the fade, the fade
     * start moves this far past the current position so it is still fully in
     * the future when the audio pipeline reaches it. */
    const val LATE_ARM_LEAD_MS = 1_000L

    /** Incoming playback starts a hair before the outgoing ramp so scheduling
     * jitter cannot make the incoming deck arrive late. */
    const val TRIGGER_LEAD_MS = 15L

    /** Shortest crossfade worth performing; shorter tails fall back to Media3's
     * native gapless/gap handling with no dip. */
    const val MIN_CROSSFADE_MS = 300L

    /** Keep the ramps clear of the exact end of either track. */
    const val END_MARGIN_MS = 100L

    /** Pause between tracks when both crossfade and gapless are Off. */
    const val GAP_MS = 250L

    data class DualFadePlan(
        val fadeStartPositionMs: Long,
        val fadeDurationMs: Long,
        val triggerPositionMs: Long,
    ) {
        val fadeEndPositionMs: Long get() = fadeStartPositionMs + fadeDurationMs
    }

    /** Only fade when there is a next track, a positive duration and overlap. */
    fun canStartFade(
        durationMs: Long,
        fadeMs: Long,
        hasNext: Boolean,
        playWhenReady: Boolean,
    ): Boolean = fadeMs > 0L && playWhenReady && hasNext && durationMs > fadeMs

    fun fadeStartPositionMs(durationMs: Long, fadeMs: Long): Long =
        (durationMs - fadeMs).coerceAtLeast(0L)

    /** Where the look-ahead scheduler starts preparing the incoming deck. */
    fun prepareStartPositionMs(fadeStartMs: Long): Long =
        (fadeStartMs - PREPARE_LEAD_MS).coerceAtLeast(0L)

    /** Where the sample-clock fade schedules are armed. */
    fun armStartPositionMs(fadeStartMs: Long): Long =
        (fadeStartMs - ARM_LEAD_MS).coerceAtLeast(0L)

    /**
     * Fade duration actually available once the overlap begins. Normally equals
     * [fadeMs]; it shrinks when the outgoing tail or the incoming track is
     * shorter, so both ramps finish inside the audio. A null [incomingDurationMs]
     * means unknown duration and is not used as a cap.
     */
    fun effectiveFadeMs(
        fadeMs: Long,
        outgoingRemainingMs: Long,
        incomingDurationMs: Long? = null,
        endMarginMs: Long = END_MARGIN_MS,
    ): Long {
        if (fadeMs <= 0L) return 0L
        val outgoing = (outgoingRemainingMs - endMarginMs).coerceAtLeast(0L)
        var result = fadeMs.coerceAtMost(outgoing)
        if (incomingDurationMs != null) {
            val incoming = (incomingDurationMs - endMarginMs).coerceAtLeast(0L)
            result = result.coerceAtMost(incoming)
        }
        return result.coerceAtLeast(0L)
    }

    /**
     * Plans a dual-deck sample-clock fade at the moment the schedules are armed.
     *
     * - Normal case: fade starts at [fadeStartPositionMs] and lasts [requestedFadeMs].
     * - Late case (position already inside the arm window): the fade is pushed
     *   forward just enough to stay in the future and shrunk to fit, or skipped
     *   entirely when less than [minFadeMs] remains.
     * - Unknown/zero outgoing duration returns null; zero outgoing or incoming
     *   duration produces no plan; a null [incomingDurationMs] is treated as
     *   long enough (unknown duration).
     */
    fun planDualFade(
        positionMs: Long,
        outgoingDurationMs: Long,
        incomingDurationMs: Long?,
        requestedFadeMs: Long,
        lateArmLeadMs: Long = LATE_ARM_LEAD_MS,
        minFadeMs: Long = MIN_CROSSFADE_MS,
        endMarginMs: Long = END_MARGIN_MS,
    ): DualFadePlan? {
        if (requestedFadeMs <= 0L || outgoingDurationMs <= 0L || positionMs < 0L) return null
        if (incomingDurationMs != null && incomingDurationMs <= 0L) return null
        val desiredStart = fadeStartPositionMs(outgoingDurationMs, requestedFadeMs)
        val normalArm = positionMs <= (desiredStart - ARM_LEAD_MS)
        val start = if (normalArm) {
            desiredStart
        } else {
            maxOf(desiredStart, positionMs + lateArmLeadMs.coerceAtLeast(0L))
        }
        if (start >= outgoingDurationMs) return null
        val remaining = outgoingDurationMs - start
        val duration = effectiveFadeMs(
            fadeMs = requestedFadeMs,
            outgoingRemainingMs = remaining,
            incomingDurationMs = incomingDurationMs,
            endMarginMs = endMarginMs,
        )
        if (duration < minFadeMs) return null
        return DualFadePlan(
            fadeStartPositionMs = start,
            fadeDurationMs = duration,
            triggerPositionMs = (start - TRIGGER_LEAD_MS).coerceAtLeast(0L),
        )
    }

    /**
     * Timeline index the incoming track should start at for the current repeat
     * mode, or -1 when there is no next track. Used by tests and as the
     * deterministic fallback when shuffle is off.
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

    /** Smooth S-curve used by both ramps and the picker visual. */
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

    /** Fade-out progress of a deck tail when a manual fade is used. */
    fun positionProgress(positionMs: Long, startMs: Long, endMs: Long): Float {
        val span = endMs - startMs
        if (span <= 0L) return 1f
        return ((positionMs - startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Extends a coarse player position reading between updates. ExoPlayer refreshes
 * the position it reports in steps of up to ~250 ms on some devices.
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
