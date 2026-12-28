package com.techpalle.rythm

import androidx.compose.ui.graphics.Color
import com.techpalle.rythm.ui.player.AuraSkinLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraSkinLogicTest {
    @Test
    fun waveAmplitude_isDeterministicAndBounded() {
        val first = AuraSkinLogic.waveAmplitude(songId = 7L, index = 5, count = 32, phaseTurns = 0.4f, motion = 1f)
        val second = AuraSkinLogic.waveAmplitude(songId = 7L, index = 5, count = 32, phaseTurns = 0.4f, motion = 1f)
        assertEquals(first, second, 0f)
        assertTrue(first in 0.08f..1f)
        for (i in 0 until 32) {
            val a = AuraSkinLogic.waveAmplitude(songId = 99L, index = i, count = 32, phaseTurns = 0.3f, motion = 1f)
            assertTrue("bar $i out of range: $a", a in 0.08f..1f)
        }
    }

    @Test
    fun waveAmplitude_usesSongSeedAndBarPosition() {
        val a = AuraSkinLogic.waveAmplitude(songId = 1L, index = 4, count = 32, phaseTurns = 0f, motion = 0f)
        val b = AuraSkinLogic.waveAmplitude(songId = 2L, index = 4, count = 32, phaseTurns = 0f, motion = 0f)
        val c = AuraSkinLogic.waveAmplitude(songId = 1L, index = 9, count = 32, phaseTurns = 0f, motion = 0f)
        assertNotEquals(a, b, 0.0001f)
        assertNotEquals(a, c, 0.0001f)
    }

    @Test
    fun waveAmplitude_motionDrivesWobbleAndPausedIgnoresPhase() {
        val base = AuraSkinLogic.waveAmplitude(songId = 5L, index = 12, count = 32, phaseTurns = 0.1f, motion = 0f)
        val sameButOtherPhase = AuraSkinLogic.waveAmplitude(songId = 5L, index = 12, count = 32, phaseTurns = 0.6f, motion = 0f)
        assertEquals(base, sameButOtherPhase, 0.00001f)

        val liveA = AuraSkinLogic.waveAmplitude(songId = 5L, index = 12, count = 32, phaseTurns = 0.1f, motion = 1f)
        val liveB = AuraSkinLogic.waveAmplitude(songId = 5L, index = 12, count = 32, phaseTurns = 0.6f, motion = 1f)
        assertNotEquals(liveA, liveB, 0.0001f)
    }

    @Test
    fun waveAmplitude_clampsIndexAndCountAndMotion() {
        val clamped = AuraSkinLogic.waveAmplitude(songId = 3L, index = 999, count = 1, phaseTurns = 0f, motion = 2.5f)
        assertTrue(clamped in 0.08f..1f)
        val negative = AuraSkinLogic.waveAmplitude(songId = 3L, index = -4, count = 1, phaseTurns = 0f, motion = -3f)
        assertTrue(negative in 0.08f..1f)
        val zeroCount = AuraSkinLogic.waveAmplitude(songId = 3L, index = 0, count = 0, phaseTurns = 0f, motion = 0f)
        assertTrue(zeroCount in 0.08f..1f)
    }

    @Test
    fun hslRoundTrip_preservesHueSaturationAndLightness() {
        val original = Color(0xFF3D8BFF)
        val hsl = AuraSkinLogic.toHsl(original)
        val rebuilt = AuraSkinLogic.fromHsl(hsl.hue, hsl.saturation, hsl.lightness)
        assertEquals(original.red, rebuilt.red, 0.002f)
        assertEquals(original.green, rebuilt.green, 0.002f)
        assertEquals(original.blue, rebuilt.blue, 0.002f)
    }

    @Test
    fun vividAccent_achromaticArtworkFallsBackToAppPaletteHue() {
        val base = Color(0xFF4FC7D1)
        val result = AuraSkinLogic.vividAccent(Color(0xFF7A7A7A), base)
        val baseHsl = AuraSkinLogic.toHsl(base)
        val resultHsl = AuraSkinLogic.toHsl(result)
        assertEquals(baseHsl.hue, resultHsl.hue, 1.5f)
        assertTrue("saturation too low: ${resultHsl.saturation}", resultHsl.saturation >= 0.60f)
        assertTrue("lightness out of band: ${resultHsl.lightness}", resultHsl.lightness in 0.59f..0.69f)
    }

    @Test
    fun vividAccent_liftsMutedArtworkHueIntoVividBand() {
        val base = Color(0xFF4FC7D1)
        // Dusty rose: keeps a warm hue but low saturation and middling lightness.
        val dusty = Color(0xFFC08A8A)
        val result = AuraSkinLogic.vividAccent(dusty, base)
        val dustyHsl = AuraSkinLogic.toHsl(dusty)
        val resultHsl = AuraSkinLogic.toHsl(result)
        assertEquals(dustyHsl.hue, resultHsl.hue, 2f)
        assertTrue("saturation should rise: ${resultHsl.saturation}", resultHsl.saturation >= 0.67f)
        assertTrue("saturation should stay capped: ${resultHsl.saturation}", resultHsl.saturation <= 0.87f)
        assertTrue("lightness should stay luminous: ${resultHsl.lightness}", resultHsl.lightness in 0.57f..0.69f)
    }

    @Test
    fun vividAccent_liftsVeryDarkArtworkToReadableAccent() {
        val darkPurple = Color(0xFF200040)
        val result = AuraSkinLogic.vividAccent(darkPurple, Color(0xFF4FC7D1))
        val resultHsl = AuraSkinLogic.toHsl(result)
        assertTrue(resultHsl.lightness in 0.57f..0.69f)
        assertEquals(270f, resultHsl.hue, 4f)
    }

    @Test
    fun companions_areDistinctFromAccentAndEachOther() {
        val accent = Color(0xFF4FC7D1)
        val warm = AuraSkinLogic.warmCompanion(accent)
        val cool = AuraSkinLogic.coolCompanion(accent)
        assertNotEquals(accent, warm)
        assertNotEquals(accent, cool)
        assertNotEquals(warm, cool)
        val accentHsl = AuraSkinLogic.toHsl(accent)
        val warmHsl = AuraSkinLogic.toHsl(warm)
        assertEquals(34f, (accentHsl.hue - warmHsl.hue + 360f) % 360f, 1.5f)
        assertTrue(warmHsl.saturation >= 0.55f)
        // Indigo companion pulls the cool orb toward the blue-violet side of the wheel.
        val coolHsl = AuraSkinLogic.toHsl(cool)
        assertTrue(cool.blue > cool.red)
        assertTrue("cool hue should differ from accent: ${coolHsl.hue} vs ${accentHsl.hue}", coolHsl.hue > accentHsl.hue)
    }
}
