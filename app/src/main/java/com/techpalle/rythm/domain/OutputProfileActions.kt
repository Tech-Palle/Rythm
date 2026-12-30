package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** User actions on output detection and the device profile library. */
sealed interface OutputAction {
    data class AutoDetectChanged(val enabled: Boolean) : OutputAction
    data class AutoSwitchChanged(val enabled: Boolean) : OutputAction
    data class AskFirstChanged(val enabled: Boolean) : OutputAction
    data class RestoreLastChanged(val enabled: Boolean) : OutputAction
    data class AliasChanged(val deviceId: String, val alias: String?) : OutputAction
    data class CategoryOverrideChanged(val deviceId: String, val category: OutputCategory?) : OutputAction
    data class FavouriteToggled(val deviceId: String) : OutputAction
    data class AssignProfile(val deviceId: String, val profileId: String?) : OutputAction
    data class CategoryProfileSelected(val category: OutputCategory, val profileId: String?) : OutputAction
    data class CreateProfile(
        val name: String,
        val category: OutputCategory,
        val settings: SoundIntelligenceSettings,
        val source: String = "Rythm",
    ) : OutputAction
    data class DuplicateProfile(val profileId: String, val name: String) : OutputAction
    data object ResetActiveDeviceProfile : OutputAction
    data class DeleteProfile(val profileId: String) : OutputAction
    data class ToggleProfileCustomised(val profileId: String) : OutputAction
}

/** Pure reducers so profile edits are JVM-testable and never touch global settings. */
object OutputProfileActions {
    fun reduce(settings: OutputProfileSettings, action: OutputAction): OutputProfileSettings {
        val s = settings.normalized()
        return when (action) {
            is OutputAction.AutoDetectChanged -> s.copy(autoDetect = action.enabled)
            is OutputAction.AutoSwitchChanged -> s.copy(autoSwitch = action.enabled)
            is OutputAction.AskFirstChanged -> s.copy(askBeforeFirstApply = action.enabled)
            is OutputAction.RestoreLastChanged -> s.copy(restoreLastProfile = action.enabled)
            is OutputAction.AliasChanged -> s.copy(
                devices = s.devices.map {
                    if (it.id == action.deviceId) it.copy(alias = action.alias?.take(64)?.ifBlank { null }) else it
                },
            )
            is OutputAction.CategoryOverrideChanged -> s.copy(
                devices = s.devices.map {
                    if (it.id == action.deviceId) it.copy(categoryOverride = action.category) else it
                },
            )
            is OutputAction.FavouriteToggled -> s.copy(
                devices = s.devices.map {
                    if (it.id == action.deviceId) it.copy(favourite = !it.favourite) else it
                },
            )
            is OutputAction.AssignProfile -> s.copy(
                devices = s.devices.map {
                    if (it.id == action.deviceId) it.copy(assignedProfileId = action.profileId) else it
                },
                approvedDeviceIds = if (action.profileId == null) s.approvedDeviceIds
                else (s.approvedDeviceIds + action.deviceId).distinct(),
            )
            is OutputAction.CategoryProfileSelected -> {
                val next = s.categoryProfileIds.toMutableMap()
                if (action.profileId == null) next.remove(action.category.name)
                else next[action.category.name] = action.profileId
                s.copy(categoryProfileIds = next)
            }
            is OutputAction.CreateProfile -> {
                val profile = DeviceProfile(
                    id = "profile_${s.profiles.size + 1}_${action.name.hashCode().toUInt()}",
                    name = action.name.ifBlank { "New profile" },
                    category = action.category,
                    source = action.source,
                    userCustomised = true,
                    settings = action.settings.normalized(),
                ).normalized()
                s.copy(profiles = (s.profiles + profile).take(OutputProfileSettings.MAX_PROFILES))
            }
            is OutputAction.DuplicateProfile -> {
                val source = s.profiles.firstOrNull { it.id == action.profileId } ?: return s
                val copy = source.copy(
                    id = "profile_${s.profiles.size + 1}_copy",
                    name = action.name.ifBlank { "${source.name} copy" },
                    source = "Duplicated from ${source.name}",
                    userCustomised = true,
                ).normalized()
                s.copy(profiles = (s.profiles + copy).take(OutputProfileSettings.MAX_PROFILES))
            }
            is OutputAction.ResetActiveDeviceProfile -> {
                val deviceId = s.lastDeviceId ?: return s
                s.copy(
                    devices = s.devices.map {
                        if (it.id == deviceId) it.copy(assignedProfileId = null) else it
                    },
                )
            }
            is OutputAction.DeleteProfile -> s.copy(
                profiles = s.profiles.filterNot { it.id == action.profileId },
                devices = s.devices.map {
                    if (it.assignedProfileId == action.profileId) it.copy(assignedProfileId = null) else it
                },
                categoryProfileIds = s.categoryProfileIds.filterValues { it != action.profileId },
                lastProfileId = if (s.lastProfileId == action.profileId) null else s.lastProfileId,
            )
            is OutputAction.ToggleProfileCustomised -> s.copy(
                profiles = s.profiles.map {
                    if (it.id == action.profileId) it.copy(userCustomised = !it.userCustomised) else it
                },
            )
        }
    }
}

@Serializable
private data class ExportedDeviceProfile(
    val schemaVersion: Int = 1,
    val profile: DeviceProfile,
)

/** Export/import of device profiles, also accepting Stage 1 parametric JSON. */
object DeviceProfileCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }

    fun export(profile: DeviceProfile): String =
        json.encodeToString(ExportedDeviceProfile.serializer(), ExportedDeviceProfile(profile = profile.normalized()))

    fun import(text: String, sourceName: String): DeviceProfile? {
        val trimmed = text.trim()
        if (trimmed.startsWith("{") && trimmed.contains("\"profile\"")) {
            return runCatching {
                val decoded = json.decodeFromString(ExportedDeviceProfile.serializer(), trimmed)
                if (decoded.schemaVersion > 1) null else decoded.profile.normalized().copy(
                    source = decoded.profile.source.ifBlank { sourceName },
                )
            }.getOrNull()
        }
        val parametric = ParametricProfileCodec.parse(trimmed, sourceName).profile ?: return null
        return DeviceProfile(
            id = "import_${sourceName.hashCode().toUInt()}",
            name = parametric.name,
            category = OutputCategory.OTHER,
            source = parametric.source,
            userCustomised = false,
            settings = SoundIntelligenceSettings(
                activeMode = EqMode.PARAMETRIC,
                parametric = parametric.settings,
            ).normalized(),
        ).normalized()
    }
}
