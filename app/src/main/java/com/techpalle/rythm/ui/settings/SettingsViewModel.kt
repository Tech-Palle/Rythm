package com.techpalle.rythm.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val ignoreShortClipsSeconds: Int = LibraryFilterSettings.DEFAULT_IGNORE_SHORT_CLIPS_SECONDS,
    val isRescanning: Boolean = false,
)

sealed interface SettingsEvent {
    /** Committed on slider release; persisted and picked up live by every screen. */
    data class IgnoreShortClipsChanged(val seconds: Int) : SettingsEvent
    data object Rescan : SettingsEvent
}

class SettingsViewModel(
    private val sortPreferences: SortPreferences,
    private val musicRepository: MusicRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sortPreferences.observeLibraryFilter().collect { filterSettings ->
                _uiState.update {
                    it.copy(ignoreShortClipsSeconds = filterSettings.ignoreShortClipsSeconds)
                }
            }
        }
        viewModelScope.launch {
            musicRepository.isLoading.collect { loading ->
                _uiState.update { it.copy(isRescanning = loading) }
            }
        }
    }

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.IgnoreShortClipsChanged -> {
                val seconds = LibraryFilterSettings.normalizeSeconds(event.seconds)
                _uiState.update { it.copy(ignoreShortClipsSeconds = seconds) }
                viewModelScope.launch { sortPreferences.saveIgnoreShortClipsSeconds(seconds) }
            }
            SettingsEvent.Rescan -> {
                viewModelScope.launch { musicRepository.refresh() }
            }
        }
    }
}
