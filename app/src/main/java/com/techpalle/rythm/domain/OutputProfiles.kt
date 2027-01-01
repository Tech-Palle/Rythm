package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Real processing settings saved for a device or category. */
@Serializable
data class DeviceProfile(
    val id: String,
    val name: String,
    val category: OutputCategory,
    val source: String,
    val version: Int = 1,
    val userCustomised: Boolean = false,
    val settings: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT,
) {
    fun normalized(): DeviceProfile = copy(
        id = id.take(128),
        name = name.take(ParametricSettings.MAX_LABEL_CHARS).ifBlank { "Profile" },
        source = source.take(ParametricSettings.MAX_LABEL_CHARS),
        settings = settings.normalized(),
    )
}

/** User-editable record of a physical output the app has seen. */
@Serializable
data class DeviceRecord(
    val id: String,
    val name: String,
    val category: OutputCategory,
    val alias: String? = null,
    /** Salted one-way address hash (never a raw address), used to track renames. */
    val addressFingerprint: String? = null,
    val favourite: Boolean = false,
    val lastSeenAtMs: Long = 0L,
    /** Profile explicitly assigned by the user to this exact device. */
    val assignedProfileId: String? = null,
    val categoryOverride: OutputCategory? = null,
) {
    val displayName: String get() = alias?.takeIf { it.isNotBlank() } ?: name
    fun normalized(): DeviceRecord = copy(
        id = id.take(128),
        name = name.take(ParametricSettings.MAX_LABEL_CHARS),
        alias = alias?.take(ParametricSettings.MAX_LABEL_CHARS)?.ifBlank { null },
    )
}

/**
 * Persisted, migration-safe output detection and profile state.
 *
 * Auto-detection is always on and profile switching follows Auto-switch
 * profiles; there are no separate Auto-detect or Restore-last-profile flags.
 */
@Serializable
data class OutputProfileSettings(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val autoSwitch: Boolean = true,
    /** Ask once the first time a profile would be applied to a new device. */
    val askBeforeFirstApply: Boolean = true,
    val devices: List<DeviceRecord> = emptyList(),
    val profiles: List<DeviceProfile> = emptyList(),
    /** User-chosen profile per category (used only when no device profile exists). */
    val categoryProfileIds: Map<String, String> = emptyMap(),
    val seenDeviceIds: List<String> = emptyList(),
    /** Devices for which the user already answered the first-apply prompt. */
    val approvedDeviceIds: List<String> = emptyList(),
    val lastDeviceId: String? = null,
    val lastProfileId: String? = null,
) {
    fun normalized(): OutputProfileSettings = if (schemaVersion != CURRENT_SCHEMA_VERSION) {
        DEFAULT
    } else {
        OutputProfileSettings(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            autoSwitch = autoSwitch,
            askBeforeFirstApply = askBeforeFirstApply,
            devices = devices.take(MAX_DEVICES).map { it.normalized() },
            profiles = profiles.take(MAX_PROFILES).map { it.normalized() },
            categoryProfileIds = categoryProfileIds.entries.take(MAX_PROFILES).associate { it.key to it.value },
            seenDeviceIds = seenDeviceIds.take(MAX_DEVICES),
            approvedDeviceIds = approvedDeviceIds.take(MAX_DEVICES),
            lastDeviceId = lastDeviceId?.take(128),
            lastProfileId = lastProfileId?.take(128),
        )
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_DEVICES = 64
        const val MAX_PROFILES = 32
        val DEFAULT = OutputProfileSettings()
    }
}

/** Codec for DataStore; corrupt or future-version data falls back to defaults. */
object OutputProfileSettingsCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(settings: OutputProfileSettings): String =
        json.encodeToString(OutputProfileSettings.serializer(), settings.normalized())

    fun decode(raw: String?): OutputProfileSettings {
        if (raw.isNullOrBlank()) return OutputProfileSettings.DEFAULT
        return runCatching {
            json.decodeFromString(OutputProfileSettings.serializer(), raw.trim()).normalized()
        }.getOrDefault(OutputProfileSettings.DEFAULT)
    }
}

/** How the active settings were selected for the current output. */
enum class ProfileMatch {
    /** Profile assigned to this exact device. */
    EXACT_DEVICE,
    /** Profile assigned to the whole output category (for example all Bluetooth). */
    CATEGORY,
    /** No profile matched; global settings are active. */
    GLOBAL,
    /** No output or profile switching is off. */
    NONE,
}

/** Resolution outcome for one output snapshot; never mutates global settings. */
data class ProfileResolution(
    val device: DeviceRecord? = null,
    val profile: DeviceProfile? = null,
    val match: ProfileMatch = ProfileMatch.NONE,
    val confidence: IdentityConfidence = IdentityConfidence.UNKNOWN,
    val askRequired: Boolean = false,
    val applied: Boolean = false,
    /** Stable status code mapped to strings by the UI. */
    val reason: String = "no_connected_output",
    val effectiveSettings: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT,
)
