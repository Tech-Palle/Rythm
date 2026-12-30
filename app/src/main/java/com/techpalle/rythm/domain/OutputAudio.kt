package com.techpalle.rythm.domain

import java.security.MessageDigest
import java.util.Locale

/** Coarse output categories the app can honestly distinguish from Android. */
enum class OutputCategory {
    BUILTIN_SPEAKER,
    WIRED_HEADPHONES,
    BLUETOOTH_A2DP,
    BLUETOOTH_LE_AUDIO,
    USB_HEADSET,
    USB_DAC,
    LINE_HDMI_DOCK_CAR,
    HEARING_AID,
    OTHER,
    UNKNOWN,
}

/** How confident we are about which processing profile matches this output. */
enum class IdentityConfidence {
    USER_ASSIGNED,
    NAME_MATCH,
    CATEGORY_ONLY,
    UNKNOWN,
}

/** Evidence about the active audio route. Active route is never claimed verified. */
enum class RouteEvidence {
    NO_OUTPUT,
    DETECTED_ROUTE_NOT_VERIFIED,
    ANTICIPATED_ROUTE_NOT_VERIFIED,
}

/** Testable wrapper around Android's AudioDeviceInfo (no Android imports here). */
data class OutputDeviceInfo(
    val type: Int,
    val productName: String?,
    val address: String?,
    val apiLevel: Int,
    val isSink: Boolean = true,
) {
    val displayName: String
        get() = productName?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            ?: "Unknown output"

    /**
     * Stable internal ID. For Bluetooth/LE routes we include a salted hash of
     * the address (never the raw address) to disambiguate identical names.
     * For USB routes the reported address/path can change between ports or
     * reboots, so we identify by type + product name only (less precise, but
     * stable). No raw address is ever stored or logged.
     */
    val deviceId: String
        get() {
            val name = productName?.trim()?.lowercase(Locale.US)
                ?.replace(Regex("[^a-z0-9]+"), "_")
                ?.take(32)
                ?: "unnamed"
            val useAddress = !isUsbType(type)
            val suffix = if (useAddress) saltedAddressHash(address) else "noaddr"
            return "${type}|$name|$suffix"
        }

    /** Address fingerprint used to recognise a rename of the same hardware. */
    val addressFingerprint: String get() =
        if (isUsbType(type)) "" else saltedAddressHash(address)

    companion object {
        // App-local salt; addresses are one-way hashed and never persisted raw.
        private const val ID_SALT = "rythm.output.identity.v1"

        /** USB addresses/paths are not stable across ports/reboots. */
        fun isUsbType(type: Int): Boolean = when (type) {
            11, 12, 22 -> true // USB_DEVICE, USB_ACCESSORY, USB_HEADSET
            else -> false
        }

        fun saltedAddressHash(address: String?): String {
            val normalized = address?.trim()?.lowercase(Locale.US) ?: ""
            val digest = runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest((ID_SALT + "|" + normalized).toByteArray(Charsets.UTF_8))
            }.getOrElse { ByteArray(32) }
            val sb = StringBuilder(12)
            for (i in 0 until 6) sb.append(String.format(Locale.US, "%02x", digest[i]))
            return sb.toString()
        }
    }
}

/**
 * Classifies an output device type, guarding newer type constants by API level.
 * Returns null for call-only routes (SCO, telephony, earpiece) and non-sinks.
 */
fun classifyOutputDevice(info: OutputDeviceInfo): OutputCategory? {
    if (!info.isSink) return null
    val api = info.apiLevel
    return when (info.type) {
        0 -> OutputCategory.UNKNOWN
        2 -> OutputCategory.BUILTIN_SPEAKER // TYPE_BUILTIN_SPEAKER (API 21+)
        3, 4 -> OutputCategory.WIRED_HEADPHONES // TYPE_WIRED_HEADSET, TYPE_WIRED_HEADPHONES
        5, 6, 9, 10, 13, 19, 21 -> OutputCategory.LINE_HDMI_DOCK_CAR
        8 -> OutputCategory.BLUETOOTH_A2DP
        11, 12 -> OutputCategory.USB_DAC // TYPE_USB_DEVICE, TYPE_USB_ACCESSORY
        22 -> if (api >= 26) OutputCategory.USB_HEADSET else OutputCategory.OTHER
        23 -> if (api >= 28) OutputCategory.HEARING_AID else OutputCategory.OTHER
        24 -> if (api >= 28) OutputCategory.BUILTIN_SPEAKER else OutputCategory.OTHER
        26, 27 -> if (api >= 34) OutputCategory.BLUETOOTH_LE_AUDIO else OutputCategory.OTHER
        29 -> if (api >= 34) OutputCategory.LINE_HDMI_DOCK_CAR else OutputCategory.OTHER
        30 -> if (api >= 34) OutputCategory.BLUETOOTH_LE_AUDIO else OutputCategory.OTHER
        31 -> if (api >= 34) OutputCategory.LINE_HDMI_DOCK_CAR else OutputCategory.OTHER
        33 -> if (api >= 34) OutputCategory.HEARING_AID else OutputCategory.OTHER
        34, 35 -> if (api >= 36) OutputCategory.BLUETOOTH_LE_AUDIO else OutputCategory.OTHER
        1, 7, 18 -> null // Earpiece, Bluetooth SCO and telephony are call-only routes.
        25 -> null // TYPE_REMOTE_SUBMIX: virtual capture mix, not a user-facing output.
        else -> OutputCategory.OTHER
    }
}

/** Connection state of a device in the last snapshot. */
enum class OutputConnection { CONNECTED, DISCONNECTED, UNKNOWN }

/** Single device state exposed by AudioOutputMonitor. */
data class OutputDeviceState(
    val device: OutputDeviceInfo,
    val category: OutputCategory,
    val connection: OutputConnection,
    /** True when API 33+ getAudioDevicesForAttributes anticipated this device. */
    val anticipated: Boolean,
    val routeEvidence: RouteEvidence,
    /** Battery percent (0..100) when the platform reports one (Bluetooth, API 30+). */
    val batteryPercent: Int? = null,
)

/** Complete, polling-free snapshot of output devices and route evidence. */
data class OutputSnapshot(
    val devices: List<OutputDeviceState> = emptyList(),
    val routeEvidence: RouteEvidence = RouteEvidence.NO_OUTPUT,
    val apiLevel: Int = 26,
) {
    val connected: List<OutputDeviceState>
        get() = devices.filter { it.connection == OutputConnection.CONNECTED }

    /**
     * Primary device for profile selection and the output card: anticipated if
     * known, else an external output (headphones, Bluetooth, USB...) over the
     * built-in speaker, else the first connected device. Still not proof of the
     * active AudioTrack route.
     */
    val primary: OutputDeviceState?
        get() = connected.firstOrNull { it.anticipated }
            ?: connected.firstOrNull { it.category != OutputCategory.BUILTIN_SPEAKER }
            ?: connected.firstOrNull()

    /** Honest UI label; never claims a verified active AudioTrack route. */
    val routeLabel: String
        get() = when (routeEvidence) {
            RouteEvidence.NO_OUTPUT -> "No output detected"
            RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED -> "Detected, route not verified"
            RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED -> "Anticipated, route not verified"
        }
}

/** Bluetooth playback categories that can report a battery level on API 30+. */
val OutputCategory.isBluetooth: Boolean
    get() = this == OutputCategory.BLUETOOTH_A2DP || this == OutputCategory.BLUETOOTH_LE_AUDIO

/** Battery percent (0..100) for a connected device id, or null when the platform reports none. */
fun OutputSnapshot.batteryFor(deviceId: String?): Int? {
    if (deviceId == null) return null
    return connected.firstOrNull { it.device.deviceId == deviceId }?.batteryPercent
}

private fun OutputCategory.labelFallback(): String = when (this) {
    OutputCategory.BUILTIN_SPEAKER -> "Speaker"
    OutputCategory.WIRED_HEADPHONES -> "Headphones"
    OutputCategory.BLUETOOTH_A2DP -> "Bluetooth"
    OutputCategory.BLUETOOTH_LE_AUDIO -> "LE Audio"
    OutputCategory.USB_HEADSET -> "USB headset"
    OutputCategory.USB_DAC -> "USB device"
    OutputCategory.LINE_HDMI_DOCK_CAR -> "Line / dock"
    OutputCategory.HEARING_AID -> "Hearing aid"
    OutputCategory.OTHER -> "Audio output"
    OutputCategory.UNKNOWN -> "Unknown output"
}
