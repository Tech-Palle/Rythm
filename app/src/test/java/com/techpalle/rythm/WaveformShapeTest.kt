package com.techpalle.rythm

import com.techpalle.rythm.ui.player.WaveformShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks the decorative Cinema waveform: size, range, determinism and the design reference. */
class WaveformShapeTest {

    @Test
    fun `shape always has 36 bars`() {
        assertEquals(36, WaveformShape.BAR_COUNT)
        assertEquals(36, WaveformShape.forSong(0L).size)
        assertEquals(36, WaveformShape.forSong(Long.MAX_VALUE).size)
    }

    @Test
    fun `same song id produces the same shape`() {
        assertEquals(WaveformShape.forSong(42L), WaveformShape.forSong(42L))
    }

    @Test
    fun `different song ids produce different shapes`() {
        assertNotEquals(WaveformShape.forSong(1L), WaveformShape.forSong(2L))
    }

    @Test
    fun `bar heights stay inside the design range`() {
        listOf(0L, 1L, 7L, 99L, 123_456L, Long.MAX_VALUE).forEach { id ->
            WaveformShape.forSong(id).forEach { fraction ->
                assertTrue("bar $fraction out of range for $id", fraction in 0.24f..0.96f)
            }
        }
    }

    @Test
    fun `reference list matches the design percentages`() {
        assertEquals(36, WaveformShape.REFERENCE.size)
        WaveformShape.REFERENCE.forEach { fraction ->
            assertTrue(fraction in 0.24f..0.96f)
        }
        assertEquals(0.24f, WaveformShape.REFERENCE.first(), 0.0001f)
        assertEquals(0.30f, WaveformShape.REFERENCE.last(), 0.0001f)
    }
}
