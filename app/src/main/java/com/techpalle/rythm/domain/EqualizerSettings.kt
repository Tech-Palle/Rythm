package com.techpalle.rythm.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Presets of the 10-band graphic equalizer. Values are in dB for the bands
 * 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz. [CUSTOM] has no fixed curve
 * and keeps the user's current band values.
 */
@Serializable
enum class EqPreset(val bands: List<Float>?) {
    FLAT(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    WARM_STUDIO(listOf(4f, 3f, 2f, 1f, 0f, 0f, 1f, 2f, 3f, 2f)),
    // Softened from [8, 7, 5, 2.5, ...] so the max band boost is ~+6 dB and the
    // low-to-mid spread stays near 12 dB peak but the K-weighted loudness gain
    // is modest; the loudness trim + limiter handle the rest.
    BASS_BOOST(listOf(5.5f, 5f, 3.5f, 2f, 0f, 0f, 0.5f, 1f, 1f, 0.5f)),
    VOCAL(listOf(-2f, -1.5f, 0f, 1.5f, 3f, 4.5f, 4f, 2.5f, 1f, 0f)),
    ACOUSTIC(listOf(2.5f, 2f, 1f, 0.5f, 1f, 1.5f, 2.5f, 3f, 3.5f, 2f)),
    CUSTOM(null),
}

/**
 * Complete user state of the equalizer. Persisted as JSON in DataStore and
 * pushed to both playback decks' DSP processors. Every value is normalized on
 * write and on read so corrupt or out-of-range stored data falls back safely.
 *
 * Tone mapping (shared with the DSP and the frequency-response preview):
 * - Bass boost 0..100 % maps linearly to 0..+8 dB on a 100 Hz low shelf.
 * - Soundstage width 0..100 % is a mid/side side-gain: 20 % is neutral
 *   (side gain 1.0, original stereo image), 0 % narrows (side gain 0.5) and
 *   100 % widens (side gain 1.8). Mid is never changed.
 * - Preamp -24..+12 dB maps to linear amplitude 10^(dB/20).
 */
@Serializable
data class EqualizerSettings(
    val enabled: Boolean = true,
    val bands: List<Float> = DEFAULT_BANDS,
    val preset: EqPreset = EqPreset.FLAT,
    /** Bass boost in percent, 0..100. */
    val bassBoost: Float = DEFAULT_BASS_BOOST,
    /** Soundstage width in percent, 0..100. */
    val soundstageWidth: Float = DEFAULT_SOUNDSTAGE_WIDTH,
    /** Preamp gain in dB, -24..+12 in 0.5 dB steps. */
    val preampDb: Float = DEFAULT_PREAMP_DB,
    val limiterEnabled: Boolean = true,
) {
    /** Returns a safe, clamped and step-snapped copy with a consistent preset. */
    fun normalized(): EqualizerSettings {
        val cleanBands = ArrayList<Float>(BAND_COUNT)
        for (index in 0 until BAND_COUNT) {
            cleanBands.add(normalizeBand(bands.getOrNull(index) ?: 0f))
        }
        val cleanPreset = when {
            preset == EqPreset.CUSTOM -> EqPreset.CUSTOM
            cleanBands == preset.bands -> preset
            else -> EqPreset.CUSTOM
        }
        return EqualizerSettings(
            enabled = enabled,
            bands = cleanBands,
            preset = cleanPreset,
            bassBoost = normalizePercent(bassBoost, DEFAULT_BASS_BOOST),
            soundstageWidth = normalizePercent(soundstageWidth, DEFAULT_SOUNDSTAGE_WIDTH),
            preampDb = normalizePreamp(preampDb),
            limiterEnabled = limiterEnabled,
        )
    }

    /** Changes one band; any manual band edit switches the selection to Custom. */
    fun withBand(index: Int, db: Float): EqualizerSettings {
        if (index !in 0 until BAND_COUNT) return normalized()
        val base = normalized()
        val nextBands = base.bands.toMutableList()
        nextBands[index] = normalizeBand(db)
        return base.copy(bands = nextBands, preset = EqPreset.CUSTOM).normalized()
    }

    /** Selects a preset; Custom keeps the current band values. */
    fun selectPreset(selected: EqPreset): EqualizerSettings {
        val base = normalized()
        return if (selected.bands == null) {
            base.copy(preset = EqPreset.CUSTOM)
        } else {
            base.copy(bands = selected.bands, preset = selected).normalized()
        }
    }

    /** Reset Flat: all ten bands to 0 dB and Flat selected. */
    fun resetFlat(): EqualizerSettings = normalized().copy(
        bands = DEFAULT_BANDS,
        preset = EqPreset.FLAT,
    )

    fun withEnabled(value: Boolean): EqualizerSettings = normalized().copy(enabled = value)

    fun withBassBoost(percent: Float): EqualizerSettings =
        normalized().copy(bassBoost = normalizePercent(percent, DEFAULT_BASS_BOOST))

    fun withSoundstageWidth(percent: Float): EqualizerSettings =
        normalized().copy(soundstageWidth = normalizePercent(percent, DEFAULT_SOUNDSTAGE_WIDTH))

    fun withPreampDb(db: Float): EqualizerSettings =
        normalized().copy(preampDb = normalizePreamp(db))

    fun withLimiterEnabled(value: Boolean): EqualizerSettings =
        normalized().copy(limiterEnabled = value)

    companion object {
        const val BAND_COUNT = 10
        const val BAND_MIN_DB = -12f
        const val BAND_MAX_DB = 12f
        const val BAND_STEP_DB = 0.5f
        // Flat must be flat: the bass shelf defaults to neutral (0 %). Users
        // who explicitly raised it keep their saved value; this default only
        // affects fresh installs / missing keys.
        const val DEFAULT_BASS_BOOST = 0f
        const val DEFAULT_SOUNDSTAGE_WIDTH = 20f
        const val PREAMP_MIN_DB = -24f
        const val PREAMP_MAX_DB = 12f
        const val PREAMP_STEP_DB = 0.5f
        const val DEFAULT_PREAMP_DB = 0f
        /** Maximum low-shelf boost at 100 % bass boost. */
        const val BASS_MAX_DB = 8f
        /** Neutral soundstage width percent: reproduces the original stereo image. */
        const val NEUTRAL_SOUNDSTAGE_WIDTH = 20f
        const val MIN_SIDE_GAIN = 0.5f
        const val MAX_SIDE_GAIN = 1.8f
        /** Output limiter ceiling in dBFS. */
        const val LIMITER_CEILING_DB = -1f

        val DEFAULT_BANDS: List<Float> = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val BAND_FREQUENCIES: List<Float> =
            listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

        fun normalizeBand(db: Float): Float {
            if (db.isNaN() || db.isInfinite()) return 0f
            val clamped = db.coerceIn(BAND_MIN_DB, BAND_MAX_DB)
            val steps = (clamped / BAND_STEP_DB).roundToInt()
            return (steps * BAND_STEP_DB).coerceIn(BAND_MIN_DB, BAND_MAX_DB)
        }

        fun normalizePreamp(db: Float): Float {
            if (db.isNaN() || db.isInfinite()) return DEFAULT_PREAMP_DB
            val clamped = db.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB)
            val steps = (clamped / PREAMP_STEP_DB).roundToInt()
            return (steps * PREAMP_STEP_DB).coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB)
        }

        fun normalizePercent(value: Float, fallback: Float): Float {
            if (value.isNaN() || value.isInfinite()) return fallback
            return value.coerceIn(0f, 100f).roundToInt().toFloat()
        }

        /** Linear preamp amplitude for a dB value: 10^(dB/20). */
        fun preampLinearFor(db: Float): Float {
            val clamped = if (db.isNaN() || db.isInfinite()) 0f else db.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB)
            return 10.0.pow(clamped / 20.0).toFloat()
        }

        /** Bass boost low-shelf gain in dB at a given percent (0..100 -> 0..+8 dB). */
        fun bassBoostDbFor(percent: Float): Float {
            if (percent.isNaN() || percent.isInfinite()) return 0f
            return percent.coerceIn(0f, 100f) / 100f * BASS_MAX_DB
        }

        /**
         * Mid/side side gain for a width percent. 20 % is unity (neutral image),
         * 0 % is 0.5 (narrower), 100 % is 1.8 (wider). Piecewise linear and
         * monotonic; mid stays unchanged so mono compatibility is preserved
         * (mono input has zero side signal at every setting).
         */
        fun sideGainFor(percent: Float): Float {
            val p = if (percent.isNaN() || percent.isInfinite()) {
                NEUTRAL_SOUNDSTAGE_WIDTH
            } else {
                percent.coerceIn(0f, 100f)
            }
            return if (p <= NEUTRAL_SOUNDSTAGE_WIDTH) {
                MIN_SIDE_GAIN + (1f - MIN_SIDE_GAIN) * (p / NEUTRAL_SOUNDSTAGE_WIDTH)
            } else {
                1f + (MAX_SIDE_GAIN - 1f) * ((p - NEUTRAL_SOUNDSTAGE_WIDTH) / (100f - NEUTRAL_SOUNDSTAGE_WIDTH))
            }
        }

        /** Band label as shown in the UI: "31", "62", ..., "1k", ..., "16k". */
        fun formatBandDbShort(db: Float): String {
            val value = normalizeBand(db)
            if (value == 0f) return "0"
            val magnitude = abs(value)
            val text = if (abs(magnitude - magnitude.roundToInt()) < 0.001f) {
                magnitude.roundToInt().toString()
            } else {
                String.format(Locale.US, "%.1f", magnitude)
            }
            return if (value > 0f) "+$text" else "-$text"
        }

        /** Preamp value as shown in the UI: "+1.5 dB", "0.0 dB", "-2.0 dB". */
        fun formatPreampDb(db: Float): String {
            val value = normalizePreamp(db)
            val text = String.format(Locale.US, "%.1f", value)
            return if (value > 0f) "+$text dB" else "$text dB"
        }
    }
}

/** JSON codec for persisted equalizer settings; bad data falls back to defaults. */
object EqualizerSettingsCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(settings: EqualizerSettings): String =
        json.encodeToString(EqualizerSettings.serializer(), settings.normalized())

    fun decode(raw: String?): EqualizerSettings {
        if (raw.isNullOrBlank()) return EqualizerSettings()
        return runCatching {
            json.decodeFromString(EqualizerSettings.serializer(), raw).normalized()
        }.getOrDefault(EqualizerSettings())
    }
}
