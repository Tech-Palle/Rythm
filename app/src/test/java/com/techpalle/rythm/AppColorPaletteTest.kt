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
            listOf("coral", "ruby", "emerald", "fjord", "sage", "amber", "garnet", "olive", "iris", "sapphire"),
            AppColorPalettes.all.map { it.id },
        )
        assertEquals(10, AppColorPalettes.all.map { it.id }.toSet().size)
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

    @Test
    fun everyPaletteKeepsNeutralBackgroundAndText() {
        // Color is an accent only: backgrounds and text stay neutral for all colors.
        val coral = AppColorPalettes.Coral
        AppColorPalettes.all.forEach { palette ->
            assertEquals(palette.id, coral.dark.surface, palette.dark.surface)
            assertEquals(palette.id, coral.dark.onSurface, palette.dark.onSurface)
            assertEquals(palette.id, coral.light.surface, palette.light.surface)
            assertEquals(palette.id, coral.light.onSurface, palette.light.onSurface)
        }
    }

    @Test
    fun corePalettesShareNeutralCardsAndRestHaveSignatureSurfaces() {
        val coral = AppColorPalettes.Coral
        val coreIds = setOf("coral", "ruby", "emerald")
        val rest = AppColorPalettes.all.filterNot { it.id in coreIds }
        AppColorPalettes.all.filter { it.id in coreIds }.forEach { palette ->
            assertEquals(palette.id, coral.dark.surfaceContainer, palette.dark.surfaceContainer)
            assertEquals(palette.id, coral.light.surfaceContainer, palette.light.surfaceContainer)
        }
        rest.forEach { palette ->
            assertNotEquals(palette.id, coral.dark.surfaceContainer, palette.dark.surfaceContainer)
            assertNotEquals(palette.id, coral.light.surfaceContainer, palette.light.surfaceContainer)
        }
        assertEquals(rest.size, rest.map { it.dark.surfaceContainer }.toSet().size)
        assertEquals(rest.size, rest.map { it.light.surfaceContainer }.toSet().size)
    }
}
