package com.techpalle.rythm

import com.techpalle.rythm.playback.FadeSchedule
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class FadeScheduleTest {

    @Test
    fun `unity schedule never changes gain`() {
        val schedule = FadeSchedule.UNITY
        assertEquals(1f, schedule.gainAtPositionUs(0L), 0.0001f)
        assertEquals(1f, schedule.gainAtPositionUs(500_000L), 0.0001f)
        assertEquals(1f, schedule.gainAtPositionUs(Long.MAX_VALUE / 2), 0.0001f)
    }

    @Test
    fun `fade out is unity before the start, equal-power during, silent after`() {
        val schedule = FadeSchedule.fadeOut(startPositionUs = 1_000_000L, durationUs = 2_000_000L)
        assertEquals(1f, schedule.gainAtPositionUs(0L), 0.0001f)
        assertEquals(1f, schedule.gainAtPositionUs(1_000_000L), 0.0001f)
        assertEquals(cos(PI / 4.0).toFloat(), schedule.gainAtPositionUs(2_000_000L), 0.001f)
        assertEquals(0f, schedule.gainAtPositionUs(3_000_000L), 0.0001f)
        assertEquals(0f, schedule.gainAtPositionUs(9_000_000L), 0.0001f)
    }

    @Test
    fun `fade in is silent before the start, equal-power during, unity after`() {
        val schedule = FadeSchedule.fadeIn(durationUs = 2_000_000L)
        assertEquals(0f, schedule.gainAtPositionUs(-5L), 0.0001f)
        assertEquals(0f, schedule.gainAtPositionUs(0L), 0.0001f)
        assertEquals(sin(PI / 4.0).toFloat(), schedule.gainAtPositionUs(1_000_000L), 0.001f)
        assertEquals(1f, schedule.gainAtPositionUs(2_000_000L), 0.0001f)
        assertEquals(1f, schedule.gainAtPositionUs(9_000_000L), 0.0001f)
    }

    @Test
    fun `matched outgoing and incoming schedules keep summed power at one`() {
        val startUs = 170_000_000L
        val durationUs = 4_000_000L
        val out = FadeSchedule.fadeOut(startUs, durationUs)
        val incoming = FadeSchedule.fadeIn(durationUs)
        for (step in 0..100) {
            val elapsed = durationUs * step / 100
            val outGain = out.gainAtPositionUs(startUs + elapsed)
            val inGain = incoming.gainAtPositionUs(elapsed)
            assertEquals(1f, outGain * outGain + inGain * inGain, 0.001f)
        }
    }

    @Test
    fun `zero duration fades fail safe`() {
        assertEquals(1f, FadeSchedule.fadeIn(0L).gainAtPositionUs(0L), 0.0001f)
        assertEquals(0f, FadeSchedule.fadeOut(0L, 0L).gainAtPositionUs(0L), 0.0001f)
        assertEquals(0f, FadeSchedule(mode = FadeSchedule.Mode.MUTE).gainAtPositionUs(5L), 0.0001f)
    }
}
