package com.techpalle.rythm.domain

import kotlin.math.roundToInt

/**
 * Settings > Playback, persisted in DataStore and observed directly by
 * PlaybackService so changes take effect even when the UI is closed.
 */
data class PlaybackSettings(
    val gapless: Boolean = DEFAULT_GAPLESS,
    val crossfadeSeconds: Float = DEFAULT_CROSSFADE_SECONDS,
    val resumeOnHeadsetConnect: Boolean = false,
    val resumeOnAppOpen: Boolean = false,
    /** Let installed system audio effects attach to Rythm's audio session. */
    val allowSystemSoundEffects: Boolean = DEFAULT_ALLOW_SYSTEM_SOUND_EFFECTS,
) {
    /** Normalized crossfade duration (0 = off). */
    val effectiveCrossfadeSeconds: Float get() = normalizeCrossfadeSeconds(crossfadeSeconds)

    /** True when a crossfade length above Off is selected. */
    val crossfadeActive: Boolean get() = effectiveCrossfadeSeconds > 0f

    /**
     * Gapless is only active when the user enabled it and crossfade is Off.
     * Crossfade takes precedence at the track boundary; the user's gapless
     * choice is kept and becomes active again when crossfade returns to Off.
     */
    val gaplessEffective: Boolean get() = gapless && !crossfadeActive

    /** True when a short pause belongs between tracks (gapless and crossfade both Off). */
    val gapEffective: Boolean get() = !gapless && !crossfadeActive

    fun normalized(): PlaybackSettings = copy(
        crossfadeSeconds = normalizeCrossfadeSeconds(crossfadeSeconds),
    )

    companion object {
        const val DEFAULT_GAPLESS = true
        const val DEFAULT_ALLOW_SYSTEM_SOUND_EFFECTS = true
        const val DEFAULT_CROSSFADE_SECONDS = 0f
        const val MAX_CROSSFADE_SECONDS = 12f
        const val CROSSFADE_STEP_SECONDS = 0.5f
        /** Crossfade sheet presets: Off, 2s, 4s, 6s, 8s, 12s. */
        val CROSSFADE_PRESETS: List<Float> = listOf(0f, 2f, 4f, 6f, 8f, 12f)

        fun normalizeCrossfadeSeconds(seconds: Float): Float {
            if (seconds.isNaN() || seconds.isInfinite()) return DEFAULT_CROSSFADE_SECONDS
            val clamped = seconds.coerceIn(0f, MAX_CROSSFADE_SECONDS)
            val steps = (clamped / CROSSFADE_STEP_SECONDS).roundToInt()
            return (steps * CROSSFADE_STEP_SECONDS).coerceIn(0f, MAX_CROSSFADE_SECONDS)
        }

        fun formatSeconds(seconds: Float): String = "%.1fs".format(normalizeCrossfadeSeconds(seconds))
    }
}
