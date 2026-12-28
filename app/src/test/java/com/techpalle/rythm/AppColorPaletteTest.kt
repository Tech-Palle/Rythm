package com.techpalle.rythm

import com.techpalle.rythm.ui.theme.AppColorPalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppColorPaletteTest {

    @Test
    fun defaultPaletteIsCoral() {
        assertEquals("coral", AppColorPalettes.default.id)
        assertEquals(AppColorPalettes.Coral, AppColorPalettes.all.first())
    }

    @Test
    fun allExpectedPalettesAreRegisteredInOrder() {
        assertEquals(
            listOf("coral", "fjord", "sage", "amber", "garnet", "olive", "iris", "sapphire"),
            AppColorPalettes.all.map { it.id },
        )
        assertEquals(8, AppColorPalettes.all.map { it.id }.toSet().size)
    }

    @Test
    fun unknownIdFallsBackToDefault() {
        assertEquals(AppColorPalettes.Coral, AppColorPalettes.byId("not-a-color"))
        assertEquals(AppColorPalettes.Fjord, AppColorPalettes.byId("fjord"))
    }

    @Test
    fun everyPaletteHasDistinctAccentForLightAndDark() {
        AppColorPalettes.all.forEach { palette ->
            assertNotEquals(palette.id, palette.dark.primary, palette.light.primary)
            assertNotEquals(palette.id, palette.dark.surface, palette.light.surface)
            assertNotEquals(palette.id, palette.swatch, palette.dark.background)
        }
    }
}
