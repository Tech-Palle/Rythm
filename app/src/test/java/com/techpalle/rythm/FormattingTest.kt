package com.techpalle.rythm

import com.techpalle.rythm.ui.components.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {

    @Test
    fun `zero and negative clamp to 0_00`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:00", formatDuration(-5_000))
    }

    @Test
    fun `under a minute shows seconds only`() {
        assertEquals("0:09", formatDuration(9_000))
        assertEquals("0:59", formatDuration(59_999))
    }

    @Test
    fun `minutes and seconds`() {
        assertEquals("1:00", formatDuration(60_000))
        assertEquals("3:45", formatDuration(225_000))
        assertEquals("59:59", formatDuration(3_599_000))
    }

    @Test
    fun `an hour or more uses h_mm_ss`() {
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("1:01:01", formatDuration(3_661_000))
        assertEquals("12:34:56", formatDuration(45_296_000))
    }
}
