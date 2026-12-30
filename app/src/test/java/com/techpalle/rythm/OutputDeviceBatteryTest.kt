package com.techpalle.rythm

import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.domain.OutputConnection
import com.techpalle.rythm.domain.OutputDeviceInfo
import com.techpalle.rythm.domain.OutputDeviceState
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.RouteEvidence
import com.techpalle.rythm.domain.batteryFor
import com.techpalle.rythm.domain.isBluetooth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputDeviceBatteryTest {

    private fun state(
        type: Int,
        name: String,
        category: OutputCategory,
        battery: Int? = null,
        anticipated: Boolean = false,
    ): OutputDeviceState = OutputDeviceState(
        device = OutputDeviceInfo(type = type, productName = name, address = null, apiLevel = 33),
        category = category,
        connection = OutputConnection.CONNECTED,
        anticipated = anticipated,
        routeEvidence = RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED,
        batteryPercent = battery,
    )

    @Test
    fun `battery is returned for the matching connected device only`() {
        val buds = state(8, "Buds", OutputCategory.BLUETOOTH_A2DP, battery = 82)
        val speaker = state(2, "Speaker", OutputCategory.BUILTIN_SPEAKER)
        val snapshot = OutputSnapshot(devices = listOf(buds, speaker))

        assertEquals(82, snapshot.batteryFor(buds.device.deviceId))
        assertNull(snapshot.batteryFor(speaker.device.deviceId))
        assertNull(snapshot.batteryFor("missing"))
        assertNull(snapshot.batteryFor(null))
    }

    @Test
    fun `bluetooth categories are identified without including wired or usb`() {
        assertTrue(OutputCategory.BLUETOOTH_A2DP.isBluetooth)
        assertTrue(OutputCategory.BLUETOOTH_LE_AUDIO.isBluetooth)
        assertFalse(OutputCategory.WIRED_HEADPHONES.isBluetooth)
        assertFalse(OutputCategory.USB_DAC.isBluetooth)
        assertFalse(OutputCategory.BUILTIN_SPEAKER.isBluetooth)
        assertFalse(OutputCategory.UNKNOWN.isBluetooth)
    }

    @Test
    fun `remote submix is ignored so it cannot become the primary output`() {
        val submix = OutputDeviceInfo(type = 25, productName = "remote-submix", address = null, apiLevel = 33)
        val buds = state(8, "Buds", OutputCategory.BLUETOOTH_A2DP, anticipated = true)
        assertNull(com.techpalle.rythm.domain.classifyOutputDevice(submix))
        val snapshot = OutputSnapshot(devices = listOf(buds))
        assertEquals("Buds", snapshot.primary?.device?.displayName)
    }

    @Test
    fun `external output is preferred over the built-in speaker`() {
        val speaker = state(2, "Phone", OutputCategory.BUILTIN_SPEAKER)
        val buds = state(8, "Buds", OutputCategory.BLUETOOTH_A2DP)
        val wired = state(4, "Wired", OutputCategory.WIRED_HEADPHONES)
        assertEquals("Buds", OutputSnapshot(devices = listOf(speaker, buds)).primary?.device?.displayName)
        assertEquals("Wired", OutputSnapshot(devices = listOf(speaker, wired)).primary?.device?.displayName)
        assertEquals("Buds", OutputSnapshot(devices = listOf(speaker, buds, wired)).primary?.device?.displayName)
        assertEquals("Phone", OutputSnapshot(devices = listOf(speaker)).primary?.device?.displayName)
        val anticipatedSpeaker = state(2, "Phone", OutputCategory.BUILTIN_SPEAKER, anticipated = true)
        assertEquals(
            "Phone",
            OutputSnapshot(devices = listOf(anticipatedSpeaker, buds)).primary?.device?.displayName,
        )
    }

    @Test
    fun `snapshot equality changes when a battery level changes`() {
        val before = OutputSnapshot(devices = listOf(state(8, "Buds", OutputCategory.BLUETOOTH_A2DP, battery = 80)))
        val after = OutputSnapshot(devices = listOf(state(8, "Buds", OutputCategory.BLUETOOTH_A2DP, battery = 79)))
        assertTrue(before != after)
        assertEquals(80, before.batteryFor(before.connected.single().device.deviceId))
        assertEquals(79, after.batteryFor(after.connected.single().device.deviceId))
    }
}
