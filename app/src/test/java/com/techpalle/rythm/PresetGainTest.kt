package com.techpalle.rythm

import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.playback.EqualizerDsp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Preset contract after the loudness-trim change:
 * - trims match K-weighted loudness to Flat (not the curve peak),
 * - automatic attenuation is capped at 6 dB and never follows the bass slider,
 * - the pink-noise loudness after trim is within ±1 LU of Flat,
 * - preset curves stay around +6 dB max boost,
 * - Flat/bass-0 with the limiter on is the dry signal through the 2 ms ring,
 * - the non-48 kHz resampler-headroom ceiling is lower.
 */
class PresetGainTest {

    private val namedPresets = listOf(
        EqPreset.WARM_STUDIO,
        EqPreset.BASS_BOOST,
        EqPreset.VOCAL,
        EqPreset.ACOUSTIC,
    )

    private fun preset(p: EqPreset, bass: Float = 0f, limiter: Boolean = false) =
        EqualizerSettings(bassBoost = bass, limiterEnabled = limiter).selectPreset(p)

    // ------------------------------------------------------------------ trims

    @Test
    fun `named preset trims are loudness trims within the six dB cut cap`() {
        for (p in namedPresets) {
            val trim = EqualizerDsp.presetTrimDb(preset(p), 48_000).toDouble()
            assertTrue("$p trim should attenuate a net-louder curve, was $trim", trim <= 0.05)
            assertTrue("$p trim exceeds 6 dB cut cap: $trim", trim >= -6.0 - 1e-6)
        }
        assertEquals(0f, EqualizerDsp.presetTrimDb(EqualizerSettings(), 48_000), 0f)
        assertEquals(0f, EqualizerDsp.presetTrimDb(preset(EqPreset.CUSTOM), 48_000), 0f)
    }

    @Test
    fun `automatic cut is capped at six dB while make-up gain passes`() {
        assertEquals(-6f, EqualizerDsp.capPresetTrimDb(-9.5f), 1e-6f)
        assertEquals(-6f, EqualizerDsp.capPresetTrimDb(-6.0f), 1e-6f)
        assertEquals(-2.2f, EqualizerDsp.capPresetTrimDb(-2.2f), 1e-6f)
        assertEquals(+1.4f, EqualizerDsp.capPresetTrimDb(1.4f), 1e-6f)
    }

    @Test
    fun `preset trim excludes the bass-boost slider`() {
        for (p in namedPresets) {
            val t0 = EqualizerDsp.presetTrimDb(preset(p, bass = 0f), 48_000)
            val t35 = EqualizerDsp.presetTrimDb(preset(p, bass = 35f), 48_000)
            val t100 = EqualizerDsp.presetTrimDb(preset(p, bass = 100f), 48_000)
            assertEquals("$p trim must not move with bass slider", t0, t35, 1e-5f)
            assertEquals("$p trim must not move with bass slider", t0, t100, 1e-5f)
        }
    }

    @Test
    fun `preset band boosts stay around six dB maximum`() {
        for (p in EqPreset.entries) {
            val bands = p.bands ?: continue
            val maxBoost = bands.maxOrNull() ?: 0f
            assertTrue("$p max band boost $maxBoost exceeds +6 dB", maxBoost <= 6.001f)
        }
        // Bass Boost keeps its bass-forward character after softening.
        val bass = EqPreset.BASS_BOOST.bands!!
        assertTrue(bass[0] >= 5f && bass[1] >= 4.5f && bass[4] == 0f)
    }

    @Test
    fun `manual band edit switches named preset to custom and removes the trim`() {
        val warm = preset(EqPreset.WARM_STUDIO)
        assertTrue(EqualizerDsp.presetTrimDb(warm, 48_000) < 0f)
        val edited = warm.withBand(5, 1f)
        assertEquals(EqPreset.CUSTOM, edited.preset)
        assertEquals(0f, EqualizerDsp.presetTrimDb(edited, 48_000), 0f)
    }

    // ------------------------------------------------------- pink loudness LU

    /** Paul Kellet's economical pink-noise filter, deterministic. */
    private fun pinkNoise(frames: Int, seed: Long = 20261231L): FloatArray {
        val rng = java.util.Random(seed)
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
        val out = FloatArray(frames)
        for (i in 0 until frames) {
            val white = rng.nextDouble() * 2.0 - 1.0
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
            b6 = white * 0.115926
            out[i] = (pink * 0.11).toFloat().coerceIn(-1f, 1f)
        }
        return out
    }

    private fun renderMono(settings: EqualizerSettings, fs: Int, signal: FloatArray): FloatArray {
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(fs, 1)
        val out = FloatArray(signal.size)
        var frame = 0
        val chunk = 256
        while (frame < signal.size) {
            val n = minOf(chunk, signal.size - frame)
            val slice = signal.copyOfRange(frame, frame + n)
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame, n)
            frame += n
        }
        return out
    }

    /** One RBJ biquad in direct-form II transposed, coefficients normalised by a0. */
    private class Biquad(c: DoubleArray) {
        val b0 = c[0] / c[3]; val b1 = c[1] / c[3]; val b2 = c[2] / c[3]
        val a1 = c[4] / c[3]; val a2 = c[5] / c[3]
        private var z1 = 0.0; private var z2 = 0.0
        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    /** BS.1770-style K-weighted relative loudness (offset irrelevant for deltas). */
    private fun kWeightedLoudnessDb(x: FloatArray, fs: Int): Double {
        // Stage 1 +4 dB high shelf.
        val a = 10.0.pow(4.0 / 40.0)
        val w0s = 2.0 * PI * 1681.97445 / fs
        val cs = cos(w0s); val ss = sin(w0s); val als = ss / (2.0 * 0.707175237)
        val rootA = sqrt(a)
        val shelf = Biquad(doubleArrayOf(
            a * ((a + 1) + (a - 1) * cs + 2 * rootA * als),
            -2 * a * ((a - 1) + (a + 1) * cs),
            a * ((a + 1) + (a - 1) * cs - 2 * rootA * als),
            (a + 1) - (a - 1) * cs + 2 * rootA * als,
            2 * ((a - 1) - (a + 1) * cs),
            (a + 1) - (a - 1) * cs - 2 * rootA * als,
        ))
        // Stage 2 high-pass (Q = 0.5).
        val w0h = 2.0 * PI * 38.13547 / fs
        val ch = cos(w0h); val sh = sin(w0h); val alh = sh / (2.0 * 0.5)
        val highPass = Biquad(doubleArrayOf(
            (1 + ch) / 2, -(1 + ch), (1 + ch) / 2,
            1 + alh, -2 * ch, 1 - alh,
        ))
        var sum = 0.0
        val from = fs // skip first second (filter + DSP settling)
        var count = 0
        for (i in x.indices) {
            var v = shelf.process(x[i].toDouble())
            v = highPass.process(v)
            if (i >= from) {
                sum += v * v
                count++
            }
        }
        val mean = sum / count.coerceAtLeast(1)
        return -0.691 + 10.0 * log10(mean.coerceAtLeast(1e-20))
    }

    @Test
    fun `pink noise loudness after preset trim is within one LU of flat`() {
        val fs = 48_000
        val pink = pinkNoise(fs * 12)
        val flat = renderMono(
            EqualizerSettings(bassBoost = 0f, limiterEnabled = false).selectPreset(EqPreset.FLAT),
            fs, pink,
        )
        val flatLoud = kWeightedLoudnessDb(flat, fs)
        for (p in namedPresets) {
            val out = renderMono(preset(p, bass = 0f), fs, pink)
            val loud = kWeightedLoudnessDb(out, fs)
            val delta = loud - flatLoud
            assertTrue("$p pink loudness delta $delta LU outside ±1", abs(delta) <= 1.0)
        }
    }

    // ------------------------------------------------- flat neutrality / delay

    private fun renderStereo(settings: EqualizerSettings, fs: Int, frames: Int, amplitude: Double): FloatArray {
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(fs, 2)
        val out = FloatArray(frames * 2)
        var f = 0
        val chunk = 256
        while (f < frames) {
            val n = minOf(chunk, frames - f)
            val slice = FloatArray(n * 2)
            for (i in 0 until n) {
                val v = (amplitude * sin(2.0 * PI * 1000.0 * (f + i) / fs)).toFloat()
                slice[i * 2] = v
                slice[i * 2 + 1] = v
            }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, f * 2, n * 2)
            f += n
        }
        return out
    }

    @Test
    fun `flat bass zero below ceiling matches EQ-off through the limiter delay`() {
        val fs = 48_000
        val frames = 96_000
        val off = renderStereo(
            EqualizerSettings(enabled = false, bassBoost = 0f, limiterEnabled = false),
            fs, frames, 0.01,
        )
        val on = renderStereo(
            EqualizerSettings(enabled = true, bassBoost = 0f, limiterEnabled = true),
            fs, frames, 0.01,
        )
        // Both DSP renders share the same 96-frame look-ahead ring, so indices align.
        var maxDiff = 0.0
        for (i in 2000 until frames * 2) {
            maxDiff = maxOf(maxDiff, abs(on[i].toDouble() - off[i].toDouble()))
        }
        assertTrue("flat+limiter-on differs from EQ-off by $maxDiff", maxDiff < 1e-6)
    }

    // ------------------------------------------------- resampler headroom

    @Test
    fun `non-48k streams get extra limiter ceiling margin`() {
        val frames = 48_000 * 2
        val out44 = renderStereo(
            EqualizerSettings(bassBoost = 0f, limiterEnabled = true), 44_100, frames, 1.0,
        )
        val out48 = renderStereo(
            EqualizerSettings(bassBoost = 0f, limiterEnabled = true), 48_000, frames, 1.0,
        )
        val peak44 = out44.copyOfRange(44_100, out44.size).maxOf { abs(it) }
        val peak48 = out48.copyOfRange(48_000, out48.size).maxOf { abs(it) }
        val expected44 = 10.0.pow((-1.0 - 1.5) / 20.0) // -2.5 dBFS
        assertTrue("44.1 peak $peak44 should be near $expected44", peak44 <= expected44 + 0.02)
        assertTrue("48k peak $peak48 should hold -1 dBFS", peak48 <= 0.91)
        assertTrue("44.1 ceiling should be lower than 48k", peak44 < peak48 - 0.05)
    }
}
