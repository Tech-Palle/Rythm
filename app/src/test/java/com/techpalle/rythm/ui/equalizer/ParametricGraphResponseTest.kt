package com.techpalle.rythm.ui.equalizer

import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.domain.parametricFiltersResponseDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** F-04: the parametric graph must plot the net response (filters + headroom). */
class ParametricGraphResponseTest {

    @Test
    fun `plotted curve equals filter response plus auto headroom offset`() {
        val filters = ParametricSettings.defaultFilters().mapIndexed { index, filter ->
            if (index == 5) {
                ParametricFilter(true, filter.type, 1000f, 6f, 1.41f)
            } else {
                filter
            }
        }
        val settings = ParametricSettings(filters = filters)
        val fs = ParametricSettings.PREVIEW_SAMPLE_RATE
        val headroom = computeAutoHeadroom(settings, fs)
        assertEquals(-6f, headroom.totalPreampDb, 0.05f)

        val points = 128
        val out = FloatArray(points)
        computeParametricResponse(filters, out, fs, headroom.totalPreampDb)

        val ratio = ParametricFilter.MAX_FREQUENCY_HZ / ParametricFilter.MIN_FREQUENCY_HZ
        var checked = 0
        for (i in 0 until points) {
            val t = i.toFloat() / (points - 1).toFloat()
            val hz = ParametricFilter.MIN_FREQUENCY_HZ * Math.pow(ratio.toDouble(), t.toDouble()).toFloat()
            val expected = (parametricFiltersResponseDb(filters, hz, fs) + headroom.totalPreampDb).toFloat()
            if (abs(expected) > 20f) continue
            assertEquals("graph point $i at $hz Hz", expected, out[i], 0.05f)
            checked++
        }
        assertTrue("expected many checked points", checked > 100)
        // +6 dB at 1 kHz minus 6 dB auto-headroom => ~0 dB net at 1 kHz.
        val oneK = out.indices.minByOrNull { i ->
            val t = i.toFloat() / (points - 1).toFloat()
            abs(ParametricFilter.MIN_FREQUENCY_HZ * Math.pow(ratio.toDouble(), t.toDouble()) - 1000.0)
        } ?: 0
        assertEquals("net curve at 1 kHz", 0f, out[oneK], 0.25f)
        // Far below the filter the net curve sits at the -6 dB headroom offset.
        assertEquals("net curve at 20 Hz", -6f, out[0], 0.3f)
    }
}
