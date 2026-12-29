package com.techpalle.rythm.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.media3.common.Player
import com.techpalle.rythm.domain.HeadsetResumeLogic

/**
 * Pauses are handled by ExoPlayer's becoming-noisy behavior. This controller
 * only handles the opt-in "resume on headset connect" behavior:
 * - remembers when pause was caused by an audio output disconnect
 * - clears that marker on manual pause/play intent
 * - resumes on relevant output connect only when enabled and not in a call
 */
class HeadsetResumeController(
    private val context: Context,
    private val playerProvider: () -> Player,
    private val audioManager: AudioManager,
    private val isEnabled: () -> Boolean,
) {
    private val player: Player get() = playerProvider()
    private var attachedPlayer: Player? = null
    private var registered = false
    private var pausedByOutputDisconnect = false
    private var userInitiatedPause = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                // ExoPlayer will pause; mark the reason as output disconnect.
                pausedByOutputDisconnect = true
                userInitiatedPause = false
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (addedDevices.none(::isRelevantOutput)) return
            maybeResume()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            if (removedDevices.none(::isRelevantOutput)) return
            // If audio is currently playing through another route this may still fire;
            // becoming-noisy receiver is the authoritative disconnect-pause signal.
            if (player.isPlaying) {
                pausedByOutputDisconnect = true
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) {
                // User/app started playback intentionally; don't auto-resume later.
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                    pausedByOutputDisconnect = false
                }
            } else {
                // Manual pause must never be auto-resumed.
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                    pausedByOutputDisconnect = false
                    userInitiatedPause = true
                }
            }
        }
    }

    fun attach() {
        if (registered) return
        registered = true
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(noisyReceiver, filter)
        }
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        attachedPlayer = player
        player.addListener(listener)
    }

    /** Re-binds the play/pause listener after the MediaSession player swaps decks. */
    fun onActivePlayerChanged() {
        if (!registered) return
        val previous = attachedPlayer
        val current = player
        if (previous === current) return
        previous?.removeListener(listener)
        current.addListener(listener)
        attachedPlayer = current
    }

    fun release() {
        if (!registered) return
        registered = false
        runCatching { context.unregisterReceiver(noisyReceiver) }
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        attachedPlayer?.removeListener(listener)
        attachedPlayer = null
    }

    private fun maybeResume() {
        val shouldResume = HeadsetResumeLogic.shouldResumeOnConnect(
            enabled = isEnabled(),
            pausedByOutputDisconnect = pausedByOutputDisconnect,
            userPausedManually = userInitiatedPause,
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            hasQueue = player.mediaItemCount > 0,
            inCall = isInCall(),
        )
        if (!shouldResume) return
        // Only resume after a disconnect pause. Clear marker before resuming.
        pausedByOutputDisconnect = false
        player.play()
    }

    private fun isInCall(): Boolean {
        val mode = audioManager.mode
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    private fun isRelevantOutput(device: AudioDeviceInfo): Boolean {
        if (!device.isSink) return false
        return when (device.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_HEARING_AID,
            -> true
            else -> if (Build.VERSION.SDK_INT >= 26) {
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } else {
                false
            }
        }
    }
}
