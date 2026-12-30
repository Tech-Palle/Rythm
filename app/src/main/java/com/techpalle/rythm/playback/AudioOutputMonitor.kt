package com.techpalle.rythm.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.techpalle.rythm.domain.OutputConnection
import com.techpalle.rythm.domain.OutputDeviceInfo
import com.techpalle.rythm.domain.OutputDeviceState
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.RouteEvidence
import com.techpalle.rythm.domain.classifyOutputDevice
import com.techpalle.rythm.domain.isBluetooth
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single, UI-independent monitor of connected audio outputs. Registered once
 * for the playback service lifetime and unregistered on release. No polling.
 *
 * Honesty note: AudioDeviceCallback and getDevices(GET_DEVICES_OUTPUTS) only
 * report connected devices. On API 33+, getAudioDevicesForAttributes() reports
 * devices *anticipated* for Rythm's exact Media3 AudioAttributes — still not
 * proof of the active AudioTrack route. Media3 keeps its AudioTrack and
 * AudioRouting.OnRoutingChangedListener internal, so this app cannot verify the
 * active route through supported APIs (no reflection, no second AudioTrack).
 * The snapshot therefore always reports "route not verified".
 */
/** Exact Media3 audio attributes used by Rythm's playback decks. */
@UnstableApi
val rythmAudioAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
    .build()

@UnstableApi
class AudioOutputMonitor(
    context: Context,
    private val audioAttributes: AudioAttributes,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val apiLevel = Build.VERSION.SDK_INT

    private val _state = MutableStateFlow(OutputSnapshot(apiLevel = apiLevel))
    val state: StateFlow<OutputSnapshot> = _state.asStateFlow()

    private var attached = false

    /**
     * Last battery percent reported by the system Bluetooth stack. The battery
     * broadcast is system-sent and not part of the public SDK, so the action and
     * extra are raw strings (no hidden APIs, no reflection). It is applied only
     * when exactly one Bluetooth output is connected; otherwise it is unknown.
     */
    private var lastBluetoothBattery: Int? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BATTERY_LEVEL_CHANGED_ACTION) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(
                    appContext,
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                ) != PackageManager.PERMISSION_GRANTED
            ) return
            val level = intent.getIntExtra(BATTERY_LEVEL_EXTRA, -1)
            if (level in 0..100) {
                lastBluetoothBattery = level
                refresh("battery=$level")
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refresh("added=${addedDevices.size}")
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refresh("removed=${removedDevices.size}")
        }
    }

    fun attach() {
        if (attached) return
        attached = true
        runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, null) }
            .onFailure { Log.d(TAG, "registerAudioDeviceCallback failed: ${it.message}") }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                batteryReceiver,
                IntentFilter(BATTERY_LEVEL_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.d(TAG, "battery receiver register failed: ${it.message}") }
        refresh("attach")
    }

    fun release() {
        if (!attached) return
        attached = false
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        runCatching { appContext.unregisterReceiver(batteryReceiver) }
    }

    /** Recomputes the full snapshot so duplicate/partial callbacks cannot leave stale state. */
    fun refresh(reason: String = "manual") {
        val connected = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        }.getOrDefault(emptyList())
        val anticipated = if (apiLevel >= 33) {
            runCatching {
                @Suppress("NewApi")
                audioManager.getAudioDevicesForAttributes(
                    audioAttributes.getPlatformAudioAttributes(),
                ).orEmpty().toList()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val anticipatedIds = anticipated.mapNotNull { info ->
            val device = adapter(info)
            // Ignore virtual/non-output types so they cannot fake "anticipated".
            if (classifyOutputDevice(device) == null) null else device.deviceId
        }.toHashSet()
        val states = ArrayList<OutputDeviceState>()
        val seenIds = HashSet<String>()
        for (info in connected) {
            val device = adapter(info)
            val category = classifyOutputDevice(device) ?: continue
            val id = device.deviceId
            if (!seenIds.add(id)) continue
            states += OutputDeviceState(
                device = device,
                category = category,
                connection = OutputConnection.CONNECTED,
                anticipated = id in anticipatedIds,
                routeEvidence = if (apiLevel >= 33 && anticipatedIds.isNotEmpty()) {
                    RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED
                } else {
                    RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED
                },
            )
        }
        val bluetoothIndices = states.indices.filter { states[it].category.isBluetooth }
        if (bluetoothIndices.isEmpty()) {
            lastBluetoothBattery = null
        } else if (bluetoothIndices.size == 1) {
            lastBluetoothBattery?.let { battery ->
                val index = bluetoothIndices.single()
                states[index] = states[index].copy(batteryPercent = battery)
            }
        }
        val evidence = when {
            states.isEmpty() -> RouteEvidence.NO_OUTPUT
            anticipatedIds.isNotEmpty() -> RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED
            else -> RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED
        }
        _state.value = OutputSnapshot(
            devices = states,
            routeEvidence = evidence,
            apiLevel = apiLevel,
        )
        Log.d(
            TAG,
            "refresh $reason devices=${states.size} anticipated=${anticipatedIds.size} evidence=$evidence",
        )
    }

    private fun adapter(info: AudioDeviceInfo): OutputDeviceInfo = OutputDeviceInfo(
        type = info.type,
        productName = info.productName?.toString(),
        // Address is hashed immediately inside OutputDeviceInfo and never logged.
        address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { info.address }.getOrNull()
        } else null,
        apiLevel = apiLevel,
        isSink = info.isSink,
    )

    private companion object {
        const val TAG = "RythmOutput"
        const val BATTERY_LEVEL_CHANGED_ACTION = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val BATTERY_LEVEL_EXTRA = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
