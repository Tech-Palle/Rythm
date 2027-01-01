package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Active equalizer mode. Exactly one mode is active; both keep their own saved settings. */
@Serializable
enum class EqMode { GRAPHIC, PARAMETRIC }

/** RBJ biquad filter types supported by the parametric mode. */
@Serializable
enum class ParametricFilterType {
    PEAKING, LOW_SHELF, HIGH_SHELF, NOTCH;
}

/** One parametric filter; all values are normalized on read/write. */
@Serializable
data class ParametricFilter(
    val enabled: Boolean = true,
    val type: ParametricFilterType = ParametricFilterType.PEAKING,
    val frequencyHz: Float = 1000f,
    val gainDb: Float = 0f,
    val q: Float = 1.41f,
    val label: String = "",
) {
    fun normalized(): ParametricFilter = ParametricFilter(
        enabled = enabled,
        type = runCatching { ParametricFilterType.valueOf(type.name) }
            .getOrDefault(ParametricFilterType.PEAKING),
        frequencyHz = normalizeFrequency(frequencyHz),
        gainDb = normalizeGain(gainDb),
        q = normalizeQ(q),
        label = label.take(MAX_LABEL_CHARS),
    )

    companion object {
        const val MIN_FREQUENCY_HZ = 20f
        const val MAX_FREQUENCY_HZ = 20_000f
        const val NYQUIST_FRACTION = 0.45f
        const val MIN_GAIN_DB = -12f
        const val MAX_GAIN_DB = 12f
        const val MIN_Q = 0.1f
        // Raised from 10 so AutoEq narrow notches (NOTCH_DEFAULT_Q = 30) are
        // preserved on import and manual Q up to 30 is accepted (F-09).
        const val MAX_Q = 30f
        const val DEFAULT_Q = 1.41f
        const val NOTCH_DEFAULT_Q = 30f
        const val MAX_LABEL_CHARS = 48

        fun normalizeFrequency(hz: Float): Float {
            if (hz.isNaN() || hz.isInfinite()) return 1000f
            return hz.coerceIn(MIN_FREQUENCY_HZ, MAX_FREQUENCY_HZ)
        }

        /** Per-stream clamp: a 44.1 kHz stream can never receive a frequency above 19.8 kHz. */
        fun effectiveFrequency(hz: Float, sampleRate: Int): Float {
            val safeRate = sampleRate.coerceAtLeast(8_000)
            val ceiling = minOf(MAX_FREQUENCY_HZ, safeRate * NYQUIST_FRACTION)
            return normalizeFrequency(hz).coerceAtMost(ceiling)
        }

        fun normalizeGain(db: Float): Float {
            if (db.isNaN() || db.isInfinite()) return 0f
            return (db.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) * 10f).roundToInt() / 10f
        }

        fun normalizeQ(q: Float): Float {
            if (q.isNaN() || q.isInfinite()) return DEFAULT_Q
            return (q.coerceIn(MIN_Q, MAX_Q) * 100f).roundToInt() / 100f
        }
    }
}

/**
 * Saved parametric state. The three preamp values are deliberately separate:
 * - [profilePreampDb] comes from an imported profile's `Preamp:` line,
 * - [userPreampDb] is the user's own manual preamp (accepted as set),
 * - automatic safety headroom is always derived from the response, so the
 *   total preamp is profile + user + safety headroom. [autoHeadroomEnabled]
 *   is kept for schema compatibility and always normalizes to true.
 */
@Serializable
data class ParametricSettings(
    val filters: List<ParametricFilter> = ParametricSettings.defaultFilters(),
    val profilePreampDb: Float = 0f,
    val userPreampDb: Float = 0f,
    val autoHeadroomEnabled: Boolean = true,
    val profileName: String? = null,
    val profileSource: String? = null,
) {
    fun normalized(): ParametricSettings {
        val clean = ArrayList<ParametricFilter>(minOf(filters.size, MAX_FILTER_COUNT))
        for (filter in filters.take(MAX_FILTER_COUNT)) clean += filter.normalized()
        return ParametricSettings(
            filters = clean,
            profilePreampDb = normalizePreamp(profilePreampDb, PROFILE_PREAMP_MIN_DB, PROFILE_PREAMP_MAX_DB),
            userPreampDb = normalizePreamp(userPreampDb, USER_PREAMP_MIN_DB, USER_PREAMP_MAX_DB),
            autoHeadroomEnabled = true,
            profileName = profileName?.take(MAX_LABEL_CHARS)?.ifBlank { null },
            profileSource = profileSource?.take(MAX_LABEL_CHARS)?.ifBlank { null },
        )
    }

    fun withFilter(index: Int, update: (ParametricFilter) -> ParametricFilter): ParametricSettings {
        val base = normalized()
        if (index !in base.filters.indices) return base
        val next = base.filters.toMutableList()
        next[index] = update(next[index]).normalized()
        return base.copy(filters = next)
    }

    fun addFilter(filter: ParametricFilter = ParametricFilter()): ParametricSettings {
        val base = normalized()
        if (base.filters.size >= MAX_FILTER_COUNT) return base
        return base.copy(filters = base.filters + filter.normalized())
    }

    fun removeFilter(index: Int): ParametricSettings {
        val base = normalized()
        if (index !in base.filters.indices) return base
        return base.copy(filters = base.filters.filterIndexed { i, _ -> i != index })
    }

    fun withUserPreamp(db: Float): ParametricSettings =
        normalized().copy(userPreampDb = normalizePreamp(db, USER_PREAMP_MIN_DB, USER_PREAMP_MAX_DB))

    fun withAutoHeadroom(enabled: Boolean): ParametricSettings =
        normalized().copy(autoHeadroomEnabled = enabled)

    fun withProfileAttribution(name: String?, source: String?): ParametricSettings =
        normalized().copy(
            profileName = name?.take(MAX_LABEL_CHARS)?.ifBlank { null },
            profileSource = source?.take(MAX_LABEL_CHARS)?.ifBlank { null },
        )

    fun reset(): ParametricSettings = ParametricSettings()

    companion object {
        const val MAX_FILTER_COUNT = 10
        const val MIN_FILTER_COUNT = 10
        /** Shared preview/sample-rate constant for graph and neutrality checks. */
        const val PREVIEW_SAMPLE_RATE = 48_000
        const val HEADROOM_GRID_POINTS = 2048
        const val HEADROOM_MIN_DB = -24f
        const val PROFILE_PREAMP_MIN_DB = -24f
        const val PROFILE_PREAMP_MAX_DB = 12f
        const val USER_PREAMP_MIN_DB = -24f
        const val USER_PREAMP_MAX_DB = 12f
        const val PREAMP_STEP_DB = 0.5f
        const val MAX_LABEL_CHARS = 64
        /** A combined peak above +0.5 dB (headroom exhausted) can still clip. */
        const val CLIP_WARNING_THRESHOLD_DB = 0.5f

        fun defaultFilters(): List<ParametricFilter> =
            EqualizerSettings.BAND_FREQUENCIES.map { hz ->
                ParametricFilter(
                    enabled = true,
                    type = ParametricFilterType.PEAKING,
                    frequencyHz = hz,
                    gainDb = 0f,
                    q = ParametricFilter.DEFAULT_Q,
                )
            }

        /** Imported AutoEq preamps use 0.1 dB resolution, so store 0.1 dB steps. */
        fun normalizePreamp(db: Float, min: Float, max: Float): Float {
            if (db.isNaN() || db.isInfinite()) return 0f
            val clamped = db.coerceIn(min, max)
            return (clamped * 10f).roundToInt() / 10f
        }

        /** Linear amplitude of a dB preamp. */
        fun preampLinear(db: Float): Float =
            10.0.pow(db.coerceIn(-48f, 24f).toDouble() / 20.0).toFloat()
    }
}

/** Result of the automatic safety-headroom calculation for one sample rate. */
data class AutoHeadroom(
    val peakResponseDb: Float,
    val profilePreampDb: Float,
    val userPreampDb: Float,
    val autoHeadroomDb: Float,
    val totalPreampDb: Float,
    val combinedPeakDb: Float,
    val clipWarning: Boolean,
) {
    companion object {
        val NEUTRAL = AutoHeadroom(0f, 0f, 0f, 0f, 0f, 0f, false)
    }
}
