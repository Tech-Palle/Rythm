package com.techpalle.rythm.playback

import com.techpalle.rythm.domain.OutputProfileResolver
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.ProfileResolution
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Service-scoped bridge between output detection and both DSP decks. Applies
 * resolved profiles smoothly through [onApply] without recreating processors
 * or overwriting the user's global equalizer settings.
 *
 * Performance: device reconciliation/persistence runs only when snapshot or
 * output settings change. Global EQ edits (frequent during drags) only
 * recompute the effective settings and push the latest value to both decks.
 */
class OutputProfileController(
    snapshot: Flow<OutputSnapshot>,
    outputSettings: Flow<OutputProfileSettings>,
    globalSettings: Flow<SoundIntelligenceSettings>,
    scope: CoroutineScope,
    private val onApply: (SoundIntelligenceSettings) -> Unit,
    private val persist: (OutputProfileSettings) -> Unit,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _resolution = MutableStateFlow(ProfileResolution())
    val resolution: StateFlow<ProfileResolution> = _resolution.asStateFlow()

    /** Wired by PlaybackEngine to both deck processors; never persists globally. */
    var applySink: ((SoundIntelligenceSettings) -> Unit)? = null
        set(value) {
            field = value
            if (value != null) value(_resolution.value.effectiveSettings.normalized())
        }

    private var latestOutput = OutputProfileSettings.DEFAULT
    private var latestSnapshot = OutputSnapshot()
    private var latestGlobal = SoundIntelligenceSettings.DEFAULT
    private var appliedSettings: SoundIntelligenceSettings? = null

    init {
        scope.launch {
            combine(snapshot, outputSettings) { snap, output -> snap to output }
                .collect { (snap, output) ->
                    latestSnapshot = snap
                    val reconciled = OutputProfileResolver.reconcile(snap, output, nowMs())
                    latestOutput = reconciled
                    if (reconciled != output) persist(reconciled)
                    resolveAndApply()
                }
        }
        scope.launch {
            globalSettings.collect { global ->
                latestGlobal = global
                resolveAndApply()
            }
        }
    }

    private fun resolveAndApply(publishResolution: Boolean = true) {
        val result = OutputProfileResolver.resolve(latestSnapshot, latestOutput, latestGlobal)
        if (publishResolution) _resolution.value = result
        val effective = result.effectiveSettings.normalized()
        if (effective != appliedSettings) {
            appliedSettings = effective
            onApply(effective)
            applySink?.invoke(effective)
        }
    }

    /**
     * Live preview from UI drags: updates effective DSP immediately without
     * waiting for DataStore persistence or republishing the resolved profile,
     * so the Equalizer screen does not recompose on every drag frame.
     */
    fun previewGlobal(settings: SoundIntelligenceSettings) {
        latestGlobal = settings
        resolveAndApply(publishResolution = false)
    }

    /** Committed global edit: applies DSP and refreshes the resolved profile UI once. */
    fun applyGlobal(settings: SoundIntelligenceSettings) {
        latestGlobal = settings
        resolveAndApply(publishResolution = true)
    }

    /** Called once when the user accepts the first-time profile prompt. */
    fun approveProfile() {
        val result = _resolution.value
        val deviceId = result.device?.id ?: return
        val profileId = result.profile?.id ?: return
        persist(OutputProfileResolver.approve(latestOutput, deviceId, profileId, nowMs()))
    }

    /** Called when the user declines; device will not be asked again. */
    fun declineProfile() {
        val deviceId = _resolution.value.device?.id ?: return
        persist(
            latestOutput.copy(
                approvedDeviceIds = (latestOutput.approvedDeviceIds + deviceId).distinct(),
            ),
        )
    }
}
