package com.techpalle.rythm

import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.playback.EqualizerDsp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerDspTest {

    private val ceiling = EqualizerDsp.LIMITER_CEILING

    /** Flat graphic EQ with no bass boost and neutral width, for isolated measurements. */
    private fun flat(limiter: Boolean = false): EqualizerSettings =
        EqualizerSettings(enabled = true, bassBoost = 0f, limiterEnabled = limiter)

    private fun render(
        settings: EqualizerSettings,
        sampleRate: Int = 48_000,
        channels: Int = 1,
        durationSec: Double = 1.5,
        changes: List<Pair<Int, EqualizerSettings>> = emptyList(),
        signal: (frame: Int, timeSec: Double) -> FloatArray,
    ): FloatArray {
        val frames = (sampleRate * durationSec).roundToInt()
        val out = FloatArray(frames * channels)
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(sampleRate, channels)
        val ordered = changes.sortedBy { it.first }
        var nextChange = 0
        val chunk = 256
        var frame = 0
        while (frame < frames) {
            while (nextChange < ordered.size && ordered[nextChange].first <= frame) {
                dsp.setTarget(ordered[nextChange].second)
                nextChange++
            }
            val n = min(chunk, frames - frame)
            val slice = FloatArray(n * channels)
            for (i in 0 until n) {
                val values = signal(frame + i, (frame + i).toDouble() / sampleRate)
                for (c in 0 until channels) {
                    slice[i * channels + c] = values.getOrElse(c) { 0f }
                }
            }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame * channels, n * channels)
            frame += n
        }
        return out
    }

    private fun renderSI(
        settings: com.techpalle.rythm.domain.SoundIntelligenceSettings,
        sampleRate: Int = 48_000,
        channels: Int = 1,
        durationSec: Double = 1.0,
        signal: (frame: Int, timeSec: Double) -> FloatArray,
    ): FloatArray {
        val frames = (sampleRate * durationSec).roundToInt()
        val out = FloatArray(frames * channels)
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(sampleRate, channels)
        val chunk = 256
        var frame = 0
        while (frame < frames) {
            val n = min(chunk, frames - frame)
            val slice = FloatArray(n * channels)
            for (i in 0 until n) {
                val values = signal(frame + i, (frame + i).toDouble() / sampleRate)
                for (c in 0 until channels) {
                    slice[i * channels + c] = values.getOrElse(c) { 0f }
                }
            }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame * channels, n * channels)
            frame += n
        }
        return out
    }

    private fun sine(frequency: Double, amplitude: Double, time: Double): Float =
        (amplitude * sin(2.0 * PI * frequency * time)).toFloat()

    private fun rms(
        samples: FloatArray,
        channels: Int,
        channel: Int,
        fromFrame: Int,
        toFrame: Int,
    ): Double {
        var sum = 0.0
        val from = fromFrame.coerceIn(0, samples.size / channels)
        val to = toFrame.coerceIn(from + 1, samples.size / channels)
        for (f in from until to) {
            val v = samples[f * channels + channel].toDouble()
            sum += v * v
        }
        return sqrt(sum / (to - from))
    }

    private fun peak(samples: FloatArray, fromFrame: Int = 0): Double {
        var peak = 0.0
        for (i in fromFrame..samples.lastIndex) {
            peak = max(peak, abs(samples[i].toDouble()))
        }
        return peak
    }

    private fun gainDb(
        settings: EqualizerSettings,
        frequency: Double,
        sampleRate: Int = 48_000,
        channels: Int = 1,
        amplitude: Double = 0.2,
        durationSec: Double = 2.0,
        rightFrequency: Double = frequency,
    ): Double {
        val clean = settings.copy(limiterEnabled = false)
        val out = render(clean, sampleRate, channels, durationSec) { _, t ->
            FloatArray(channels) { ch ->
                val f = if (ch == 1) rightFrequency else frequency
                sine(f, amplitude, t)
            }
        }
        val frames = (sampleRate * durationSec).roundToInt()
        val from = (frames * 0.6).toInt()
        val outRms = rms(out, channels, 0, from, frames)
        val inRms = amplitude / sqrt(2.0)
        return 20.0 * log10(outRms / inRms)
    }

    private fun maxAdjacentDelta(
        samples: FloatArray,
        channels: Int,
        channel: Int,
        fromFrame: Int,
        toFrame: Int,
    ): Double {
        var maxDelta = 0.0
        val frames = samples.size / channels
        val from = fromFrame.coerceIn(1, frames - 1)
        val to = toFrame.coerceIn(from + 1, frames)
        for (f in from until to) {
            val prev = samples[(f - 1) * channels + channel].toDouble()
            val curr = samples[f * channels + channel].toDouble()
            maxDelta = max(maxDelta, abs(curr - prev))
        }
        return maxDelta
    }

    @Test
    fun `flat settings preserve the signal at unity gain`() {
        val stereo = flat()
        val out = render(stereo, channels = 2, durationSec = 1.0) { _, t ->
            floatArrayOf(sine(1_000.0, 0.2, t), sine(2_000.0, 0.2, t))
        }
        val frames = 48_000
        val left = rms(out, 2, 0, frames / 2, frames)
        val right = rms(out, 2, 1, frames / 2, frames)
        assertEquals(0.2 / sqrt(2.0), left, 0.0005)
        assertEquals(0.2 / sqrt(2.0), right, 0.0005)
        assertTrue(out.all { it.isFinite() })
    }

    @Test
    fun `first band boost and cut affect low frequency by six db`() {
        val boost = flat().withBand(0, 6f)
        val cut = flat().withBand(0, -6f)
        assertEquals(6.0, gainDb(boost, 31.0), 0.8)
        assertEquals(-6.0, gainDb(cut, 31.0), 0.8)
        assertEquals(0.0, gainDb(boost, 1_000.0), 0.15)
    }

    @Test
    fun `last band boosts 16k and clamps on low sample rates`() {
        val hi = flat().withBand(9, 6f)
        assertEquals(6.0, gainDb(hi, 16_000.0, sampleRate = 48_000), 0.9)
        assertEquals(6.0, gainDb(hi, 16_000.0, sampleRate = 44_100), 1.0)
        assertEquals(14_400f, EqualizerDsp.effectiveBandFrequency(9, 32_000), 0.01f)
        assertEquals(6.0, gainDb(hi, 14_400.0, sampleRate = 32_000), 1.0)
        val lowRate = render(hi, sampleRate = 22_050, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(8_000.0, 0.2, t))
        }
        assertTrue(lowRate.all { it.isFinite() })
        assertTrue(peak(lowRate) > 0.01)
    }

    @Test
    fun `one band does not alter distant bands`() {
        val mid = flat().withBand(5, 6f)
        assertEquals(6.0, gainDb(mid, 1_000.0), 0.7)
        assertEquals(0.0, gainDb(mid, 8_000.0), 0.2)
        assertEquals(0.0, gainDb(mid, 62.0), 0.15)
    }

    @Test
    fun `all bands boosted and all bands attenuated produce combined response`() {
        val boosted = flat().copy(bands = List(10) { 6f })
        val cut = flat().copy(bands = List(10) { -6f })
        val boostAt1k = gainDb(boosted, 1_000.0, durationSec = 1.0)
        val cutAt1k = gainDb(cut, 1_000.0, durationSec = 1.0)
        assertTrue("expected overlap boost above 6 dB, got $boostAt1k", boostAt1k > 6.0)
        assertTrue("unexpectedly huge boost $boostAt1k", boostAt1k < 30.0)
        assertTrue("expected overlap cut below -6 dB, got $cutAt1k", cutAt1k < -6.0)
        assertTrue("unexpectedly huge cut $cutAt1k", cutAt1k > -30.0)
    }

    @Test
    fun `combined response is smooth and matches the preview response`() {
        val warm = flat().selectPreset(EqPreset.WARM_STUDIO)
        assertEquals(
            EqualizerDsp.magnitudeResponseDb(warm, 1_000f),
            gainDb(warm, 1_000.0, durationSec = 1.0).toFloat(),
            0.7f,
        )
        assertEquals(
            EqualizerDsp.magnitudeResponseDb(warm, 4_000f),
            gainDb(warm, 4_000.0, durationSec = 1.0).toFloat(),
            0.7f,
        )
        val adjacent = flat().copy(bands = listOf(0f, 0f, 0f, 6f, 6f, 6f, 6f, 0f, 0f, 0f))
        val at250 = EqualizerDsp.magnitudeResponseDb(adjacent, 250f)
        val at500 = EqualizerDsp.magnitudeResponseDb(adjacent, 500f)
        val at750 = EqualizerDsp.magnitudeResponseDb(adjacent, 750f)
        val at1000 = EqualizerDsp.magnitudeResponseDb(adjacent, 1000f)
        val at2000 = EqualizerDsp.magnitudeResponseDb(adjacent, 2000f)
        assertTrue(at250 > 4.0f)
        assertTrue(at500 > 4.5f)
        assertTrue(at750 > 4.0f)
        assertTrue(at1000 > 4.5f)
        assertTrue(at2000 > 4.0f)
        assertEquals(at1000, gainDb(adjacent, 1_000.0, durationSec = 1.0).toFloat(), 0.8f)
        val preview = EqualizerDsp.previewResponse(adjacent, pointCount = 64)
        assertEquals(64, preview.size)
        assertTrue(preview.all { it.isFinite() })
    }

    @Test
    fun `bass boost maps percent to low shelf gain without changing highs`() {
        val levels = listOf(0f, 35f, 100f).map { percent ->
            val settings = flat().withBassBoost(percent)
            gainDb(settings, 45.0, durationSec = 2.0)
        }
        assertEquals(0.0, levels[0], 0.15)
        assertEquals(2.8, levels[1], 0.9)
        assertEquals(8.0, levels[2], 1.2)
        assertTrue(levels[0] < levels[1] && levels[1] < levels[2])
        val high = gainDb(flat().withBassBoost(100f), 4_000.0, durationSec = 1.0)
        assertEquals(0.0, high, 0.25)
        // Bass boost combines with the 31 Hz graphic band.
        val bandOnly = gainDb(flat().withBand(0, 6f), 31.0, durationSec = 2.0)
        val bassOnly = gainDb(flat().withBassBoost(100f), 31.0, durationSec = 2.0)
        val both = gainDb(flat().withBand(0, 6f).withBassBoost(100f), 31.0, durationSec = 2.0)
        assertTrue(both > bandOnly + 1.0)
        assertTrue(both > bassOnly + 1.0)
    }

    @Test
    fun `preamp scales amplitude by decibel mapping`() {
        assertEquals(6.0, gainDb(flat().withPreampDb(6f), 1_000.0, amplitude = 0.1), 0.15)
        assertEquals(-6.0, gainDb(flat().withPreampDb(-6f), 1_000.0, amplitude = 0.2), 0.15)
        assertEquals(0.0, gainDb(flat().withPreampDb(0f), 1_000.0), 0.05)
        assertEquals(0.5, gainDb(flat().withPreampDb(0.5f), 1_000.0), 0.05)
    }

    @Test
    fun `master bypass returns the untouched dry signal`() {
        val heavy = flat().copy(
            enabled = false,
            bands = List(10) { 12f },
            bassBoost = 100f,
            soundstageWidth = 100f,
            preampDb = 6f,
        )
        val out = render(heavy, channels = 2, durationSec = 1.0) { _, t ->
            floatArrayOf(sine(1_000.0, 0.2, t), sine(2_000.0, 0.1, t))
        }
        val frames = 48_000
        assertEquals(0.2 / sqrt(2.0), rms(out, 2, 0, frames / 2, frames), 0.0005)
        assertEquals(0.1 / sqrt(2.0), rms(out, 2, 1, frames / 2, frames), 0.0005)
        // No stereo width cross-feed while bypassed.
        val leftOnly = render(
            flat().copy(enabled = false, soundstageWidth = 100f),
            channels = 2,
            durationSec = 0.5,
        ) { _, t -> floatArrayOf(sine(1_000.0, 0.2, t), 0f) }
        assertEquals(0.0, rms(leftOnly, 2, 1, 12_000, 24_000), 1e-5)
    }

    @Test
    fun `re-enabling master toggle restores settings smoothly without silence`() {
        val bypassed = flat().copy(enabled = false, bands = List(10) { 6f })
        val enabled = bypassed.copy(enabled = true)
        val sampleRate = 48_000
        val duration = 2.0
        val switchFrame = 24_000
        val changes = listOf(switchFrame to enabled)
        val out = render(
            bypassed,
            sampleRate = sampleRate,
            durationSec = duration,
            changes = changes,
        ) { _, t -> floatArrayOf(sine(1_000.0, 0.25, t)) }
        val frames = (sampleRate * duration).roundToInt()
        // Before toggle: unity (bypassed).
        val before = rms(out, 1, 0, 12_000, switchFrame) / (0.25 / sqrt(2.0))
        assertEquals(1.0, before, 0.01)
        // After settle: boosted response restored.
        val afterDb = 20.0 * log10(rms(out, 1, 0, frames - 12_000, frames) / (0.25 / sqrt(2.0)))
        val expectedDb = EqualizerDsp.magnitudeResponseDb(enabled, 1_000f).toDouble()
        assertEquals(expectedDb, afterDb, 0.6)
        // No silence and no click during the cross-fade.
        val settledDelta = maxAdjacentDelta(out, 1, 0, frames - 6_000, frames)
        val transitionDelta = maxAdjacentDelta(out, 1, 0, switchFrame - 200, switchFrame + 8_000)
        assertTrue(
            "transition delta $transitionDelta vs settled $settledDelta",
            transitionDelta <= settledDelta * 1.6 + 0.005,
        )
        var minWindowRms = Double.MAX_VALUE
        var f = switchFrame - 4_800
        while (f + 480 <= frames) {
            val window = rms(out, 1, 0, f, f + 480)
            minWindowRms = min(minWindowRms, window)
            f += 240
        }
        assertTrue("unexpected silence: $minWindowRms", minWindowRms > 0.02)
    }

    @Test
    fun `preset and band changes are click free`() {
        val flatSettings = flat()
        val warm = flatSettings.selectPreset(EqPreset.WARM_STUDIO)
        val bass = flatSettings.selectPreset(EqPreset.BASS_BOOST)
        val sampleRate = 48_000
        val duration = 2.5
        val changes = listOf(
            16_000 to warm,
            48_000 to bass,
            80_000 to bass.withBand(5, 12f),
        )
        val out = render(
            flatSettings,
            sampleRate = sampleRate,
            durationSec = duration,
            changes = changes,
        ) { _, t -> floatArrayOf(sine(1_000.0, 0.2, t)) }
        val frames = (sampleRate * duration).roundToInt()
        assertTrue(out.all { it.isFinite() })
        val settledDelta = maxAdjacentDelta(out, 1, 0, frames - 8_000, frames)
        for ((switchFrame, _) in changes) {
            val transitionDelta = maxAdjacentDelta(out, 1, 0, switchFrame - 200, switchFrame + 8_000)
            assertTrue(
                "click at $switchFrame: $transitionDelta vs $settledDelta",
                transitionDelta <= settledDelta * 1.6 + 0.005,
            )
        }
        // Final state is the last target (1 kHz band at +12 dB on top of Bass Boost).
        val finalDb = 20.0 * log10(rms(out, 1, 0, frames - 12_000, frames) / (0.2 / sqrt(2.0)))
        val expected = EqualizerDsp.magnitudeResponseDb(bass.withBand(5, 12f), 1_000f).toDouble()
        assertEquals(expected, finalDb, 0.8)
    }

    @Test
    fun `rapid slider sweeps settle on the final target without stale automation`() {
        val initial = flat()
        val changes = ArrayList<Pair<Int, EqualizerSettings>>()
        var frame = 1_000
        var step = 0
        while (step < 120) {
            val db = (-12f + (24f * (step % 48) / 47f))
            changes += frame to initial.withBand(5, db)
            frame += 120
            step++
        }
        val finalSettings = initial.withBand(5, 6f)
        changes += frame to finalSettings
        val sampleRate = 48_000
        val duration = 2.5
        val out = render(
            initial,
            sampleRate = sampleRate,
            durationSec = duration,
            changes = changes,
        ) { _, t -> floatArrayOf(sine(1_000.0, 0.2, t)) }
        val frames = (sampleRate * duration).roundToInt()
        assertTrue(out.all { it.isFinite() })
        val finalDb = 20.0 * log10(rms(out, 1, 0, frames - 6_000, frames) / (0.2 / sqrt(2.0)))
        assertEquals(EqualizerDsp.magnitudeResponseDb(finalSettings, 1_000f).toDouble(), finalDb, 0.8)
    }

    @Test
    fun `neutral soundstage width preserves stereo channels`() {
        val settings = flat().withSoundstageWidth(0f)
        val out = render(settings, channels = 2, durationSec = 1.0) { _, t ->
            floatArrayOf(sine(440.0, 0.2, t), sine(660.0, 0.1, t))
        }
        val frames = 48_000
        assertEquals(0.2 / sqrt(2.0), rms(out, 2, 0, frames / 2, frames), 0.0008)
        assertEquals(0.1 / sqrt(2.0), rms(out, 2, 1, frames / 2, frames), 0.0008)

        val leftOnly = render(settings, channels = 2, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.2, t), 0f)
        }
        assertEquals(0.2 / sqrt(2.0), rms(leftOnly, 2, 0, 12_000, 24_000), 0.0008)
        assertEquals(0.0, rms(leftOnly, 2, 1, 12_000, 24_000), 1e-4)
    }

    @Test
    fun `soundstage width scales the side signal and keeps mid unchanged`() {
        val sampleRate = 48_000
        val duration = 1.0
        val frames = (sampleRate * duration).roundToInt()
        val expectedMidRms = sqrt((0.2 * 0.2 + 0.1 * 0.1) / 2.0) / 2.0
        val expectedSideRms = expectedMidRms
        for (percent in listOf(0f, 20f, 50f, 100f)) {
            val settings = flat().withSoundstageWidth(percent)
            val out = render(settings, channels = 2, durationSec = duration) { _, t ->
                floatArrayOf(sine(440.0, 0.2, t), sine(660.0, 0.1, t))
            }
            val from = frames / 2
            // Compute mid/side RMS directly from samples.
            var midSum = 0.0
            var sideSum = 0.0
            for (f in from until frames) {
                val l = out[f * 2].toDouble()
                val r = out[f * 2 + 1].toDouble()
                val m = (l + r) / 2.0
                val s = (l - r) / 2.0
                midSum += m * m
                sideSum += s * s
            }
            val count = frames - from
            val midRms = sqrt(midSum / count)
            val sideRms = sqrt(sideSum / count)
            assertEquals(expectedMidRms, midRms, expectedMidRms * 0.08)
            val expectedSide = expectedSideRms * EqualizerSettings.sideGainFor(percent)
            assertEquals(
                "side gain at $percent%",
                expectedSide,
                sideRms,
                expectedSide * 0.08,
            )
        }
    }

    @Test
    fun `mono and centered stereo signals remain stable and centered`() {
        val widthWide = flat().withSoundstageWidth(100f)
        val widthNarrow = flat().withSoundstageWidth(0f)
        for (settings in listOf(widthWide, widthNarrow)) {
            val centered = render(settings, channels = 2, durationSec = 0.5) { _, t ->
                floatArrayOf(sine(1_000.0, 0.2, t), sine(1_000.0, 0.2, t))
            }
            val frames = 24_000
            val left = rms(centered, 2, 0, 12_000, frames)
            val right = rms(centered, 2, 1, 12_000, frames)
            assertEquals(0.2 / sqrt(2.0), left, 0.0008)
            assertEquals(left, right, 1e-4)
        }
        val mono = render(widthWide, channels = 1, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.2, t))
        }
        assertEquals(0.2 / sqrt(2.0), rms(mono, 1, 0, 12_000, 24_000), 0.0008)
        assertTrue(mono.all { it.isFinite() })
    }

    @Test
    fun `left only and right only inputs behave per documented side gain`() {
        val sampleRate = 48_000
        val duration = 0.5
        val frames = 24_000
        val inputRms = 0.2 / sqrt(2.0)
        fun renderSingle(percent: Float, left: Boolean): Pair<Double, Double> {
            val settings = flat().withSoundstageWidth(percent)
            val out = render(settings, channels = 2, durationSec = duration) { _, t ->
                val s = sine(1_000.0, 0.2, t)
                if (left) floatArrayOf(s, 0f) else floatArrayOf(0f, s)
            }
            return rms(out, 2, 0, 12_000, frames) to rms(out, 2, 1, 12_000, frames)
        }
        // 0% means no effect (side gain 1.0): channels stay exactly as they were.
        val (lNeutral, rNeutral) = renderSingle(0f, true)
        assertEquals(inputRms, lNeutral, inputRms * 0.02)
        assertTrue(rNeutral < inputRms * 0.01)
        // 50% uses side gain 1.4: L = 1.2, R = -0.2 of the left-only signal.
        val (lMid, rMid) = renderSingle(50f, true)
        assertEquals(inputRms * 1.2, lMid, inputRms * 0.04)
        assertEquals(inputRms * 0.2, rMid, inputRms * 0.04)
        // 100% uses side gain 1.8: L = 1.4, R = -0.4 (both channels active).
        val (lWide, rWide) = renderSingle(100f, true)
        assertEquals(inputRms * 1.4, lWide, inputRms * 0.06)
        assertEquals(inputRms * 0.4, rWide, inputRms * 0.06)
        // Right-only mirrors the same magnitudes.
        val (lRight, rRight) = renderSingle(100f, false)
        assertEquals(inputRms * 0.4, lRight, inputRms * 0.06)
        assertEquals(inputRms * 1.4, rRight, inputRms * 0.06)
        val (lRight0, rRight0) = renderSingle(0f, false)
        assertTrue(lRight0 < inputRms * 0.01)
        assertEquals(inputRms, rRight0, inputRms * 0.02)
    }

    @Test
    fun `limiter reduces excessive peaks to the ceiling`() {
        val boosted = flat(limiter = true).withPreampDb(6f)
        val unboostedLimiterOff = flat(limiter = false).withPreampDb(6f)
        val withLimiter = render(boosted, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.6, t))
        }
        val withoutLimiter = render(unboostedLimiterOff, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.6, t))
        }
        val unboostedPeak = peak(withoutLimiter, 2_000)
        val limitedPeak = peak(withLimiter, 2_000)
        assertTrue("expected >1.1 unboosted peak, got $unboostedPeak", unboostedPeak > 1.1)
        assertTrue("limited peak $limitedPeak above ceiling $ceiling", limitedPeak <= ceiling + 0.002)
        assertTrue("limiter did not engage: $limitedPeak", limitedPeak > ceiling - 0.05)
        assertTrue(
            rms(withLimiter, 1, 0, 12_000, 24_000) <
                rms(withoutLimiter, 1, 0, 12_000, 24_000),
        )
    }

    @Test
    fun `limiter ceiling has a resampler margin for non 48k streams`() {
        val boosted = flat(limiter = true).withPreampDb(6f)
        val at48 = render(boosted, sampleRate = 48_000, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.6, t))
        }
        val at441 = render(boosted, sampleRate = 44_100, durationSec = 0.5) { _, t ->
            floatArrayOf(sine(1_000.0, 0.6, t))
        }
        val peak48 = peak(at48, 2_000)
        val peak441 = peak(at441, 2_000)
        val expected48 = Math.pow(10.0, -1.0 / 20.0)
        val expected441 = Math.pow(10.0, -2.5 / 20.0)
        assertTrue("48k peak $peak48 not at -1 dBFS ceiling", peak48 <= expected48 + 0.002 && peak48 > expected48 - 0.05)
        assertTrue("44.1k peak $peak441 not at -2.5 dBFS ceiling", peak441 <= expected441 + 0.002 && peak441 > expected441 - 0.05)
        assertTrue("44.1k ceiling should be lower than 48k", peak441 < peak48 - 0.1)
    }

    @Test
    fun `parametric filter type change is crossfaded without a click`() {
        val fs = 48_000
        val frames = fs
        val filters = ParametricSettings.defaultFilters().mapIndexed { idx, f ->
            if (idx == 0) {
                f.copy(enabled = true, type = ParametricFilterType.PEAKING, frequencyHz = 1000f, gainDb = 12f, q = 4f)
            } else {
                f.copy(enabled = false)
            }
        }
        val peaking = SoundIntelligenceSettings(
            enabled = true,
            activeMode = EqMode.PARAMETRIC,
            parametric = ParametricSettings(filters = filters),
        )
        val notch = peaking.withParametric { p ->
            p.withFilter(0) { f -> f.copy(type = ParametricFilterType.NOTCH, gainDb = 0f) }
        }
        val dsp = EqualizerDsp()
        dsp.setTarget(peaking)
        dsp.configure(fs, 1)
        val out = FloatArray(frames)
        val switchFrame = frames / 2
        var frame = 0
        val chunk = 256
        var switched = false
        while (frame < frames) {
            if (!switched && frame >= switchFrame) {
                dsp.setTarget(notch)
                switched = true
            }
            val n = min(chunk, frames - frame)
            val slice = FloatArray(n) { i -> sine(1_000.0, 0.5, (frame + i).toDouble() / fs) }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame, n)
            frame += n
        }
        val steadyBefore = maxAdjacentDelta(out, 1, 0, switchFrame - 12_000, switchFrame - 200)
        val steadyAfter = maxAdjacentDelta(out, 1, 0, switchFrame + 8_000, switchFrame + 12_000)
        val transition = maxAdjacentDelta(out, 1, 0, switchFrame - 200, switchFrame + 4_000)
        assertTrue(out.all { it.isFinite() })
        assertTrue(
            "type change click: $transition vs steady $steadyBefore / $steadyAfter",
            transition <= maxOf(steadyBefore, steadyAfter) * 2.0 + 0.02,
        )
    }

    @Test
    fun `master switch off bypasses equalizer and limiter together`() {
        val base = flat(limiter = true).copy(
            enabled = false,
            bands = List(10) { 12f },
            bassBoost = 100f,
            preampDb = 6f,
        )
        val input = { t: Double -> floatArrayOf(sine(1_000.0, 0.95, t)) }
        val limited = render(base, durationSec = 0.5) { _, t -> input(t) }
        val unlimited = render(base.withLimiterEnabled(false), durationSec = 0.5) { _, t ->
            input(t)
        }
        val limitedPeak = peak(limited, 2_000)
        val unlimitedPeak = peak(unlimited, 2_000)
        // Master off is a full bypass: limiter and all boosts/gains are skipped.
        assertTrue("master off should pass dry peak ~0.95, got $limitedPeak", limitedPeak > 0.9)
        assertTrue("master off peak too high: $limitedPeak", limitedPeak < 1.0)
        assertTrue("master off should pass dry peak ~0.95, got $unlimitedPeak", unlimitedPeak > 0.9)
        assertTrue(unlimitedPeak < 1.05)
        assertEquals(limitedPeak, unlimitedPeak, 0.002)
    }

    @Test
    fun `A B compare matches processed and dry loudness on broadband material`() {
        val processedGraphic = flat(limiter = false).copy(
            preset = EqPreset.CUSTOM,
            bands = listOf(6f, 6f, 6f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        )
        val processed = com.techpalle.rythm.domain.SoundIntelligenceSettings(
            activeMode = com.techpalle.rythm.domain.EqMode.GRAPHIC,
            enabled = true,
            graphic = processedGraphic,
        )
        val dryMatched = processed.copy(abBypass = true)
        val sampleRate = 48_000
        val frames = sampleRate
        // Octave-spaced equal-amplitude tones approximate pink-noise loudness,
        // the same equal-energy-per-octave weighting the A/B match gain uses.
        val tones = List(28) { k -> 31.0 * Math.pow(16000.0 / 31.0, k / 27.0) }
        val input = FloatArray(frames) { i ->
            var sum = 0.0
            for ((k, f) in tones.withIndex()) {
                sum += sin(2.0 * PI * f * i / sampleRate + k * 1.3) / tones.size
            }
            (0.5 * sum).toFloat()
        }
        val wet = renderSI(processed, sampleRate, 1, 1.0) { f, _ -> floatArrayOf(input[f]) }
        val ab = renderSI(dryMatched, sampleRate, 1, 1.0) { f, _ -> floatArrayOf(input[f]) }
        val wetRms = rms(wet, 1, 0, 12_000, frames)
        val abRms = rms(ab, 1, 0, 12_000, frames)
        val deltaDb = 20.0 * log10(abRms / wetRms)
        // Matched loudness: A/B dry is within 1 dB of the processed broadband level.
        assertEquals("A/B vs processed delta $deltaDb dB", 0.0, deltaDb, 1.0)
        // And it is not simply unity-gain dry: the match gain raises the dry side.
        val rawRms = rms(input, 1, 0, 12_000, frames)
        val matchDb = 20.0 * log10(abRms / rawRms)
        assertTrue("A/B match gain should be positive for a boost curve, was $matchDb dB", matchDb > 1.0)
    }

    @Test
    fun `parametric mode ignores graphic bands bass and soundstage width`() {
        val filters = listOf(
            com.techpalle.rythm.domain.ParametricFilter(
                true,
                com.techpalle.rythm.domain.ParametricFilterType.PEAKING,
                1000f,
                6f,
                2f,
            ),
        )
        fun settings(width: Float): com.techpalle.rythm.domain.SoundIntelligenceSettings =
            com.techpalle.rythm.domain.SoundIntelligenceSettings(
                activeMode = com.techpalle.rythm.domain.EqMode.PARAMETRIC,
                enabled = true,
                graphic = EqualizerSettings(
                    enabled = true,
                    bands = List(10) { 12f },
                    preset = EqPreset.CUSTOM,
                    bassBoost = 100f,
                    soundstageWidth = width,
                    limiterEnabled = false,
                ).normalized(),
                parametric = com.techpalle.rythm.domain.ParametricSettings(
                    filters = filters,
                    profilePreampDb = 0f,
                    userPreampDb = 0f,
                ),
            )
        val signal = { _: Int, t: Double ->
            floatArrayOf(sine(1_000.0, 0.2, t), 0f)
        }
        val narrow = renderSI(settings(0f), channels = 2, durationSec = 0.5, signal = signal)
        val wide = renderSI(settings(100f), channels = 2, durationSec = 0.5, signal = signal)
        assertEquals(narrow.size, wide.size)
        for (i in narrow.indices) {
            assertEquals("sample $i", narrow[i], wide[i], 0f)
        }
        // Graphic bands and bass are not applied in parametric mode: right
        // channel stays silent and left channel is only the parametric curve.
        val right = rms(wide, 2, 1, 12_000, 24_000)
        assertTrue("right channel leaked: $right", right < 1e-6)
    }

    @Test
    fun `extreme boosts with limiter never exceed the ceiling`() {
        val extreme = flat(limiter = true).copy(
            bands = List(10) { 12f },
            bassBoost = 100f,
            preampDb = 6f,
            soundstageWidth = 100f,
        )
        val out = render(extreme, channels = 2, durationSec = 0.6) { _, t ->
            floatArrayOf(sine(31.0, 0.5, t), sine(62.0, 0.5, t))
        }
        val frames = (48_000 * 0.6).roundToInt()
        val limitedPeak = peak(out, 2_000)
        assertTrue("peak $limitedPeak exceeded ceiling", limitedPeak <= ceiling + 0.003)
        assertTrue(out.all { it.isFinite() })
        val rmsValue = rms(out, 2, 0, frames / 2, frames)
        assertTrue("output went silent: $rmsValue", rmsValue > 0.05)
    }

    @Test
    fun `two deck processors share settings and survive stream resets without stacking gain`() {
        val settings = flat(limiter = false).selectPreset(EqPreset.WARM_STUDIO)
        val sampleRate = 48_000
        val frames = 24_000
        val dspA = EqualizerDsp()
        val dspB = EqualizerDsp()
        dspA.setTarget(settings)
        dspB.setTarget(settings)
        dspA.configure(sampleRate, 1)
        dspB.configure(sampleRate, 1)
        fun run(dsp: EqualizerDsp, startFrame: Int): FloatArray {
            val out = FloatArray(frames)
            val chunk = 512
            var frame = 0
            while (frame < frames) {
                val n = min(chunk, frames - frame)
                val slice = FloatArray(n) { i ->
                    sine(1_000.0, 0.2, (startFrame + frame + i).toDouble() / sampleRate)
                }
                dsp.process(slice, n)
                System.arraycopy(slice, 0, out, frame, n)
                frame += n
            }
            return out
        }
        val trackOneA = run(dspA, 0)
        dspA.resetStream()
        val trackTwoA = run(dspA, frames)
        val trackOneB = run(dspB, 0)
        val gainA1 = 20.0 * log10(rms(trackOneA, 1, 0, 12_000, frames) / (0.2 / sqrt(2.0)))
        val gainA2 = 20.0 * log10(rms(trackTwoA, 1, 0, 12_000, frames) / (0.2 / sqrt(2.0)))
        val gainB = 20.0 * log10(rms(trackOneB, 1, 0, 12_000, frames) / (0.2 / sqrt(2.0)))
        val expected = EqualizerDsp.magnitudeResponseDb(settings, 1_000f).toDouble()
        assertEquals(expected, gainA1, 0.6)
        assertEquals(expected, gainA2, 0.6)
        assertEquals(expected, gainB, 0.6)
        assertEquals(gainA1, gainA2, 0.1)
    }

    @Test
    fun `band response is accurate at 44_100 and 96_000 hz`() {
        val boost = flat().withBand(5, 6f)
        assertEquals(6.0, gainDb(boost, 1_000.0, sampleRate = 44_100, durationSec = 1.0), 0.7)
        assertEquals(6.0, gainDb(boost, 1_000.0, sampleRate = 96_000, durationSec = 1.0), 0.7)
        val high = flat().withBand(9, 6f)
        assertEquals(6.0, gainDb(high, 16_000.0, sampleRate = 96_000, durationSec = 1.0), 0.9)
        val low = flat().withBand(0, 6f)
        assertEquals(6.0, gainDb(low, 31.0, sampleRate = 96_000, durationSec = 2.0), 0.8)
    }

    @Test
    fun `phase opposed stereo stays balanced and mono consistent under extreme width`() {
        val settings = flat().withSoundstageWidth(100f)
        val out = render(settings, channels = 2, durationSec = 0.5) { _, t ->
            val s = sine(1_000.0, 0.2, t)
            floatArrayOf(s, -s)
        }
        val frames = 24_000
        val expected = 0.2 / sqrt(2.0) * 1.8
        val left = rms(out, 2, 0, 12_000, frames)
        val right = rms(out, 2, 1, 12_000, frames)
        assertEquals(expected, left, expected * 0.03)
        assertEquals(left, right, 1e-4)
        // The mid signal is unchanged, so L + R cancels exactly like the input.
        var midPeak = 0.0
        for (f in 12_000 until frames) {
            midPeak = max(midPeak, abs(out[f * 2].toDouble() + out[f * 2 + 1].toDouble()))
        }
        assertTrue("mid was altered: $midPeak", midPeak < 1e-3)
    }

    @Test
    fun `limiter disabled while limiting releases smoothly to unity`() {
        val sampleRate = 48_000
        val duration = 2.0
        val frames = (sampleRate * duration).roundToInt()
        val switchFrame = 24_000
        val limited = flat(limiter = true).withPreampDb(6f)
        val bypassed = limited.withLimiterEnabled(false)
        val out = render(
            limited,
            sampleRate = sampleRate,
            durationSec = duration,
            changes = listOf(switchFrame to bypassed),
        ) { _, t -> floatArrayOf(sine(1_000.0, 0.6, t)) }
        assertTrue(out.all { it.isFinite() })
        var limitedPeak = 0.0
        for (i in 8_000 until switchFrame) limitedPeak = max(limitedPeak, abs(out[i].toDouble()))
        assertTrue("limiter did not engage before toggle: $limitedPeak", limitedPeak > ceiling - 0.05)
        assertTrue("peak above ceiling before toggle: $limitedPeak", limitedPeak <= ceiling + 0.003)
        var releasedPeak = 0.0
        for (i in switchFrame + 24_000 until frames) releasedPeak = max(releasedPeak, abs(out[i].toDouble()))
        assertTrue("limiter stayed active after disable: $releasedPeak", releasedPeak > 1.1)
        val transitionDelta = maxAdjacentDelta(out, 1, 0, switchFrame - 200, switchFrame + 8_000)
        val settledDelta = maxAdjacentDelta(out, 1, 0, frames - 8_000, frames)
        assertTrue(
            "click when disabling limiter: $transitionDelta vs $settledDelta",
            transitionDelta <= settledDelta * 1.6 + 0.005,
        )
        var lastPeak = 0.0
        var f = switchFrame + 480
        while (f + 480 <= switchFrame + 24_000) {
            var windowPeak = 0.0
            for (i in f until f + 480) windowPeak = max(windowPeak, abs(out[i].toDouble()))
            assertTrue(
                "gain dipped after disabling limiter at frame $f: $windowPeak < $lastPeak",
                windowPeak >= lastPeak - 0.01,
            )
            lastPeak = windowPeak
            f += 480
        }
    }

    @Test
    fun `crossfade ceiling split keeps combined two deck output within the limiter ceiling`() {
        val sampleRate = 48_000
        val fadeStartFrame = 24_000
        val fadeFrames = 48_000
        val totalFrames = 96_000
        val incomingFrames = 72_000
        val amplitude = 0.98
        val settings = flat(limiter = true)
        val fadeUs = fadeFrames * 1_000_000L / sampleRate

        fun renderDeck(
            role: EqualizerDsp.FadeRole,
            startPositionUs: Long,
            frames: Int,
            gain: (Int) -> Float,
            protect: Boolean,
        ): FloatArray {
            val dsp = EqualizerDsp()
            dsp.setTarget(settings)
            dsp.configure(sampleRate, 1)
            if (protect && role != EqualizerDsp.FadeRole.NONE) {
                dsp.setCrossfadeFade(EqualizerDsp.CrossfadeFade(role, startPositionUs, fadeUs))
            }
            val out = FloatArray(frames)
            val chunk = 256
            var frame = 0
            while (frame < frames) {
                val n = min(chunk, frames - frame)
                val slice = FloatArray(n) { i ->
                    val local = frame + i
                    sine(1_000.0, amplitude, local.toDouble() / sampleRate) * gain(local)
                }
                dsp.setStreamPositionUs(frame * 1_000_000L / sampleRate)
                dsp.process(slice, n)
                System.arraycopy(slice, 0, out, frame, n)
                frame += n
            }
            return out
        }

        fun combinedPeak(protect: Boolean): Double {
            val outgoing = renderDeck(
                EqualizerDsp.FadeRole.OUTGOING,
                fadeStartFrame * 1_000_000L / sampleRate,
                totalFrames,
                gain = { local ->
                    CrossfadeLogic.outgoingVolume((local - fadeStartFrame).toFloat() / fadeFrames)
                },
                protect = protect,
            )
            val incoming = renderDeck(
                EqualizerDsp.FadeRole.INCOMING,
                0L,
                incomingFrames,
                gain = { local -> CrossfadeLogic.incomingVolume(local.toFloat() / fadeFrames) },
                protect = protect,
            )
            var peak = 0.0
            for (k in fadeStartFrame until fadeStartFrame + fadeFrames) {
                val sum = outgoing[k] + incoming[k - fadeStartFrame]
                peak = max(peak, abs(sum.toDouble()))
            }
            return peak
        }

        val unprotectedPeak = combinedPeak(protect = false)
        val protectedPeak = combinedPeak(protect = true)
        assertTrue(
            "unprotected combined peak $unprotectedPeak should exceed the ceiling",
            unprotectedPeak > ceiling + 0.15,
        )
        assertTrue(
            "protected combined peak $protectedPeak exceeded ceiling $ceiling",
            protectedPeak <= ceiling + 0.004,
        )
        assertTrue("protected output went silent: $protectedPeak", protectedPeak > ceiling - 0.1)
    }

    @Test
    fun `crossfade ceiling split leaves quiet material untouched and resets after the fade`() {
        val sampleRate = 48_000
        val fadeFrames = 48_000
        val fadeUs = fadeFrames * 1_000_000L / sampleRate
        val amplitude = 0.1
        val settings = flat(limiter = true)
        val incoming = EqualizerDsp()
        incoming.setTarget(settings)
        incoming.configure(sampleRate, 1)
        incoming.setCrossfadeFade(
            EqualizerDsp.CrossfadeFade(EqualizerDsp.FadeRole.INCOMING, 0L, fadeUs),
        )
        val out = FloatArray(fadeFrames)
        val chunk = 256
        var frame = 0
        while (frame < fadeFrames) {
            val n = min(chunk, fadeFrames - frame)
            val slice = FloatArray(n) { i ->
                val local = frame + i
                sine(1_000.0, amplitude, local.toDouble() / sampleRate) *
                    CrossfadeLogic.incomingVolume(local.toFloat() / fadeFrames)
            }
            incoming.setStreamPositionUs(frame * 1_000_000L / sampleRate)
            incoming.process(slice, n)
            System.arraycopy(slice, 0, out, frame, n)
            frame += n
        }
        val midFrom = fadeFrames / 2 - 2_400
        val midTo = fadeFrames / 2 + 2_400
        val expected = amplitude / sqrt(2.0) * CrossfadeLogic.incomingVolume(0.5f)
        assertEquals(expected, rms(out, 1, 0, midFrom, midTo), expected * 0.03)

        val single = EqualizerDsp()
        single.setTarget(settings)
        single.configure(sampleRate, 1)
        single.setCrossfadeFade(
            EqualizerDsp.CrossfadeFade(EqualizerDsp.FadeRole.OUTGOING, 0L, fadeUs),
        )
        single.clearCrossfadeFade()
        val hot = FloatArray(24_000) { i -> sine(1_000.0, 0.98, i.toDouble() / sampleRate) }
        single.process(hot, hot.size)
        val hotPeak = peak(hot, 4_000)
        assertTrue("cleared fade ceiling $hotPeak", hotPeak <= ceiling + 0.003)
        assertTrue("limiter did not engage: $hotPeak", hotPeak > ceiling - 0.05)
    }
}
