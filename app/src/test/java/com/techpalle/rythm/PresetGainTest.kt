package com.techpalle.rythm

import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.playback.EqualizerDsp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3c: named presets must not clip or play far louder than flat. */
class PresetGainTest {

    private val namedPresets = listOf(
        EqPreset.WARM_STUDIO,
        EqPreset.BASS_BOOST,
        EqPreset.VOCAL,
        EqPreset.ACOUSTIC,
        EqPreset.ROCK,
        EqPreset.ELECTRONIC,
        EqPreset.JAZZ,
        EqPreset.CLASSICAL,
    )

    private fun gridPeakDb(settings: EqualizerSettings, sampleRate: Int = 48_000): Double {
        val maxF = minOf(20_000.0, sampleRate * 0.45 * 0.998)
        var maxDb = -1000.0
        for (i in 0..2000) {
            val f = (20.0 * (maxF / 20.0).pow(i / 2000.0)).toFloat()
            val db = EqualizerDsp.magnitudeResponseDb(settings, f, sampleRate).toDouble()
            if (db > maxDb) maxDb = db
        }
        return maxDb
    }

    @Test
    fun `named presets are peak normalised to zero dB with bass boost`() {
        for (preset in namedPresets) {
            // New default bass boost is 0; use 35 % to cover the trim path.
            val settings = EqualizerSettings(enabled = true).selectPreset(preset).withBassBoost(35f)
            val trim = EqualizerDsp.presetTrimDb(settings, 48_000).toDouble()
            assertTrue("$preset trim should be negative, was $trim", trim <= 0.0)
            val peak = gridPeakDb(settings)
            assertTrue("$preset peak $peak dB must be <= 0", peak <= 0.001)
            assertTrue("$preset over-attenuated, peak $peak dB with trim $trim", peak >= -0.25)
            // Other sample rates use the same rule.
            val peak44 = gridPeakDb(settings, 44_100)
            assertTrue("$preset peak at 44.1 kHz $peak44 dB must be <= 0", peak44 <= 0.001)
        }
    }

    @Test
    fun `named preset trim grows with bass boost and stays neutral at zero boost`() {
        for (preset in namedPresets) {
            val base = EqualizerSettings().selectPreset(preset).withBassBoost(0f)
            val boosted = base.withBassBoost(100f)
            val trimBase = EqualizerDsp.presetTrimDb(base, 48_000)
            val trimBoosted = EqualizerDsp.presetTrimDb(boosted, 48_000)
            assertTrue("$preset bass 100 should trim more: $trimBase vs $trimBoosted", trimBoosted < trimBase)
            assertTrue(gridPeakDb(boosted) <= 0.001)
            assertTrue(gridPeakDb(base) <= 0.001)
        }
    }

    @Test
    fun `custom and flat curves keep their exact user gain and are not auto trimmed`() {
        val custom = EqualizerSettings(
            enabled = true,
            preset = EqPreset.CUSTOM,
            bands = EqPreset.BASS_BOOST.bands!!,
            bassBoost = 0f,
        ).normalized()
        assertEquals(0f, EqualizerDsp.presetTrimDb(custom, 48_000), 0f)
        assertTrue("custom boosted curve should remain above 0 dB", gridPeakDb(custom) > 3.0)

        val flatWithBass = EqualizerSettings(enabled = true, bassBoost = 35f).selectPreset(EqPreset.FLAT)
        assertEquals(0f, EqualizerDsp.presetTrimDb(flatWithBass, 48_000), 0f)
        assertTrue(gridPeakDb(flatWithBass) > 1.0)
    }

    @Test
    fun `manual band edit switches named preset to custom and removes the trim`() {
        val warm = EqualizerSettings(enabled = true).selectPreset(EqPreset.WARM_STUDIO).withBassBoost(35f)
        assertTrue(EqualizerDsp.presetTrimDb(warm, 48_000) < 0f)
        val edited = warm.withBand(5, 1f)
        assertEquals(EqPreset.CUSTOM, edited.preset)
        assertEquals(0f, EqualizerDsp.presetTrimDb(edited, 48_000), 0f)
    }

    private fun render(settings: EqualizerSettings, sampleRate: Int, frames: Int, signal: FloatArray): FloatArray {
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(sampleRate, 1)
        val out = FloatArray(frames)
        var frame = 0
        val chunk = 256
        while (frame < frames) {
            val n = minOf(chunk, frames - frame)
            val slice = FloatArray(n) { signal[frame + it] }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame, n)
            frame += n
        }
        return out
    }

    private fun fullScaleMultisine(frames: Int, fs: Int): FloatArray {
        val raw = DoubleArray(frames)
        val tones = listOf(
            31.0, 47.0, 62.0, 94.0, 125.0, 187.0, 250.0, 375.0, 500.0, 750.0,
            1000.0, 1500.0, 2000.0, 3000.0, 4000.0, 6000.0, 8000.0, 12_000.0, 16_000.0,
        )
        for ((idx, f) in tones.withIndex()) {
            val amp = 1.0 / (1.0 + idx * 0.15)
            val phase = idx * 1.37
            for (i in 0 until frames) raw[i] += amp * sin(2 * PI * f * i / fs + phase)
        }
        val peak = raw.maxOf { abs(it) }
        return FloatArray(frames) { (raw[it] / peak).toFloat() }
    }

    @Test
    fun `full scale multisine through named presets does not clip with limiter off and is not too loud`() {
        val fs = 48_000
        val frames = fs
        val signal = fullScaleMultisine(frames, fs)
        val flatSettings = EqualizerSettings(enabled = true, bassBoost = 0f, limiterEnabled = false).selectPreset(EqPreset.FLAT)
        val flatOut = render(flatSettings, fs, frames, signal)
        fun rmsDb(out: FloatArray): Double {
            var sum = 0.0
            for (i in 4800 until 40_000) sum += out[i].toDouble() * out[i]
            return 20.0 * log10(sqrt(sum / (40_000 - 4800)).coerceAtLeast(1e-12))
        }
        val flatDb = rmsDb(flatOut)
        for (preset in namedPresets) {
            val settings = EqualizerSettings(enabled = true).selectPreset(preset).withLimiterEnabled(false)
            val out = render(settings, fs, frames, signal)
            var settledPeak = 0.0
            var clipCount = 0
            for (i in 4800 until frames) {
                val v = abs(out[i].toDouble())
                if (v > settledPeak) settledPeak = v
                if (v > 1.0005) clipCount++
            }
            val deltaDb = rmsDb(out) - flatDb
            assertTrue(
                "$preset clipped at full scale: settled peak $settledPeak, clips $clipCount",
                settledPeak <= 1.0005 && clipCount == 0,
            )
            assertTrue("$preset too loud: RMS delta $deltaDb dB vs flat", deltaDb <= 0.5)
            assertTrue("$preset unexpectedly quiet: RMS delta $deltaDb dB vs flat", deltaDb >= -8.0)
        }
    }
}
