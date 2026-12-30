package com.techpalle.rythm.ui.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqPreset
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
}

/**
 * Owns the equalizer screen state. The persisted DataStore value seeds the UI
 * once; from then on this ViewModel is the single in-memory source of truth and
 * every change is written through to DataStore, which PlaybackEngine observes
 * to update both deck processors.
 */
class EqualizerViewModel(
    private val sortPreferences: SortPreferences,
) : ViewModel() {

    private val _settings = MutableStateFlow(EqualizerSettings())
    val settings: StateFlow<EqualizerSettings> = _settings.asStateFlow()

    private var loaded = false
    private var editedLocally = false

    init {
        viewModelScope.launch {
            sortPreferences.observeEqualizerSettings().collect { stored ->
                if (!loaded) {
                    loaded = true
                    if (!editedLocally) {
                        _settings.value = stored.normalized()
                    }
                }
            }
        }
    }

    fun onEvent(event: EqualizerEvent) {
        val current = _settings.value
        val next = when (event) {
            is EqualizerEvent.EnabledChanged -> current.withEnabled(event.enabled)
            is EqualizerEvent.BandChanged -> current.withBand(event.index, event.db)
            is EqualizerEvent.PresetSelected -> current.selectPreset(event.preset)
            EqualizerEvent.ResetFlat -> current.resetFlat()
            is EqualizerEvent.BassBoostChanged -> current.withBassBoost(event.percent)
            is EqualizerEvent.SoundstageChanged -> current.withSoundstageWidth(event.percent)
            is EqualizerEvent.PreampChanged -> current.withPreampDb(event.db)
            is EqualizerEvent.LimiterChanged -> current.withLimiterEnabled(event.enabled)
        }
        if (next != current) {
            editedLocally = true
            _settings.value = next
            sortPreferences.enqueueEqualizerSettings(next)
        }
    }
}
