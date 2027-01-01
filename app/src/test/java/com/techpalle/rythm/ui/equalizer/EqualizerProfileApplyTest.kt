package com.techpalle.rythm.ui.equalizer

import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricProfile
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** PR #54 regression F-07: explicit profile import/select must enable the EQ. */
class EqualizerProfileApplyTest {

    private fun sampleProfile(name: String = "AutoEq HP") = ParametricProfile(
        name = name,
        source = "AutoEq",
        settings = ParametricSettings(
            filters = listOf(
                ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 3f, 1.41f),
            ),
            profilePreampDb = -3f,
        ),
    )

    @Test
    fun `confirm import enables the master switch and switches to parametric`() {
        val off = SoundIntelligenceSettings(enabled = false, activeMode = EqMode.GRAPHIC)
        val profile = sampleProfile()
        val next = applyImportedProfile(off, profile)
        assertTrue("import must enable the EQ", next.enabled)
        assertEquals(EqMode.PARAMETRIC, next.activeMode)
        assertEquals(profile.settings.filters.first(), next.parametric.filters.first())
        assertEquals(1, next.importedProfiles.size)
    }

    @Test
    fun `selecting a saved profile enables the master switch even when it was off`() {
        val profile = sampleProfile()
        val off = SoundIntelligenceSettings(
            enabled = false,
            activeMode = EqMode.GRAPHIC,
            importedProfiles = listOf(profile),
        )
        val next = selectImportedProfile(off, profile.name)
        assertTrue("profile selection must enable the EQ", next.enabled)
        assertEquals(EqMode.PARAMETRIC, next.activeMode)
        assertEquals(profile.settings.filters.first(), next.parametric.filters.first())

        val missing = selectImportedProfile(off, "does not exist")
        assertFalse(missing.enabled)
        assertEquals(off, missing)
    }

    @Test
    fun `tapping a preset chip in parametric mode switches to graphic and applies the preset`() {
        val parametric = SoundIntelligenceSettings(
            enabled = true,
            activeMode = EqMode.PARAMETRIC,
            graphic = EqualizerSettings().selectPreset(EqPreset.FLAT),
        )
        val next = selectPresetModeAware(parametric, EqPreset.BASS_BOOST)
        assertEquals(EqMode.GRAPHIC, next.activeMode)
        assertEquals(EqPreset.BASS_BOOST, next.graphic.preset)
        assertEquals(EqPreset.BASS_BOOST.bands, next.graphic.bands)
        // The parametric bank is untouched (no graphic bands routed into filters).
        assertEquals(parametric.parametric, next.parametric)
    }

    @Test
    fun `reset flat in parametric mode switches to graphic and clears bands`() {
        val parametric = SoundIntelligenceSettings(
            enabled = true,
            activeMode = EqMode.PARAMETRIC,
            graphic = EqualizerSettings().selectPreset(EqPreset.BASS_BOOST),
        )
        val next = resetFlatModeAware(parametric)
        assertEquals(EqMode.GRAPHIC, next.activeMode)
        assertEquals(EqPreset.FLAT, next.graphic.preset)
        assertEquals(EqualizerSettings.DEFAULT_BANDS, next.graphic.bands)
    }

    @Test
    fun `preset tap in graphic mode keeps graphic mode`() {
        val graphic = SoundIntelligenceSettings(enabled = true, activeMode = EqMode.GRAPHIC)
        val next = selectPresetModeAware(graphic, EqPreset.VOCAL)
        assertEquals(EqMode.GRAPHIC, next.activeMode)
        assertEquals(EqPreset.VOCAL, next.graphic.preset)
    }
}
