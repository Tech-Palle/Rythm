@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.util.Log

/**
 * Announces Rythm's active audio session to the platform audio-effects
 * framework so installed system effects (for example Dirac or a device bass
 * boost) can attach to it. This is strictly opt-in through the
 * "Allow system sound effects" setting; when off, no session is opened.
 *
 * Only the active deck's session is announced. A deck swap closes the old
 * session and opens the new one. Any effect a vendor installs adds its own
 * processing on top of Rythm's DSP, which is why the setting is documented as
 * double processing and defaults can be turned off by the user.
 */
class SystemAudioEffectsController(private val context: Context) {
    private val packageName: String = context.packageName
    private var openSessionId: Int = 0
    private var enabled: Boolean = true

    /** Applies the persisted setting; turning it off closes any open session. */
    @Synchronized
    fun updateEnabled(allow: Boolean) {
        enabled = allow
        if (!allow) closeLocked()
    }

    /** Announces [sessionId] if allowed; ignores zero/stale session ids. */
    @Synchronized
    fun onSessionAvailable(sessionId: Int) {
        if (sessionId <= 0) return
        if (!enabled) {
            closeLocked()
            return
        }
        if (openSessionId == sessionId) return
        if (openSessionId != 0) closeLocked()
        val intent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
        val sent = runCatching { context.sendBroadcast(intent) }.isSuccess
        openSessionId = if (sent) sessionId else 0
        AudioPipelineDiagnostics.onSessionAnnounced(sent)
        Log.i(TAG, "openAudioEffectSession sessionId=$sessionId sent=$sent enabled=$enabled")
    }

    @Synchronized
    fun close() {
        closeLocked()
    }

    private fun closeLocked() {
        val sessionId = openSessionId
        openSessionId = 0
        if (sessionId != 0) {
            val intent = Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            }
            runCatching { context.sendBroadcast(intent) }
            Log.i(TAG, "closeAudioEffectSession sessionId=$sessionId")
        }
        AudioPipelineDiagnostics.onSessionAnnounced(false)
    }

    private companion object {
        const val TAG = "RythmAudioEffects"
    }
}
