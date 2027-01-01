@file:SuppressLint("UnsafeOptInUsageError")

package com.techpalle.rythm.ui.equalizer

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.DeviceProfile
import com.techpalle.rythm.domain.DeviceProfileCodec
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.OutputAction
import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.domain.OutputProfileActions
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricProfile
import com.techpalle.rythm.domain.ParametricProfileCodec
import com.techpalle.rythm.domain.ProfileImportResult
import com.techpalle.rythm.domain.ProfileResolution
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.playback.AudioOutputMonitor
import com.techpalle.rythm.playback.OutputProfileController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EqualizerEvent {
    data class EnabledChanged(val enabled: Boolean) : EqualizerEvent
    data class BandChanged(val index: Int, val db: Float) : EqualizerEvent
    data class PresetSelected(val preset: EqPreset) : EqualizerEvent
    data object ResetFlat : EqualizerEvent
    data class BassBoostChanged(val percent: Float) : EqualizerEvent
    data class SoundstageChanged(val percent: Float) : EqualizerEvent
    data class PreampChanged(val db: Float) : EqualizerEvent
    data class LimiterChanged(val enabled: Boolean) : EqualizerEvent
    data class AlwaysOnLimiterChanged(val enabled: Boolean) : EqualizerEvent

    // Sound Intelligence Stage 1
    data class ModeChanged(val mode: EqMode) : EqualizerEvent
    data class AbBypassChanged(val bypass: Boolean) : EqualizerEvent
    data class ParametricFilterChanged(val index: Int, val filter: ParametricFilter) : EqualizerEvent
    data object ParametricFilterAdded : EqualizerEvent
    data class ParametricFilterRemoved(val index: Int) : EqualizerEvent
    data object ParametricReset : EqualizerEvent
    data class UserPreampChanged(val db: Float) : EqualizerEvent
    data class AutoHeadroomChanged(val enabled: Boolean) : EqualizerEvent
    data class ImportPreview(val result: ProfileImportResult) : EqualizerEvent
    data object ConfirmImport : EqualizerEvent
    data object DismissImport : EqualizerEvent
    data class ProfileSelected(val name: String) : EqualizerEvent
    data object ProfileCleared : EqualizerEvent

    // Sound Intelligence Stage 2
    data class Output(val action: OutputAction) : EqualizerEvent
    data object ApproveFirstTimeProfile : EqualizerEvent
    data object DeclineFirstTimeProfile : EqualizerEvent
    data class ImportDeviceProfilePreview(val profile: DeviceProfile?) : EqualizerEvent
    data object ConfirmImportDeviceProfile : EqualizerEvent
    data object DismissImportDeviceProfile : EqualizerEvent
    /** Re-read output devices and Bluetooth battery (after permission grant). */
    data object RefreshOutput : EqualizerEvent
    /** Live preview only (no disk save) - used during drags. */
    data class PreviewSettings(val settings: SoundIntelligenceSettings) : EqualizerEvent
    /** Commit settings (saves debounced) - used on drag end / discrete actions. */
    data class CommitSettings(val settings: SoundIntelligenceSettings) : EqualizerEvent
}

/**
 * Owns the equalizer screen state. The persisted DataStore value seeds the UI
 * once; from then on this ViewModel is the single in-memory source of truth and
 * every change is written through to DataStore. Output-profile resolution is
 * process-owned by [OutputProfileController]; this ViewModel only surfaces it
 * and forwards user actions. Imports are previewed and applied only after
 * explicit confirmation.
 */
class EqualizerViewModel(
    private val sortPreferences: SortPreferences,
    private val outputMonitor: AudioOutputMonitor? = null,
    private val outputProfileController: OutputProfileController? = null,
) : ViewModel() {

    private val _settings = MutableStateFlow(SoundIntelligenceSettings.DEFAULT)
    val settings: StateFlow<SoundIntelligenceSettings> = _settings.asStateFlow()

    private val _importPreview = MutableStateFlow<ProfileImportResult?>(null)
    val importPreview: StateFlow<ProfileImportResult?> = _importPreview.asStateFlow()

    private val _outputSettings = MutableStateFlow(OutputProfileSettings.DEFAULT)
    val outputSettings: StateFlow<OutputProfileSettings> = _outputSettings.asStateFlow()

    private val _outputSnapshot = MutableStateFlow(OutputSnapshot())
    val outputSnapshot: StateFlow<OutputSnapshot> = _outputSnapshot.asStateFlow()

    private val _outputResolution = MutableStateFlow(ProfileResolution())
    val outputResolution: StateFlow<ProfileResolution> = _outputResolution.asStateFlow()

    private val _deviceProfileImport = MutableStateFlow<DeviceProfile?>(null)
    val deviceProfileImport: StateFlow<DeviceProfile?> = _deviceProfileImport.asStateFlow()

    private var loaded = false
    private var editedLocally = false

    init {
        viewModelScope.launch {
            sortPreferences.observeSoundIntelligenceSettings().collect { stored ->
                if (!loaded) {
                    loaded = true
                    if (!editedLocally) {
                        _settings.value = stored.normalized()
                    }
                }
            }
        }
        viewModelScope.launch {
            sortPreferences.observeOutputProfileSettings().collect { _outputSettings.value = it }
        }
        outputMonitor?.let { monitor ->
            viewModelScope.launch { monitor.state.collect { _outputSnapshot.value = it } }
        }
        outputProfileController?.let { controller ->
            viewModelScope.launch { controller.resolution.collect { _outputResolution.value = it } }
        }
    }

    /** JSON text of the active parametric settings for the system file picker. */
    fun exportActiveProfileJson(): String {
        val state = _settings.value
        val profile = ParametricProfile(
            name = state.parametric.profileName ?: "Custom parametric",
            source = state.parametric.profileSource ?: "Rythm",
            settings = state.parametric,
        )
        return ParametricProfileCodec.exportJson(profile)
    }

    fun exportDeviceProfileJson(profile: DeviceProfile): String = DeviceProfileCodec.export(profile)

    /** Preview audio/DSP only; does NOT update _settings (no screen recomposition). */
    fun previewOnly(settings: SoundIntelligenceSettings) {
        outputProfileController?.previewGlobal(settings.normalized())
    }

    fun onEvent(event: EqualizerEvent) {
        if (event is EqualizerEvent.PreviewSettings) {
            // Live preview only: update DSP, no _settings emission, no save.
            previewOnly(event.settings)
            return
        }
        if (event is EqualizerEvent.CommitSettings) {
            val next = event.settings.normalized()
            commit(next, _settings.value)
            return
        }
        val current = _settings.value
        if (handleImportEvent(event, current)) return
        if (handleOutputEvent(event)) return
        val next = when (event) {
            is EqualizerEvent.EnabledChanged -> current.withEnabled(event.enabled)
            is EqualizerEvent.BandChanged ->
                current.withGraphic { it.withBand(event.index, event.db) }
            is EqualizerEvent.PresetSelected -> selectPresetModeAware(current, event.preset)
            EqualizerEvent.ResetFlat -> resetFlatModeAware(current)
            is EqualizerEvent.BassBoostChanged ->
                current.withGraphic { it.withBassBoost(event.percent) }
            is EqualizerEvent.SoundstageChanged ->
                current.withGraphic { it.withSoundstageWidth(event.percent) }
            is EqualizerEvent.PreampChanged ->
                current.withGraphic { it.withPreampDb(event.db) }
            is EqualizerEvent.LimiterChanged ->
                current.withGraphic { it.withLimiterEnabled(event.enabled) }
            is EqualizerEvent.AlwaysOnLimiterChanged ->
                current.copy(alwaysOnLimiter = event.enabled)
            is EqualizerEvent.ModeChanged -> current.withMode(event.mode)
            is EqualizerEvent.AbBypassChanged -> current.withAbBypass(event.bypass)
            is EqualizerEvent.ParametricFilterChanged ->
                current.withParametric { it.withFilter(event.index) { event.filter } }
            EqualizerEvent.ParametricFilterAdded ->
                current.withParametric { it.addFilter() }
            is EqualizerEvent.ParametricFilterRemoved ->
                current.withParametric { it.removeFilter(event.index) }
            EqualizerEvent.ParametricReset ->
                current.withParametric { it.reset() }
            is EqualizerEvent.UserPreampChanged ->
                current.withParametric { it.withUserPreamp(event.db) }
            is EqualizerEvent.AutoHeadroomChanged ->
                current.withParametric { it.withAutoHeadroom(event.enabled) }
            is EqualizerEvent.ProfileSelected -> selectImportedProfile(current, event.name)
            EqualizerEvent.ProfileCleared ->
                current.withParametric { it.withProfileAttribution(null, null) }
            is EqualizerEvent.ImportPreview,
            EqualizerEvent.ConfirmImport,
            EqualizerEvent.DismissImport,
            is EqualizerEvent.Output,
            EqualizerEvent.ApproveFirstTimeProfile,
            EqualizerEvent.DeclineFirstTimeProfile,
            is EqualizerEvent.ImportDeviceProfilePreview,
            EqualizerEvent.ConfirmImportDeviceProfile,
            EqualizerEvent.RefreshOutput,
            EqualizerEvent.DismissImportDeviceProfile -> current
        }
        commit(next, current)
    }

    private fun handleOutputEvent(event: EqualizerEvent): Boolean {
        when (event) {
            is EqualizerEvent.Output -> {
                val next = OutputProfileActions.reduce(_outputSettings.value, event.action)
                if (next != _outputSettings.value) {
                    _outputSettings.value = next
                    sortPreferences.enqueueOutputProfileSettings(next)
                }
                return true
            }
            EqualizerEvent.ApproveFirstTimeProfile -> {
                outputProfileController?.approveProfile()
                return true
            }
            EqualizerEvent.DeclineFirstTimeProfile -> {
                outputProfileController?.declineProfile()
                return true
            }
            is EqualizerEvent.ImportDeviceProfilePreview -> {
                if (event.profile != null) _deviceProfileImport.value = event.profile
                return true
            }
            EqualizerEvent.DismissImportDeviceProfile -> {
                _deviceProfileImport.value = null
                return true
            }
            EqualizerEvent.RefreshOutput -> {
                outputMonitor?.refresh("ui")
                return true
            }
            EqualizerEvent.ConfirmImportDeviceProfile -> {
                val profile = _deviceProfileImport.value ?: return true
                _deviceProfileImport.value = null
                val next = _outputSettings.value.copy(
                    profiles = (_outputSettings.value.profiles.filterNot { it.id == profile.id } + profile)
                        .take(OutputProfileSettings.MAX_PROFILES),
                ).normalized()
                _outputSettings.value = next
                sortPreferences.enqueueOutputProfileSettings(next)
                return true
            }
            else -> return false
        }
    }

    private fun handleImportEvent(event: EqualizerEvent, current: SoundIntelligenceSettings): Boolean {
        when (event) {
            is EqualizerEvent.ImportPreview -> {
                _importPreview.value = event.result
                return true
            }
            EqualizerEvent.DismissImport -> {
                _importPreview.value = null
                return true
            }
            EqualizerEvent.ConfirmImport -> {
                val profile = _importPreview.value?.profile ?: return true
                _importPreview.value = null
                val next = applyImportedProfile(current, profile)
                commit(next, current)
                return true
            }
            else -> return false
        }
    }

    private fun commit(next: SoundIntelligenceSettings, current: SoundIntelligenceSettings) {
        // NOTE: device-profile auto-resolution keeps the saved profile's own
        // enabled flag; only the explicit import/select actions above turn the
        // master switch on. Device assignment is not an explicit Apply.

        if (next != current) {
            editedLocally = true
            _settings.value = next
            // Immediate DSP apply (no DataStore wait); refreshes resolved profile UI.
            outputProfileController?.applyGlobal(next)
            // Coalesced IO writer: persisted immediately, latest value wins,
            // and the UI never waits for disk.
            sortPreferences.enqueueSoundIntelligenceSettings(next)
        }
    }
}

/**
 * Explicit profile import: replaces the parametric bank, switches to Parametric
 * mode and turns the master switch on so the imported profile is audible
 * immediately (fixes the PR #54 regression where import left EQ bypassed).
 */
internal fun applyImportedProfile(
    current: SoundIntelligenceSettings,
    profile: ParametricProfile,
): SoundIntelligenceSettings {
    val saved = current.importedProfiles.filterNot { it.name == profile.name } +
        listOf(profile)
    val next = current
        .withParametric { profile.settings }
        .withMode(EqMode.PARAMETRIC)
        .withEnabled(true)
        .copy(importedProfiles = saved.take(SoundIntelligenceSettings.MAX_IMPORTED_PROFILES))
        .normalized()
    return next
}

/**
 * Explicit selection of a saved imported profile: applies it, switches to
 * Parametric mode and turns the master switch on.
 */
internal fun selectImportedProfile(
    current: SoundIntelligenceSettings,
    name: String,
): SoundIntelligenceSettings {
    val existing = current.importedProfiles.firstOrNull { it.name == name } ?: return current
    return current
        .withParametric { existing.settings }
        .withMode(EqMode.PARAMETRIC)
        .withEnabled(true)
}

/**
 * Shared Presets row is shown in both modes but edits the graphic bank.
 * In Parametric mode a preset tap first switches to Graphic (F-05) so the
 * radio moves and the preset is audible instead of silently editing the
 * non-playing bank. Graphic bands are never copied into parametric filters.
 */
internal fun selectPresetModeAware(
    current: SoundIntelligenceSettings,
    preset: EqPreset,
): SoundIntelligenceSettings {
    val base = if (current.activeMode == EqMode.PARAMETRIC) {
        current.withMode(EqMode.GRAPHIC)
    } else {
        current
    }
    return base.withGraphic { it.selectPreset(preset) }
}

/** "Reset flat" in Parametric mode first switches to Graphic, then clears bands. */
internal fun resetFlatModeAware(current: SoundIntelligenceSettings): SoundIntelligenceSettings {
    val base = if (current.activeMode == EqMode.PARAMETRIC) {
        current.withMode(EqMode.GRAPHIC)
    } else {
        current
    }
    return base.withGraphic { it.resetFlat() }
}
