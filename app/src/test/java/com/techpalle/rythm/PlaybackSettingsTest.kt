package com.techpalle.rythm

import com.techpalle.rythm.domain.PlaybackSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSettingsTest {

    @Test
    fun `defaults have gapless on, crossfade off and both resume options off`() {
        val defaults = PlaybackSettings()
        assertTrue(defaults.gapless)
        assertEquals(0f, defaults.crossfadeSeconds, 0.001f)
        assertFalse(defaults.resumeOnHeadsetConnect)
        assertFalse(defaults.resumeOnAppOpen)
        assertTrue(defaults.allowSystemSoundEffects)
        assertTrue(defaults.gaplessEffective)
    }

    @Test
    fun `system sound effects setting is preserved when normalized`() {
        val off = PlaybackSettings(allowSystemSoundEffects = false).normalized()
        assertFalse(off.allowSystemSoundEffects)
        assertTrue(PlaybackSettings(crossfadeSeconds = 99f).normalized().allowSystemSoundEffects)
    }

    @Test
    fun `crossfade normalizes to 0 through 12 in half second steps`() {
        assertEquals(0f, PlaybackSettings.normalizeCrossfadeSeconds(-2f), 0.001f)
        assertEquals(0f, PlaybackSettings.normalizeCrossfadeSeconds(0.24f), 0.001f)
        assertEquals(0.5f, PlaybackSettings.normalizeCrossfadeSeconds(0.25f), 0.001f)
        assertEquals(3f, PlaybackSettings.normalizeCrossfadeSeconds(3.2f), 0.001f)
        assertEquals(12f, PlaybackSettings.normalizeCrossfadeSeconds(99f), 0.001f)
        assertEquals(0f, PlaybackSettings.normalizeCrossfadeSeconds(Float.NaN), 0.001f)
        assertEquals("3.0s", PlaybackSettings.formatSeconds(3f))
    }

    @Test
    fun `crossfade presets match the picker options`() {
        assertEquals(listOf(0f, 2f, 4f, 6f, 8f, 12f), PlaybackSettings.CROSSFADE_PRESETS)
        assertEquals("6.0s", PlaybackSettings.formatSeconds(6f))
        assertEquals("0.0s", PlaybackSettings.formatSeconds(0f))
    }

    @Test
    fun `crossfade above off overrides gapless and restores it when turned off`() {
        val withCrossfade = PlaybackSettings(gapless = true, crossfadeSeconds = 3f)
        assertEquals(3f, withCrossfade.effectiveCrossfadeSeconds, 0.001f)
        assertTrue(withCrossfade.crossfadeActive)
        assertFalse(withCrossfade.gaplessEffective)
        assertFalse(withCrossfade.gapEffective)

        val crossfadeOff = withCrossfade.copy(crossfadeSeconds = 0f)
        assertFalse(crossfadeOff.crossfadeActive)
        assertTrue(crossfadeOff.gaplessEffective)
        assertFalse(crossfadeOff.gapEffective)

        val gaplessOff = PlaybackSettings(gapless = false, crossfadeSeconds = 0f)
        assertFalse(gaplessOff.gaplessEffective)
        assertTrue(gaplessOff.gapEffective)

        val gaplessOffCrossfadeOn = PlaybackSettings(gapless = false, crossfadeSeconds = 3f)
        assertFalse(gaplessOffCrossfadeOn.gaplessEffective)
        assertFalse(gaplessOffCrossfadeOn.gapEffective)
    }
}
