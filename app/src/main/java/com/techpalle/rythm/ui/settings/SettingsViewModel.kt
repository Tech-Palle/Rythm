package com.techpalle.rythm.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.PlaybackSettings
import com.techpalle.rythm.domain.repository.MusicRepository
import com.techpalle.rythm.ui.theme.AppColorPalettes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val ignoreShortClipsSeconds: Int = LibraryFilterSettings.DEFAULT_IGNORE_SHORT_CLIPS_SECONDS,
    val skipCallRecordings: Boolean = LibraryFilterSettings.DEFAULT_SKIP_CALL_RECORDINGS,
    val doNotRecordHistory: Boolean = false,
    val isRescanning: Boolean = false,
    val gapless: Boolean = PlaybackSettings.DEFAULT_GAPLESS,
    val crossfadeSeconds: Float = PlaybackSettings.DEFAULT_CROSSFADE_SECONDS,
    val resumeOnHeadsetConnect: Boolean = false,
    val resumeOnAppOpen: Boolean = false,
    val allowSystemSoundEffects: Boolean = PlaybackSettings.DEFAULT_ALLOW_SYSTEM_SOUND_EFFECTS,
    val appColorId: String = AppColorPalettes.default.id,
)

sealed interface SettingsEvent {
    /** Committed on slider release; persisted and picked up live by every screen. */
    data class IgnoreShortClipsChanged(val seconds: Int) : SettingsEvent
    data class SkipCallRecordingsChanged(val enabled: Boolean) : SettingsEvent
    data class DoNotRecordHistoryChanged(val enabled: Boolean) : SettingsEvent
    data object ClearHistory : SettingsEvent
    data object Rescan : SettingsEvent
    data class GaplessChanged(val enabled: Boolean) : SettingsEvent
    data class CrossfadeChanged(val seconds: Float) : SettingsEvent
    data class ResumeOnHeadsetConnectChanged(val enabled: Boolean) : SettingsEvent
    data class ResumeOnAppOpenChanged(val enabled: Boolean) : SettingsEvent
    data class AllowSystemSoundEffectsChanged(val enabled: Boolean) : SettingsEvent
    /** App color picked from the swatches; persisted and applied app-wide. */
    data class AppColorChanged(val id: String) : SettingsEvent
}

class SettingsViewModel(
    private val sortPreferences: SortPreferences,
    private val musicRepository: MusicRepository,
    private val clearHistory: suspend () -> Unit = {},
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sortPreferences.observeLibraryFilter().collect { filterSettings ->
                _uiState.update {
                    it.copy(
                        ignoreShortClipsSeconds = filterSettings.ignoreShortClipsSeconds,
                        skipCallRecordings = filterSettings.skipCallRecordings,
                    )
                }
            }
        }
        viewModelScope.launch {
            sortPreferences.observeDoNotRecordHistory().collect { doNotRecord ->
                _uiState.update { it.copy(doNotRecordHistory = doNotRecord) }
            }
        }
        viewModelScope.launch {
            musicRepository.isLoading.collect { loading ->
                _uiState.update { it.copy(isRescanning = loading) }
            }
        }
        viewModelScope.launch {
            sortPreferences.observePlaybackSettings().collect { settings ->
                _uiState.update {
                    it.copy(
                        gapless = settings.gapless,
                        crossfadeSeconds = settings.effectiveCrossfadeSeconds,
                        resumeOnHeadsetConnect = settings.resumeOnHeadsetConnect,
                        resumeOnAppOpen = settings.resumeOnAppOpen,
                        allowSystemSoundEffects = settings.allowSystemSoundEffects,
                    )
                }
            }
        }
        viewModelScope.launch {
            sortPreferences.observeAppColor().collect { id ->
                _uiState.update { it.copy(appColorId = AppColorPalettes.byId(id).id) }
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
            is SettingsEvent.SkipCallRecordingsChanged -> {
                _uiState.update { it.copy(skipCallRecordings = event.enabled) }
                viewModelScope.launch { sortPreferences.saveSkipCallRecordings(event.enabled) }
            }
            is SettingsEvent.DoNotRecordHistoryChanged -> {
                _uiState.update { it.copy(doNotRecordHistory = event.enabled) }
                viewModelScope.launch { sortPreferences.saveDoNotRecordHistory(event.enabled) }
            }
            SettingsEvent.ClearHistory -> {
                viewModelScope.launch { runCatching { clearHistory() } }
            }
            SettingsEvent.Rescan -> {
                viewModelScope.launch { musicRepository.refresh() }
            }
            is SettingsEvent.GaplessChanged -> {
                _uiState.update { it.copy(gapless = event.enabled) }
                viewModelScope.launch { sortPreferences.saveGapless(event.enabled) }
            }
            is SettingsEvent.CrossfadeChanged -> {
                val seconds = PlaybackSettings.normalizeCrossfadeSeconds(event.seconds)
                _uiState.update { it.copy(crossfadeSeconds = seconds) }
                viewModelScope.launch { sortPreferences.saveCrossfadeSeconds(seconds) }
            }
            is SettingsEvent.ResumeOnHeadsetConnectChanged -> {
                _uiState.update { it.copy(resumeOnHeadsetConnect = event.enabled) }
                viewModelScope.launch { sortPreferences.saveResumeOnHeadsetConnect(event.enabled) }
            }
            is SettingsEvent.ResumeOnAppOpenChanged -> {
                _uiState.update { it.copy(resumeOnAppOpen = event.enabled) }
                viewModelScope.launch { sortPreferences.saveResumeOnAppOpen(event.enabled) }
            }
            is SettingsEvent.AllowSystemSoundEffectsChanged -> {
                _uiState.update { it.copy(allowSystemSoundEffects = event.enabled) }
                viewModelScope.launch { sortPreferences.saveAllowSystemSoundEffects(event.enabled) }
            }
            is SettingsEvent.AppColorChanged -> {
                val id = AppColorPalettes.byId(event.id).id
                _uiState.update { it.copy(appColorId = id) }
                viewModelScope.launch { sortPreferences.saveAppColor(id) }
            }
        }
    }
}
