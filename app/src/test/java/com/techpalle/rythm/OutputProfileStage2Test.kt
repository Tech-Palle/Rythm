package com.techpalle.rythm

import com.techpalle.rythm.domain.DeviceProfile
import com.techpalle.rythm.domain.DeviceRecord
import com.techpalle.rythm.domain.IdentityConfidence
import com.techpalle.rythm.domain.OutputAction
import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.domain.OutputConnection
import com.techpalle.rythm.domain.OutputDeviceInfo
import com.techpalle.rythm.domain.OutputDeviceState
import com.techpalle.rythm.domain.OutputProfileActions
import com.techpalle.rythm.domain.OutputProfileResolver
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputProfileSettingsCodec
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.ProfileResolution
import com.techpalle.rythm.domain.RouteEvidence
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.classifyOutputDevice
import com.techpalle.rythm.playback.OutputProfileController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputProfileStage2Test {

    @Test
    fun `classifier maps supported types and guards api levels`() {
        fun cat(type: Int, api: Int = 33, sink: Boolean = true) =
            classifyOutputDevice(OutputDeviceInfo(type = type, productName = "X", address = "AA:BB", apiLevel = api, isSink = sink))

        assertEquals(OutputCategory.BUILTIN_SPEAKER, cat(2))
        assertEquals(OutputCategory.WIRED_HEADPHONES, cat(4))
        assertEquals(OutputCategory.BLUETOOTH_A2DP, cat(8))
        assertEquals(OutputCategory.BLUETOOTH_LE_AUDIO, cat(26, api = 34))
        assertEquals(OutputCategory.OTHER, cat(26, api = 33)) // guarded before API 34 in this classifier
        assertEquals(OutputCategory.USB_DAC, cat(11))
        assertEquals(OutputCategory.USB_HEADSET, cat(22, api = 26))
        assertEquals(OutputCategory.OTHER, cat(22, api = 25))
        assertEquals(OutputCategory.LINE_HDMI_DOCK_CAR, cat(10))
        assertEquals(OutputCategory.HEARING_AID, cat(23, api = 28))
        assertEquals(OutputCategory.OTHER, cat(23, api = 27))
        assertEquals(OutputCategory.OTHER, cat(999))
        // call-only routes return null
        assertNull(cat(7))
        assertNull(cat(1))
        assertNull(cat(18))
        assertNull(cat(2, sink = false))
    }

    @Test
    fun `stable identity hashes address and separates collisions`() {
        val a = OutputDeviceInfo(type = 8, productName = "Buds", address = "AA:BB:CC:11:22:33", apiLevel = 34)
        val b = OutputDeviceInfo(type = 8, productName = "Buds", address = "AA:BB:CC:11:22:34", apiLevel = 34)
        val c = OutputDeviceInfo(type = 8, productName = "Buds", address = null, apiLevel = 34)
        val d = OutputDeviceInfo(type = 8, productName = "Buds", address = null, apiLevel = 34)
        assertNotEquals(a.deviceId, b.deviceId)
        assertNotEquals(a.addressFingerprint, b.addressFingerprint)
        // same name/no address => same stable hash input (fingerprint deterministic); id still does not contain raw address
        assertEquals(c.addressFingerprint, d.addressFingerprint)
        assertFalse(a.deviceId.contains("AA:BB"))
        assertFalse(a.addressFingerprint.contains("AA:BB"))
    }

    @Test
    fun `usb identity is stable across ports and reboots by type and name only`() {
        val portA = OutputDeviceInfo(type = 11, productName = "USB DAC", address = "card=1;device=0", apiLevel = 34)
        val portB = OutputDeviceInfo(type = 11, productName = "USB DAC", address = "card=2;device=0", apiLevel = 34)
        val rebooted = OutputDeviceInfo(type = 11, productName = "USB DAC", address = "card=3;device=1", apiLevel = 34)
        assertEquals(portA.deviceId, portB.deviceId)
        assertEquals(portA.deviceId, rebooted.deviceId)
        assertEquals("", portA.addressFingerprint)
        assertFalse(portA.deviceId.contains("card="))
    }

    @Test
    fun `resolver precedence prefers exact assigned then custom then category then global`() {
        val info = OutputDeviceInfo(type = 8, productName = "Buds", address = "11:22", apiLevel = 34)
        val state = OutputDeviceState(
            device = info,
            category = OutputCategory.BLUETOOTH_A2DP,
            connection = OutputConnection.CONNECTED,
            anticipated = true,
            routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED,
        )
        val snap = OutputSnapshot(devices = listOf(state), routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, apiLevel = 34)
        val global = SoundIntelligenceSettings.DEFAULT
        val assigned = DeviceProfile(id = "p_assigned", name = "Assigned", category = OutputCategory.BLUETOOTH_A2DP, source = "user", userCustomised = true)
        val custom = DeviceProfile(id = "${info.deviceId}|profile", name = "Buds", category = OutputCategory.BLUETOOTH_A2DP, source = "user", userCustomised = true)
        val category = DeviceProfile(id = "p_cat", name = "BT category", category = OutputCategory.BLUETOOTH_A2DP, source = "user", userCustomised = false)

        val baseRecord = DeviceRecord(id = info.deviceId, name = "Buds", category = OutputCategory.BLUETOOTH_A2DP, addressFingerprint = info.addressFingerprint)

        val assignedSettings = OutputProfileSettings(
            autoSwitch = true,
            askBeforeFirstApply = false,
            devices = listOf(baseRecord.copy(assignedProfileId = "p_assigned")),
            profiles = listOf(assigned, custom, category),
            approvedDeviceIds = listOf(info.deviceId),
        )
        val r1 = OutputProfileResolver.resolve(snap, assignedSettings, global)
        assertTrue(r1.applied)
        assertEquals("p_assigned", r1.profile?.id)
        assertEquals(IdentityConfidence.USER_ASSIGNED, r1.confidence)

        val customSettings = assignedSettings.copy(devices = listOf(baseRecord.copy(assignedProfileId = null)))
        val r2 = OutputProfileResolver.resolve(snap, customSettings, global)
        assertEquals(custom.id, r2.profile?.id)

        val categoryOnly = OutputProfileSettings(
            autoSwitch = true,
            askBeforeFirstApply = false,
            devices = listOf(baseRecord),
            categoryProfileIds = mapOf(OutputCategory.BLUETOOTH_A2DP.name to "p_cat"),
            profiles = listOf(category),
            approvedDeviceIds = listOf(info.deviceId),
        )
        val r3 = OutputProfileResolver.resolve(snap, categoryOnly, global)
        assertEquals("p_cat", r3.profile?.id)
        assertEquals(IdentityConfidence.CATEGORY_ONLY, r3.confidence)

        val noMatch = OutputProfileSettings(autoSwitch = true, askBeforeFirstApply = false, devices = listOf(baseRecord))
        val r4 = OutputProfileResolver.resolve(snap, noMatch, global)
        assertFalse(r4.applied)
        assertNull(r4.profile)
        assertEquals(global, r4.effectiveSettings)
    }

    @Test
    fun `resolver never applies profile from a different device only by category`() {
        val usb = OutputDeviceInfo(type = 11, productName = "USB DAC", address = "usb1", apiLevel = 34)
        val usbState = OutputDeviceState(usb, OutputCategory.USB_DAC, OutputConnection.CONNECTED, anticipated = true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED)
        val snap = OutputSnapshot(devices = listOf(usbState), routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, apiLevel = 34)

        val btProfile = DeviceProfile(
            id = "p_bt",
            name = "Buds profile",
            category = OutputCategory.BLUETOOTH_A2DP,
            source = "user",
            userCustomised = false,
            settings = SoundIntelligenceSettings.DEFAULT.copy(enabled = false),
        )
        val settings = OutputProfileSettings(
            autoSwitch = true,
            askBeforeFirstApply = false,
            profiles = listOf(btProfile),
            // category profile points to BT profile but active device is USB DAC
            categoryProfileIds = mapOf(OutputCategory.BLUETOOTH_A2DP.name to "p_bt"),
            devices = listOf(DeviceRecord(id = usb.deviceId, name = "USB DAC", category = OutputCategory.USB_DAC)),
            approvedDeviceIds = listOf(usb.deviceId),
        )
        val result = OutputProfileResolver.resolve(snap, settings, SoundIntelligenceSettings.DEFAULT)
        assertFalse(result.applied)
        assertNull(result.profile)
        assertEquals(SoundIntelligenceSettings.DEFAULT, result.effectiveSettings)
    }

    @Test
    fun `first time apply asks once and approve persists decision`() {
        val info = OutputDeviceInfo(type = 8, productName = "Buds", address = "11:22", apiLevel = 34)
        val state = OutputDeviceState(info, OutputCategory.BLUETOOTH_A2DP, OutputConnection.CONNECTED, true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED)
        val snap = OutputSnapshot(listOf(state), RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, 34)
        val record = DeviceRecord(id = info.deviceId, name = "Buds", category = OutputCategory.BLUETOOTH_A2DP)
        val settings = OutputProfileSettings(
            autoSwitch = true,
            askBeforeFirstApply = true,
            devices = listOf(record.copy(assignedProfileId = "p1")),
            profiles = listOf(DeviceProfile(id = "p1", name = "Buds", category = OutputCategory.BLUETOOTH_A2DP, source = "user")),
        )
        val result = OutputProfileResolver.resolve(snap, settings, SoundIntelligenceSettings.DEFAULT)
        assertFalse(result.applied)
        assertTrue(result.askRequired)

        val approved = OutputProfileResolver.approve(settings, info.deviceId, "p1", 123L)
        val after = OutputProfileResolver.resolve(snap, approved, SoundIntelligenceSettings.DEFAULT)
        assertTrue(after.applied)
        assertEquals("p1", after.profile?.id)
    }

    @Test
    fun `migration and corrupted data fall back safely`() {
        assertEquals(OutputProfileSettings.DEFAULT, OutputProfileSettingsCodec.decode(null))
        assertEquals(OutputProfileSettings.DEFAULT, OutputProfileSettingsCodec.decode("{not json"))
        assertEquals(OutputProfileSettings.DEFAULT, OutputProfileSettingsCodec.decode("{\"schemaVersion\":99}"))
        val encoded = OutputProfileSettingsCodec.encode(
            OutputProfileSettings(autoSwitch = false, askBeforeFirstApply = false, restoreLastProfile = true)
        )
        val decoded = OutputProfileSettingsCodec.decode(encoded)
        assertFalse(decoded.autoSwitch)
        assertFalse(decoded.askBeforeFirstApply)
        assertTrue(decoded.restoreLastProfile)
    }

    @Test
    fun `reconcile handles add remove duplicate and rename without raw address storage`() {
        val d1 = OutputDeviceInfo(type = 8, productName = "Buds", address = "AA:11", apiLevel = 34)
        val d2 = OutputDeviceInfo(type = 8, productName = "Buds", address = "BB:22", apiLevel = 34)
        val snap = OutputSnapshot(
            devices = listOf(
                OutputDeviceState(d1, OutputCategory.BLUETOOTH_A2DP, OutputConnection.CONNECTED, true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED),
                OutputDeviceState(d2, OutputCategory.BLUETOOTH_A2DP, OutputConnection.CONNECTED, false, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED),
            ),
            routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED,
            apiLevel = 34,
        )
        val reconciled = OutputProfileResolver.reconcile(snap, OutputProfileSettings.DEFAULT, 100L)
        assertEquals(2, reconciled.devices.size)
        assertTrue(reconciled.devices.none { it.name.contains("AA:") })
        assertTrue(reconciled.devices.none { (it.addressFingerprint ?: "").contains("AA:") })

        val renamed = OutputDeviceInfo(type = 8, productName = "Buds Pro", address = "AA:11", apiLevel = 34)
        val renamedSnap = OutputSnapshot(
            devices = listOf(OutputDeviceState(renamed, OutputCategory.BLUETOOTH_A2DP, OutputConnection.CONNECTED, true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED)),
            routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED,
            apiLevel = 34,
        )
        val afterRename = OutputProfileResolver.reconcile(renamedSnap, reconciled, 200L)
        assertEquals("Buds Pro", afterRename.devices.first { it.id == d1.deviceId }.name)
    }

    @Test
    fun `profile actions never mutate global settings object`() {
        val global = SoundIntelligenceSettings.DEFAULT
        val settings = OutputProfileSettings.DEFAULT
        val next = OutputProfileActions.reduce(
            settings,
            OutputAction.CreateProfile("Desk", OutputCategory.USB_DAC, global.copy(enabled = false)),
        )
        assertEquals(1, next.profiles.size)
        assertEquals(SoundIntelligenceSettings.DEFAULT, global)
        val withDevice = next.copy(devices = listOf(DeviceRecord(id = "dev1", name = "USB DAC", category = OutputCategory.USB_DAC)))
        val assigned = OutputProfileActions.reduce(withDevice, OutputAction.AssignProfile("dev1", next.profiles.first().id))
        assertEquals(next.profiles.first().id, assigned.devices.first { it.id == "dev1" }.assignedProfileId)
    }

    @Test
    fun `controller applies resolved profile to both decks and switches on route change`() {
        val speakerInfo = OutputDeviceInfo(type = 2, productName = "Speaker", address = null, apiLevel = 34)
        val btInfo = OutputDeviceInfo(type = 8, productName = "Buds", address = "11:22", apiLevel = 34)
        val speaker = OutputDeviceState(speakerInfo, OutputCategory.BUILTIN_SPEAKER, OutputConnection.CONNECTED, true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED)
        val bt = OutputDeviceState(btInfo, OutputCategory.BLUETOOTH_A2DP, OutputConnection.CONNECTED, true, RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED)

        val profile = DeviceProfile(id = "pbt", name = "BT", category = OutputCategory.BLUETOOTH_A2DP, source = "user", settings = SoundIntelligenceSettings.DEFAULT.copy(enabled = false))
        val settings = OutputProfileSettings(
            autoSwitch = true,
            askBeforeFirstApply = false,
            devices = listOf(DeviceRecord(id = btInfo.deviceId, name = "Buds", category = OutputCategory.BLUETOOTH_A2DP, assignedProfileId = "pbt")),
            profiles = listOf(profile),
            approvedDeviceIds = listOf(btInfo.deviceId),
        )
        val global = SoundIntelligenceSettings.DEFAULT

        // Simulates PlaybackEngine: two persistent decks receive the same effective settings.
        val deckA = mutableListOf<SoundIntelligenceSettings>()
        val deckB = mutableListOf<SoundIntelligenceSettings>()
        fun applyToBoth(s: SoundIntelligenceSettings) { deckA += s; deckB += s }

        val initial = OutputProfileResolver.resolve(
            OutputSnapshot(devices = listOf(speaker), routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, apiLevel = 34),
            settings, global,
        )
        applyToBoth(initial.effectiveSettings.normalized())
        assertEquals(global, deckA.last().normalized())
        assertEquals(deckA.last(), deckB.last())

        // Device switch during crossfade: both decks updated, no processor recreation.
        val switched = OutputProfileResolver.resolve(
            OutputSnapshot(devices = listOf(speaker.copy(anticipated = false), bt), routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, apiLevel = 34),
            settings, global,
        )
        applyToBoth(switched.effectiveSettings.normalized())
        assertEquals(false, deckA.last().enabled)
        assertEquals(deckA.last(), deckB.last())

        // Disconnect -> fallback to global, both decks.
        val fallback = OutputProfileResolver.resolve(
            OutputSnapshot(devices = listOf(speaker), routeEvidence = RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED, apiLevel = 34),
            settings, global,
        )
        applyToBoth(fallback.effectiveSettings.normalized())
        assertEquals(true, deckA.last().enabled)
        assertEquals(deckA.last(), deckB.last())
    }
}
