package com.techpalle.rythm

import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceCodec
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.playback.ClipMonitor
import com.techpalle.rythm.playback.EqualizerDsp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 preamp contract: positive preamp values are accepted and applied,
 * Auto headroom (default off) only attenuates when enabled, imported profile
 * preamp is never applied twice, and the clipping flag holds briefly.
 */
class PreampHeadroomTest {

    private fun graphic(preampDb: Float, limiter: Boolean = false): SoundIntelligenceSettings =
        SoundIntelligenceSettings(
            activeMode = EqMode.GRAPHIC,
            enabled = true,
            graphic = EqualizerSettings(
                enabled = true,
                bands = EqualizerSettings.DEFAULT_BANDS,
                bassBoost = 0f,
                soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
                preampDb = preampDb,
                limiterEnabled = limiter,
            ),
        )

    private fun parametric(
        filters: List<ParametricFilter> = emptyList(),
        profilePreampDb: Float = 0f,
        userPreampDb: Float = 0f,
        autoHeadroom: Boolean = false,
        limiter: Boolean = false,
    ): SoundIntelligenceSettings = SoundIntelligenceSettings(
        activeMode = EqMode.PARAMETRIC,
        enabled = true,
        graphic = EqualizerSettings(
            bassBoost = 0f,
            soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
            limiterEnabled = limiter,
        ),
        parametric = ParametricSettings(
            filters = filters,
            profilePreampDb = profilePreampDb,
            userPreampDb = userPreampDb,
            autoHeadroomEnabled = autoHeadroom,
        ),
    )

    private fun toneGainDb(
        settings: SoundIntelligenceSettings,
        freq: Double = 1000.0,
        amp: Double = 0.001,
        fs: Int = 48_000,
    ): Double {
        val frames = (fs * 0.8).roundToInt()
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(fs, 1)
        val out = FloatArray(frames)
        val chunk = 256
        var frame = 0
        while (frame < frames) {
            val n = minOf(chunk, frames - frame)
            val slice = FloatArray(n) { i ->
                (amp * sin(2 * PI * freq * (frame + i) / fs)).toFloat()
            }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame, n)
            frame += n
        }
        val from = (fs * 0.35).roundToInt()
        val to = (fs * 0.75).roundToInt()
        var sum = 0.0
        for (i in from until to) {
            val v = out[i].toDouble()
            sum += v * v
        }
        val measured = sqrt(sum / (to - from))
        return 20.0 * log10(measured / (amp / sqrt(2.0)))
    }

    @Test
    fun `graphic preamp accepts full minus24 to plus12 range and applies plus12`() {
        assertEquals(12f, EqualizerSettings.normalizePreamp(12f), 0.001f)
        assertEquals(-24f, EqualizerSettings.normalizePreamp(-40f), 0.001f)
        assertEquals(12f, EqualizerSettings.normalizePreamp(40f), 0.001f)
        assertEquals(12.0, toneGainDb(graphic(12f)), 0.05)
        assertEquals(-24.0, toneGainDb(graphic(-24f)), 0.05)
    }

    @Test
    fun `parametric user plus12 is balanced by always on safety headroom`() {
        // Safety headroom is always on; it cannot be disabled.
        assertTrue(ParametricSettings().autoHeadroomEnabled)
        assertTrue(ParametricSettings(autoHeadroomEnabled = false).normalized().autoHeadroomEnabled)
        // Flat response + +12 dB user preamp -> auto -12 dB, total 0 dB.
        assertEquals(0.0, toneGainDb(parametric(userPreampDb = 12f)), 0.05)
        // Negative preamp is never raised.
        assertEquals(-24.0, toneGainDb(parametric(userPreampDb = -24f)), 0.05)
        val headroom = computeAutoHeadroom(ParametricSettings(userPreampDb = 12f), 48_000)
        assertEquals(-12f, headroom.autoHeadroomDb, 0.05f)
        assertEquals(0f, headroom.totalPreampDb, 0.05f)
    }

    @Test
    fun `auto headroom lowers gain to avoid clipping and never raises it`() {
        // autoHeadroom=false is normalized to always-on safety headroom.
        val off = parametric(userPreampDb = 12f, autoHeadroom = false)
        assertEquals(0.0, toneGainDb(off), 0.05)
        val headroomOn = computeAutoHeadroom(off.parametric, 48_000)
        assertEquals(-12f, headroomOn.autoHeadroomDb, 0.05f)
        assertEquals(0f, headroomOn.totalPreampDb, 0.05f)
        // Negative preamp is never raised by auto headroom.
        val negative = parametric(userPreampDb = -6f, autoHeadroom = true)
        assertEquals(-6.0, toneGainDb(negative), 0.05)
        // Auto headroom answers a boosted filter: +6 dB peak at 1 kHz + +6 dB user.
        val boosted = parametric(
            filters = listOf(ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 6f, 1.41f)),
            userPreampDb = 6f,
            autoHeadroom = true,
        )
        val boostedHeadroom = computeAutoHeadroom(boosted.parametric, 48_000)
        assertTrue(boostedHeadroom.autoHeadroomDb < -11f)
        assertTrue(boostedHeadroom.combinedPeakDb <= 0.05f)
        assertEquals(0.0, toneGainDb(boosted), 0.15)
    }

    @Test
    fun `imported profile preamp is applied once and stays separate from user preamp`() {
        assertEquals(-6.0, toneGainDb(parametric(profilePreampDb = -6f)), 0.05)
        assertEquals(0.0, toneGainDb(parametric(profilePreampDb = -6f, userPreampDb = 6f)), 0.05)
        // Auto headroom on: peak +6 dB with imported -6 dB needs no auto attenuation,
        // and the imported preamp is not subtracted a second time.
        val importedProfile = parametric(
            filters = listOf(ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 6f, 1.41f)),
            profilePreampDb = -6f,
            userPreampDb = 0f,
            autoHeadroom = true,
        )
        val headroom = computeAutoHeadroom(importedProfile.parametric, 48_000)
        assertEquals(0f, headroom.autoHeadroomDb, 0.05f)
        assertEquals(-6f, headroom.totalPreampDb, 0.001f)
        assertEquals(0.0, toneGainDb(importedProfile), 0.15)
    }

    @Test
    fun `auto headroom is always on and old soundstage width migrates safely`() {
        val settings = parametric(userPreampDb = 12f, autoHeadroom = false).normalized()
        val decoded = SoundIntelligenceCodec.decode(SoundIntelligenceCodec.encode(settings))
        assertTrue(decoded.parametric.autoHeadroomEnabled)
        assertEquals(12f, decoded.parametric.userPreampDb, 0.001f)
        val legacy = SoundIntelligenceCodec.decode(
            """{"schemaVersion":2,"activeMode":"PARAMETRIC","enabled":true,"abBypass":false,"graphic":{"enabled":true,"bands":[0,0,0,0,0,0,0,0,0,0],"preset":"FLAT","bassBoost":35,"soundstageWidth":20,"preampDb":0,"limiterEnabled":true},"parametric":{"filters":[],"profilePreampDb":0,"userPreampDb":10},"importedProfiles":[]}""",
        )
        // Old layer settings are kept; old 20 % width becomes 0 (no effect) and
        // safety headroom is always on in the new schema.
        assertEquals(3, legacy.schemaVersion)
        assertTrue(legacy.enabled)
        assertTrue(legacy.parametric.autoHeadroomEnabled)
        assertEquals(10f, legacy.parametric.userPreampDb, 0.001f)
        assertEquals(35f, legacy.graphic.bassBoost, 0.001f)
        assertEquals(0f, legacy.graphic.soundstageWidth, 0.001f)
        val wider = SoundIntelligenceCodec.decode(
            """{"schemaVersion":2,"enabled":true,"graphic":{"soundstageWidth":60}}""",
        )
        // Above the old 20 % neutral point, the extra amount is kept proportionally.
        assertTrue(wider.graphic.soundstageWidth > 0f)
    }

    @Test
    fun `clipping flag holds briefly and the DSP flags full scale overs`() {
        ClipMonitor.reset()
        assertFalse(ClipMonitor.isClipping(1_000_000_000L))
        ClipMonitor.noteClip(1_000_000_000L)
        assertTrue(ClipMonitor.isClipping(1_000_000_000L + 1_400_000_000L))
        assertFalse(ClipMonitor.isClipping(1_000_000_000L + 1_600_000_000L))

        // Quiet +6 dB preamp at -20 dBFS input stays under full scale: no flag.
        ClipMonitor.reset()
        toneGainDb(graphic(6f), amp = 0.1)
        assertFalse(ClipMonitor.isClipping())

        // Full-scale input with +6 dB preamp exceeds 1.0: flag is raised.
        ClipMonitor.reset()
        val dsp = EqualizerDsp()
        dsp.setTarget(graphic(6f, limiter = false))
        dsp.configure(48_000, 1)
        val frames = 2400
        val signal = FloatArray(frames) { (0.8 * sin(2 * PI * 440.0 * it / 48_000)).toFloat() }
        dsp.process(signal, frames)
        assertTrue(ClipMonitor.isClipping())
        ClipMonitor.reset()
    }
}
