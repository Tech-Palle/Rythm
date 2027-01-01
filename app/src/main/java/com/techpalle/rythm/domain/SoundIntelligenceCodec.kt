package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Versioned persisted state of Rythm's sound intelligence. Graphic and
 * parametric modes each keep their own complete settings so switching never
 * destroys the other. [abBypass] is a temporary A/B comparison control that
 * smoothly bypasses processing without interrupting playback.
 */
@Serializable
data class SoundIntelligenceSettings(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val activeMode: EqMode = EqMode.GRAPHIC,
    val enabled: Boolean = true,
    val abBypass: Boolean = false,
    val graphic: EqualizerSettings = EqualizerSettings(),
    val parametric: ParametricSettings = ParametricSettings(),
    /**
     * When true the output limiter stays active even with the EQ master off.
     * Default false: with the EQ off the whole processor is raw bypass, so the
     * output stays bit-identical to the source.
     */
    val alwaysOnLimiter: Boolean = false,
    /** Saved imported profiles with attribution; never silently overwritten. */
    val importedProfiles: List<ParametricProfile> = emptyList(),
) {
    fun normalized(): SoundIntelligenceSettings = SoundIntelligenceSettings(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        activeMode = runCatching { EqMode.valueOf(activeMode.name) }.getOrDefault(EqMode.GRAPHIC),
        enabled = enabled,
        abBypass = abBypass,
        graphic = graphic.normalized(),
        parametric = parametric.normalized(),
        alwaysOnLimiter = alwaysOnLimiter,
        importedProfiles = importedProfiles.take(MAX_IMPORTED_PROFILES).map {
            it.copy(
                name = it.name.take(ParametricSettings.MAX_LABEL_CHARS),
                source = it.source.take(ParametricSettings.MAX_LABEL_CHARS),
                settings = it.settings.normalized(),
            )
        },
    )

    /**
     * Single source of truth for whether the look-ahead limiter runs.
     * - EQ on: follows the graphic limiter switch (default on).
     * - EQ off: runs only when [alwaysOnLimiter] is explicitly enabled.
     */
    fun effectiveLimiterEnabled(): Boolean =
        graphic.limiterEnabled && (enabled || alwaysOnLimiter)

    /**
     * True when the processor can copy input bytes untouched: EQ master off
     * (unless the always-on limiter is active), A/B bypass, or a fully neutral
     * tone stack with the limiter inactive.
     */
    fun isBypassTarget(): Boolean =
        (!enabled || abBypass || isNeutral()) && !effectiveLimiterEnabled()

    fun withMode(mode: EqMode): SoundIntelligenceSettings =
        normalized().copy(activeMode = mode)

    fun withEnabled(value: Boolean): SoundIntelligenceSettings =
        normalized().copy(enabled = value)

    fun withAbBypass(value: Boolean): SoundIntelligenceSettings =
        normalized().copy(abBypass = value)

    /**
     * True when the active mode makes no audible change to the signal: flat
     * bands/filters, zero preamps, neutral width and no bass boost. The output
     * limiter is tracked separately by callers.
     */
    fun isNeutral(): Boolean = if (activeMode == EqMode.GRAPHIC) {
        graphic.bands.all { kotlin.math.abs(it) < 0.001f } &&
            kotlin.math.abs(graphic.preampDb) < 0.001f &&
            graphic.bassBoost <= 0.001f &&
            kotlin.math.abs(graphic.soundstageWidth - EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH) < 0.001f
    } else {
        parametric.filters.none {
            it.enabled && (it.type == ParametricFilterType.NOTCH || kotlin.math.abs(it.gainDb) >= 0.001f)
        } &&
            kotlin.math.abs(parametric.profilePreampDb) < 0.001f &&
            kotlin.math.abs(parametric.userPreampDb) < 0.001f
    }

    fun withGraphic(update: (EqualizerSettings) -> EqualizerSettings): SoundIntelligenceSettings =
        normalized().copy(graphic = update(graphic).normalized())

    fun withParametric(update: (ParametricSettings) -> ParametricSettings): SoundIntelligenceSettings =
        normalized().copy(parametric = update(parametric).normalized())

    companion object {
        /** v1 = legacy EqualizerSettings JSON; v2 = versioned dual-mode container. */
        const val CURRENT_SCHEMA_VERSION = 2
        const val MAX_IMPORTED_PROFILES = 16
        val DEFAULT = SoundIntelligenceSettings()
    }
}

/**
 * Codec with explicit v1 -> v2 migration. Missing, corrupt or unsupported
 * stored data never crashes and falls back to safe defaults.
 */
object SoundIntelligenceCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(settings: SoundIntelligenceSettings): String =
        json.encodeToString(SoundIntelligenceSettings.serializer(), settings.normalized())

    /** Decodes v2 JSON, or migrates a legacy v1 [EqualizerSettings] JSON string. */
    fun decode(raw: String?): SoundIntelligenceSettings {
        if (raw.isNullOrBlank()) return SoundIntelligenceSettings.DEFAULT
        val trimmed = raw.trim()
        // Legacy v1 payloads are objects whose keys describe graphic bands.
        if (trimmed.startsWith("{") && !trimmed.contains("\"schemaVersion\"")) {
            val legacy = EqualizerSettingsCodec.decode(trimmed)
            return SoundIntelligenceSettings(enabled = legacy.enabled, graphic = legacy).normalized()
        }
        return runCatching {
            val decoded = json.decodeFromString(SoundIntelligenceSettings.serializer(), trimmed)
            when {
                decoded.schemaVersion > SoundIntelligenceSettings.CURRENT_SCHEMA_VERSION ->
                    SoundIntelligenceSettings.DEFAULT
                decoded.schemaVersion < 2 -> {
                    // Earlier container (if any) with no dual-mode schema: keep defaults.
                    SoundIntelligenceSettings.DEFAULT
                }
                else -> decoded.normalized()
            }
        }.getOrDefault(SoundIntelligenceSettings.DEFAULT)
    }

    /** Explicit migration entry point used by DataStore and tests. */
    fun migrateLegacyGraphic(legacyJson: String?): SoundIntelligenceSettings =
        decode(legacyJson)
}
