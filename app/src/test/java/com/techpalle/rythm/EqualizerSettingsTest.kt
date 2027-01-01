package com.techpalle.rythm

import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqualizerSettingsCodec
import com.techpalle.rythm.domain.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerSettingsTest {

    @Test
    fun `defaults match documented values`() {
        val defaults = EqualizerSettings()
        // New users start with the EQ off and flat.
        assertFalse(defaults.enabled)
        assertEquals(EqualizerSettings.DEFAULT_BANDS, defaults.bands)
        assertEquals(EqPreset.FLAT, defaults.preset)
        assertEquals(0f, defaults.bassBoost, 0.001f)
        assertEquals(0f, defaults.soundstageWidth, 0.001f)
        assertEquals(0f, defaults.preampDb, 0.001f)
        assertTrue(defaults.limiterEnabled)
    }

    @Test
    fun `preset tables match the specification`() {
        assertEquals(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), EqPreset.FLAT.bands)
        assertEquals(listOf(4f, 3f, 2f, 1f, 0f, 0f, 1f, 2f, 3f, 2f), EqPreset.WARM_STUDIO.bands)
        assertEquals(listOf(5.5f, 5f, 3.5f, 2f, 0f, 0f, 0.5f, 1f, 1f, 0.5f), EqPreset.BASS_BOOST.bands)
        assertEquals(listOf(-2f, -1.5f, 0f, 1.5f, 3f, 4.5f, 4f, 2.5f, 1f, 0f), EqPreset.VOCAL.bands)
        assertEquals(listOf(2.5f, 2f, 1f, 0.5f, 1f, 1.5f, 2.5f, 3f, 3.5f, 2f), EqPreset.ACOUSTIC.bands)
        assertEquals(null, EqPreset.CUSTOM.bands)
        val names = listOf(
            "Flat", "Warm Studio", "Bass Boost", "Vocal", "Acoustic",
            "Rock", "Electronic", "Jazz", "Classical", "Late Night", "Custom",
        )
        assertEquals(11, EqPreset.entries.size)
        assertEquals(11, names.size)
        // Every non-custom preset has 10 finite band values within +-12 dB.
        for (preset in EqPreset.entries) {
            val bands = preset.bands ?: continue
            assertEquals(10, bands.size)
            assertTrue(bands.all { it.isFinite() && it >= -12f && it <= 12f })
        }
    }

    @Test
    fun `band values clamp to minus twelve and twelve with half db steps`() {
        assertEquals(-12f, EqualizerSettings.normalizeBand(-50f), 0.001f)
        assertEquals(12f, EqualizerSettings.normalizeBand(50f), 0.001f)
        assertEquals(3.5f, EqualizerSettings.normalizeBand(3.3f), 0.001f)
        assertEquals(-2.5f, EqualizerSettings.normalizeBand(-2.4f), 0.001f)
        assertEquals(0f, EqualizerSettings.normalizeBand(Float.NaN), 0.001f)
        assertEquals(0f, EqualizerSettings.normalizeBand(Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(0f, EqualizerSettings.normalizeBand(0.24f), 0.001f)
        assertEquals(0.5f, EqualizerSettings.normalizeBand(0.26f), 0.001f)
        assertEquals(-0.5f, EqualizerSettings.normalizeBand(-0.26f), 0.001f)
        assertEquals(0f, EqualizerSettings.normalizeBand(-0.2f), 0.001f)
    }

    @Test
    fun `normalization sanitizes every field and repairs the preset`() {
        val dirty = EqualizerSettings(
            enabled = false,
            bands = listOf(99f, -99f, 3.3f, Float.NaN),
            preset = EqPreset.VOCAL,
            bassBoost = 999f,
            soundstageWidth = -5f,
            preampDb = 9f,
            limiterEnabled = false,
        )
        val clean = dirty.normalized()
        assertFalse(clean.enabled)
        assertEquals(10, clean.bands.size)
        assertEquals(12f, clean.bands[0], 0.001f)
        assertEquals(-12f, clean.bands[1], 0.001f)
        assertEquals(3.5f, clean.bands[2], 0.001f)
        assertEquals(0f, clean.bands[3], 0.001f)
        assertEquals(0f, clean.bands[9], 0.001f)
        assertEquals(EqPreset.CUSTOM, clean.preset)
        assertEquals(100f, clean.bassBoost, 0.001f)
        assertEquals(0f, clean.soundstageWidth, 0.001f)
        assertEquals(9f, clean.preampDb, 0.001f)
        assertFalse(clean.limiterEnabled)
        // Invalid defaults for percentage fields fall back when not finite.
        assertEquals(35f, EqualizerSettings.normalizePercent(Float.NaN, 35f), 0.001f)
        assertEquals(20f, EqualizerSettings.normalizePercent(Float.POSITIVE_INFINITY, 20f), 0.001f)
    }

    @Test
    fun `preset selection updates all bands and custom keeps current values`() {
        val selected = EqualizerSettings().selectPreset(EqPreset.VOCAL)
        assertEquals(EqPreset.VOCAL, selected.preset)
        assertEquals(EqPreset.VOCAL.bands, selected.bands)

        val edited = selected.withBand(0, 1.5f)
        assertEquals(EqPreset.CUSTOM, edited.preset)
        assertEquals(1.5f, edited.bands[0], 0.001f)
        // Other bands are preserved.
        assertEquals(selected.bands.drop(1), edited.bands.drop(1))

        val custom = edited.selectPreset(EqPreset.CUSTOM)
        assertEquals(EqPreset.CUSTOM, custom.preset)
        assertEquals(edited.bands, custom.bands)
    }

    @Test
    fun `manual band edit on flat switches to custom and reset flat returns to zero`() {
        val flat = EqualizerSettings().selectPreset(EqPreset.FLAT)
        val changed = flat.withBand(5, 2f)
        assertEquals(EqPreset.CUSTOM, changed.preset)
        val backToZero = changed.withBand(5, 0f)
        assertEquals(EqPreset.CUSTOM, backToZero.preset)

        val boosted = EqualizerSettings().selectPreset(EqPreset.BASS_BOOST)
        val reset = boosted.resetFlat()
        assertEquals(EqPreset.FLAT, reset.preset)
        assertEquals(EqualizerSettings.DEFAULT_BANDS, reset.bands)
        assertEquals(boosted.bassBoost, reset.bassBoost, 0.001f)
    }

    @Test
    fun `out of range band index is ignored safely`() {
        val settings = EqualizerSettings().selectPreset(EqPreset.WARM_STUDIO)
        assertEquals(settings, settings.withBand(-1, 6f))
        assertEquals(settings, settings.withBand(10, 6f))
    }

    @Test
    fun `preamp maps decibels to linear amplitude`() {
        assertEquals(1f, EqualizerSettings.preampLinearFor(0f), 0.0001f)
        assertEquals(1.9953f, EqualizerSettings.preampLinearFor(6f), 0.001f)
        assertEquals(0.5012f, EqualizerSettings.preampLinearFor(-6f), 0.001f)
        assertEquals(1.0593f, EqualizerSettings.preampLinearFor(0.5f), 0.001f)
        assertEquals(-20f, EqualizerSettings.normalizePreamp(-20f), 0.001f)
        assertEquals(-24f, EqualizerSettings.normalizePreamp(-99f), 0.001f)
        assertEquals(12f, EqualizerSettings.normalizePreamp(99f), 0.001f)
        assertEquals(3.9811f, EqualizerSettings.preampLinearFor(12f), 0.001f)
        assertEquals(0.0631f, EqualizerSettings.preampLinearFor(-24f), 0.001f)
        assertEquals(1f, EqualizerSettings.preampLinearFor(Float.NaN), 0.0001f)
    }

    @Test
    fun `bass boost percent maps monotonically to zero through eight db`() {
        assertEquals(0f, EqualizerSettings.bassBoostDbFor(0f), 0.0001f)
        assertEquals(2.8f, EqualizerSettings.bassBoostDbFor(35f), 0.0001f)
        assertEquals(8f, EqualizerSettings.bassBoostDbFor(100f), 0.0001f)
        var previous = -1f
        for (percent in 0..100) {
            val db = EqualizerSettings.bassBoostDbFor(percent.toFloat())
            assertTrue(db >= previous)
            previous = db
        }
        assertEquals(0f, EqualizerSettings.bassBoostDbFor(Float.NaN), 0.0001f)
    }

    @Test
    fun `soundstage width maps 0 and 100 percent correctly and is monotonic`() {
        // 0 means no effect (side gain 1.0); 100 widens to side gain 1.8.
        assertEquals(1f, EqualizerSettings.sideGainFor(0f), 0.0001f)
        assertEquals(1.8f, EqualizerSettings.sideGainFor(100f), 0.0001f)
        assertEquals(1.4f, EqualizerSettings.sideGainFor(50f), 0.0001f)
        assertEquals(1f, EqualizerSettings.sideGainFor(Float.NaN), 0.0001f)
        var previous = 0f
        for (percent in 0..100) {
            val gain = EqualizerSettings.sideGainFor(percent.toFloat())
            assertTrue(gain >= previous)
            previous = gain
        }
    }

    @Test
    fun `formatting of band and preamp labels`() {
        assertEquals("0", EqualizerSettings.formatBandDbShort(0f))
        assertEquals("+4", EqualizerSettings.formatBandDbShort(4f))
        assertEquals("-2.5", EqualizerSettings.formatBandDbShort(-2.5f))
        assertEquals("+1.5", EqualizerSettings.formatBandDbShort(1.6f))
        assertEquals("0.0 dB", EqualizerSettings.formatPreampDb(0f))
        assertEquals("+1.5 dB", EqualizerSettings.formatPreampDb(1.5f))
        assertEquals("-2.0 dB", EqualizerSettings.formatPreampDb(-2f))
    }

    @Test
    fun `codec round trips normalized settings`() {
        val original = EqualizerSettings()
            .selectPreset(EqPreset.ACOUSTIC)
            .withBassBoost(70f)
            .withSoundstageWidth(55f)
            .withPreampDb(-1.5f)
            .withLimiterEnabled(false)
            .withEnabled(false)
        val decoded = EqualizerSettingsCodec.decode(EqualizerSettingsCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun `codec fallback and validation for corrupt or partial data`() {
        assertEquals(EqualizerSettings(), EqualizerSettingsCodec.decode(null))
        assertEquals(EqualizerSettings(), EqualizerSettingsCodec.decode(""))
        assertEquals(EqualizerSettings(), EqualizerSettingsCodec.decode("{not json"))
        assertEquals(EqualizerSettings(), EqualizerSettingsCodec.decode("{\"preset\":\"UNKNOWN\"}"))
        assertEquals(EqualizerSettings(), EqualizerSettingsCodec.decode("{\"bands\":\"oops\"}"))

        val partial = EqualizerSettingsCodec.decode("{\"enabled\":false}")
        assertFalse(partial.enabled)
        assertEquals(EqualizerSettings.DEFAULT_BANDS, partial.bands)
        assertEquals(EqPreset.FLAT, partial.preset)
        assertEquals(0f, partial.bassBoost, 0.001f)

        val wild = EqualizerSettingsCodec.decode(
            "{\"bands\":[99,-99,3.3],\"bassBoost\":300,\"soundstageWidth\":-4,\"preampDb\":44,\"preset\":\"WARM_STUDIO\"}",
        )
        assertEquals(10, wild.bands.size)
        assertEquals(12f, wild.bands[0], 0.001f)
        assertEquals(-12f, wild.bands[1], 0.001f)
        assertEquals(3.5f, wild.bands[2], 0.001f)
        assertEquals(100f, wild.bassBoost, 0.001f)
        assertEquals(0f, wild.soundstageWidth, 0.001f)
        assertEquals(12f, wild.preampDb, 0.001f)
        assertEquals(EqPreset.CUSTOM, wild.preset)
    }
}
