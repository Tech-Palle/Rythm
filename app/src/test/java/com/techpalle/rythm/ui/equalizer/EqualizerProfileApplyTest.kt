package com.techpalle.rythm.ui.equalizer

import com.techpalle.rythm.domain.EqMode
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
}
