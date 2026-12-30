package com.techpalle.rythm.ui.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricProfile
import com.techpalle.rythm.domain.ParametricProfileCodec
import com.techpalle.rythm.domain.ProfileImportResult
import com.techpalle.rythm.domain.SoundIntelligenceSettings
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

    // Sound Intelligence Stage 1
    data class ModeChanged(val mode: EqMode) : EqualizerEvent
    data class AbBypassChanged(val bypass: Boolean) : EqualizerEvent
    data class ParametricFilterChanged(val index: Int, val filter: ParametricFilter) : EqualizerEvent
    data object ParametricFilterAdded : EqualizerEvent
    data class ParametricFilterRemoved(val index: Int) : EqualizerEvent
    data object ParametricReset : EqualizerEvent
    data class UserPreampChanged(val db: Float) : EqualizerEvent
    data class ImportPreview(val result: ProfileImportResult) : EqualizerEvent
    data object ConfirmImport : EqualizerEvent
    data object DismissImport : EqualizerEvent
    data class ProfileSelected(val name: String) : EqualizerEvent
    data object ProfileCleared : EqualizerEvent
}

/**
 * Owns the equalizer screen state. The persisted DataStore value seeds the UI
 * once; from then on this ViewModel is the single in-memory source of truth and
 * every change is written through to DataStore, which PlaybackEngine observes
 * to update both deck processors. Imports are previewed and applied only after
 * explicit confirmation.
 */
class EqualizerViewModel(
    private val sortPreferences: SortPreferences,
) : ViewModel() {

    private val _settings = MutableStateFlow(SoundIntelligenceSettings.DEFAULT)
    val settings: StateFlow<SoundIntelligenceSettings> = _settings.asStateFlow()

    private val _importPreview = MutableStateFlow<ProfileImportResult?>(null)
    val importPreview: StateFlow<ProfileImportResult?> = _importPreview.asStateFlow()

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

    fun onEvent(event: EqualizerEvent) {
        val current = _settings.value
        if (handleImportEvent(event, current)) return
        val next = when (event) {
            is EqualizerEvent.EnabledChanged -> current.withEnabled(event.enabled)
            is EqualizerEvent.BandChanged ->
                current.withGraphic { it.withBand(event.index, event.db) }
            is EqualizerEvent.PresetSelected ->
                current.withGraphic { it.selectPreset(event.preset) }
            EqualizerEvent.ResetFlat ->
                current.withGraphic { it.resetFlat() }
            is EqualizerEvent.BassBoostChanged ->
                current.withGraphic { it.withBassBoost(event.percent) }
            is EqualizerEvent.SoundstageChanged ->
                current.withGraphic { it.withSoundstageWidth(event.percent) }
            is EqualizerEvent.PreampChanged ->
                current.withGraphic { it.withPreampDb(event.db) }
            is EqualizerEvent.LimiterChanged ->
                current.withGraphic { it.withLimiterEnabled(event.enabled) }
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
            is EqualizerEvent.ProfileSelected -> {
                val existing = current.importedProfiles.firstOrNull { it.name == event.name }
                if (existing == null) current else {
                    current.withParametric { existing.settings }.withMode(EqMode.PARAMETRIC)
                }
            }
            EqualizerEvent.ProfileCleared ->
                current.withParametric { it.withProfileAttribution(null, null) }
            is EqualizerEvent.ImportPreview,
            EqualizerEvent.ConfirmImport,
            EqualizerEvent.DismissImport -> current
        }
        commit(next, current)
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
                val saved = current.importedProfiles.filterNot { it.name == profile.name } +
                    listOf(profile)
                val next = current
                    .withParametric { profile.settings }
                    .withMode(EqMode.PARAMETRIC)
                    .copy(importedProfiles = saved.take(SoundIntelligenceSettings.MAX_IMPORTED_PROFILES))
                    .normalized()
                commit(next, current)
                return true
            }
            else -> return false
        }
    }

    private fun commit(next: SoundIntelligenceSettings, current: SoundIntelligenceSettings) {
        if (next != current) {
            editedLocally = true
            _settings.value = next
            sortPreferences.enqueueSoundIntelligenceSettings(next)
        }
    }
}
