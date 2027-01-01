package com.techpalle.rythm

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.techpalle.rythm.domain.BiquadCoefficients
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricProfile
import com.techpalle.rythm.domain.ParametricProfileCodec
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.playback.ActiveDspOffloadPolicy
import com.techpalle.rythm.playback.EqualizerAudioProcessor
import com.techpalle.rythm.playback.EqualizerDsp
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Numerical verification of the parametric engine: measured rendered response
 * versus analytic RBJ coefficients, Nyquist clamping, high-Q stability,
 * worst-case headroom/clipping, click continuity, offload guard and deck parity.
 */
class ParametricDspTest {

    private fun settings(
        filters: List<ParametricFilter> = ParametricSettings.defaultFilters(),
        profilePreampDb: Float = 0f,
        userPreampDb: Float = 0f,
        mode: EqMode = EqMode.PARAMETRIC,
        limiter: Boolean = false,
        bassBoost: Float = 0f,
        autoHeadroom: Boolean = false,
    ): SoundIntelligenceSettings = SoundIntelligenceSettings(
        activeMode = mode,
        enabled = true,
        graphic = EqualizerSettings(bassBoost = bassBoost, limiterEnabled = limiter),
        parametric = ParametricSettings(
            filters = filters,
            profilePreampDb = profilePreampDb,
            userPreampDb = userPreampDb,
            autoHeadroomEnabled = autoHeadroom,
        ),
    )

    private fun render(
        initial: SoundIntelligenceSettings,
        sampleRate: Int = 48_000,
        channels: Int = 1,
        durationSec: Double = 1.5,
        changes: List<Pair<Int, SoundIntelligenceSettings>> = emptyList(),
        signal: (frame: Int, timeSec: Double) -> FloatArray,
    ): FloatArray {
        val frames = (sampleRate * durationSec).roundToInt()
        val out = FloatArray(frames * channels)
        val dsp = EqualizerDsp()
        dsp.setTarget(initial)
        dsp.configure(sampleRate, channels)
        val ordered = changes.sortedBy { it.first }
        var next = 0
        var frame = 0
        val chunk = 128
        while (frame < frames) {
            while (next < ordered.size && ordered[next].first <= frame) {
                dsp.setTarget(ordered[next].second)
                next++
            }
            val n = min(chunk, frames - frame)
            val slice = FloatArray(n * channels)
            for (i in 0 until n) {
                val values = signal(frame + i, (frame + i).toDouble() / sampleRate)
                for (c in 0 until channels) slice[i * channels + c] = values.getOrElse(c) { 0f }
            }
            dsp.process(slice, n)
            System.arraycopy(slice, 0, out, frame * channels, n * channels)
            frame += n
        }
        return out
    }

    private fun sine(freq: Double, amp: Double, time: Double): Float =
        (amp * sin(2.0 * PI * freq * time)).toFloat()

    private fun rms(values: FloatArray, fromFrame: Int, toFrame: Int, stride: Int = 1, offset: Int = 0): Double {
        val from = fromFrame.coerceIn(0, values.size / stride)
        val to = toFrame.coerceIn(from + 1, values.size / stride)
        var sum = 0.0
        for (f in from until to) {
            val v = values[f * stride + offset].toDouble()
            sum += v * v
        }
        return sqrt(sum / (to - from))
    }

    private fun peak(values: FloatArray, fromFrame: Int = 0): Double {
        var p = 0.0
        for (i in fromFrame.coerceAtLeast(0)..values.lastIndex) p = max(p, abs(values[i].toDouble()))
        return p
    }

    private fun measuredToneDb(
        settings: SoundIntelligenceSettings,
        freq: Double,
        sampleRate: Int,
        amplitude: Double = 0.05,
    ): Double {
        val duration = 1.2
        val out = render(settings, sampleRate = sampleRate, durationSec = duration) { _, t ->
            floatArrayOf(sine(freq, amplitude, t))
        }
        val start = (sampleRate * 0.5).roundToInt()
        val end = (sampleRate * duration).roundToInt() - (sampleRate * 0.05).roundToInt()
        // Look-ahead delay is 2 ms; measuring well after it is settled.
        return 20.0 * log10(rms(out, start, end) / (amplitude / sqrt(2.0)))
    }

    @Test
    fun `measured steady state response matches analytic coefficients within 0 1 dB at 44 1 48 and 96 kHz`() {
        for (fs in listOf(44_100, 48_000, 96_000)) {
            val filters = listOf(
                ParametricFilter(true, ParametricFilterType.PEAKING, 500f, 7.5f, 1.8f),
                ParametricFilter(true, ParametricFilterType.LOW_SHELF, 120f, 4f, 0.71f),
                ParametricFilter(true, ParametricFilterType.HIGH_SHELF, 6000f, 5f, 0.71f),
                ParametricFilter(true, ParametricFilterType.NOTCH, 2000f, 0f, 3f),
            )
            val state = settings(filters = filters, profilePreampDb = -2f, userPreampDb = 1f)
            // 2 kHz is the exact notch centre where the analytic response tends
            // to -infinity; compare off-centre points and test notch depth below.
            for (hz in listOf(100.0, 500.0, 1000.0, 6000.0, 10_000.0)) {
                if (hz >= fs * 0.45) continue
                val expected = EqualizerDsp.soundIntelligenceResponseDb(state, hz.toFloat(), fs).toDouble()
                val measured = measuredToneDb(state, hz, fs)
                assertEquals(
                    "fs=$fs hz=$hz expected=$expected measured=$measured",
                    expected,
                    measured,
                    0.1,
                )
            }
        }
    }

    @Test
    fun `per filter analytic magnitude matches rendered response at every filter type`() {
        val fs = 48_000
        for (type in ParametricFilterType.entries) {
            val filter = ParametricFilter(true, type, 1000f, 8f, 1.5f)
            val coeff = BiquadCoefficients.forFilter(filter, fs)
            val state = settings(filters = listOf(filter))
            for (hz in listOf(150.0, 1000.0, 7000.0)) {
                val expected = EqualizerDsp.soundIntelligenceResponseDb(state, hz.toFloat(), fs).toDouble()
                val measured = measuredToneDb(state, hz, fs)
                if (expected <= -47.9) {
                    // Notch depth exceeds the analytic preview's -48 dB clamp;
                    // verify the rendered tone is deep in the noise floor.
                    assertTrue("$type @ $hz Hz notch depth", measured < -40.0)
                } else {
                    assertEquals("$type @ $hz Hz", expected, measured, 0.1)
                }
            }
        }
        // A notch attenuates its centre substantially relative to its skirts.
        val notch = ParametricFilter(true, ParametricFilterType.NOTCH, 2000f, 0f, 3f)
        val notchState = settings(filters = listOf(notch), profilePreampDb = -15f)
        val centreDb = measuredToneDb(notchState, 2000.0, 48_000)
        val skirtDb = measuredToneDb(notchState, 1000.0, 48_000)
        assertTrue("notch centre $centreDb vs skirt $skirtDb", skirtDb - centreDb > 20.0)
    }

    @Test
    fun `frequency clamps per stream to lower of 20 kHz and 0 45 fs`() {
        val filter = ParametricFilter(true, ParametricFilterType.PEAKING, 20_000f, 9f, 2f)
        val state = settings(filters = listOf(filter))
        // 44.1 kHz clamps to 19.845 kHz; the response at 15 kHz uses the clamped centre.
        val analytic = EqualizerDsp.soundIntelligenceResponseDb(state, 15_000f, 44_100).toDouble()
        val measured = measuredToneDb(state, 15_000.0, 44_100)
        assertEquals("44.1 kHz clamp", analytic, measured, 0.1)
        val unclamped = BiquadCoefficients.magnitudeDb(
            BiquadCoefficients.forFilter(filter, 48_000),
            15_000f,
            44_100,
        )
        assertTrue(abs(analytic - unclamped) > 0.05)
    }

    @Test
    fun `high Q and maximum gain filters stay finite and bounded`() {
        for (fs in listOf(44_100, 48_000, 96_000)) {
            for (type in ParametricFilterType.entries) {
                for (gain in listOf(-15f, 15f)) {
                    val filter = ParametricFilter(true, type, 1000f, gain, 10f)
                    val coeff = BiquadCoefficients.forFilter(filter, fs)
                    assertTrue("$type coeff finite", coeff.isStable)
                    val state = settings(filters = listOf(filter))
                    val out = render(state, sampleRate = fs, durationSec = 0.4) { _, t ->
                        floatArrayOf(sine(1000.0, 0.1, t))
                    }
                    val p = peak(out)
                    assertTrue("finite output $type $gain @ $fs", p.isFinite() && p < 3.0)
                    assertTrue("response non-zero", p > 0.001)
                }
            }
        }
        val invalid = ParametricFilter(
            true,
            ParametricFilterType.PEAKING,
            Float.NaN,
            Float.POSITIVE_INFINITY,
            Float.NaN,
        )
        assertTrue(BiquadCoefficients.forFilter(invalid, 48_000).isStable)
    }

    @Test
    fun `worst case boost combination applies dense grid headroom and never clips with limiter`() {
        val boosts = ArrayList<ParametricFilter>()
        // Maximum 10 overlapping filters: every boost adds at the same centre
        // (~20 dB), which the dense grid must see and safety headroom must cover.
        for (i in 0 until 10) {
            boosts += ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 2.2f, 2f)
        }
        val state = settings(
            filters = boosts,
            profilePreampDb = -6f,
            userPreampDb = 0f,
            limiter = true,
            autoHeadroom = true,
        )
        val headroom = computeAutoHeadroom(state.parametric, 48_000)
        assertTrue("dense grid sees overlapping boost", headroom.peakResponseDb > 20f)
        assertTrue("auto headroom attenuates", headroom.autoHeadroomDb < -10f)
        assertEquals(-6f, headroom.profilePreampDb, 0.001f)
        assertTrue("no double-applied preamp", headroom.totalPreampDb < headroom.autoHeadroomDb + 0.01f)
        assertTrue("combined peak under 0 dBFS", headroom.combinedPeakDb <= 0.05f)

        // Dense full-scale multi-tone excitation at the boosted frequencies.
        val excitation = { frame: Int, t: Double ->
            var s = 0.0
            for (k in 1..8) s += sin(2.0 * PI * (80.0 * k * k) * t) / 8.0
            floatArrayOf(s.coerceIn(-1.0, 1.0).toFloat())
        }
        val out = render(state, sampleRate = 48_000, durationSec = 0.6, signal = excitation)
        val p = peak(out, (48_000 * 0.1).roundToInt())
        assertTrue("limiter ceiling exceeded: $p", p <= EqualizerDsp.LIMITER_CEILING + 0.02f)
        assertTrue("finite", p.isFinite())
        assertEquals(
            headroom.profilePreampDb + headroom.userPreampDb + headroom.autoHeadroomDb,
            headroom.totalPreampDb,
            0.001f,
        )
    }

    /**
     * Continuity method (Stage 1 item 5): render a pure sine through the real
     * DSP while a parameter moves, and render a reference of the same parameter
     * path with a much finer (per-sample) update step. Measure:
     *  - level difference vs the fine-step reference in dBFS, and
     *  - broadband click energy using a second-difference high-pass filter,
     *    compared against the static-parameter noise floor.
     *
     * Acceptance thresholds (48 kHz, 440 Hz @ 0.2 amplitude):
     *  - reference error <= -12 dB (0.25 relative RMS) after compensating the
     *    2 ms look-ahead delay and the ~0.33 ms half-block latency: 32-frame
     *    (0.67 ms) control-block coefficient quantization leaves ~0.2 rad phase
     *    error during rapid modulation; a click or zipper discontinuity would
     *    exceed this by several dB.
     *  - high-frequency residual <= max(3x static floor, -80 dBFS): second
     *    difference attenuates the 440 Hz tone by ~(2*pi*440/48000)^2 ~ -50 dB,
     *    so even a 0.002 step discontinuity stands out above the static floor.
     */
    /**
     * Per-sample reference of the DSP's parameter path and filter states.
     * Uses the same one-pole smoothing constants but updates coefficients and
     * DF2 state every sample instead of once per 32-frame control block, so the
     * measured error isolates control-block discretization rather than the
     * quasi-static filter-state lag.
     */
    private fun perSampleReference(
        initial: SoundIntelligenceSettings,
        changes: List<Pair<Int, SoundIntelligenceSettings>>,
        frames: Int,
        sampleRate: Int,
    ): FloatArray {
        val kParam = 1.0 - kotlin.math.exp(-1.0 / (sampleRate * EqualizerDsp.PARAM_SMOOTH_SEC))
        val kBypass = 1.0 - kotlin.math.exp(-1.0 / (sampleRate * EqualizerDsp.BYPASS_SMOOTH_SEC))
        val delay = max(1, (sampleRate * EqualizerDsp.LIMITER_LOOKAHEAD_SEC).roundToInt())
        val ordered = changes.sortedBy { it.first }
        var target = initial.normalized()
        var nextChange = 0
        val sBand = FloatArray(EqualizerDsp.BAND_COUNT)
        val aBand = FloatArray(EqualizerDsp.BAND_COUNT)
        val bandCoeff = Array(EqualizerDsp.BAND_COUNT) { BiquadCoefficients.IDENTITY }
        val z1 = FloatArray(EqualizerDsp.BAND_COUNT)
        val z2 = FloatArray(EqualizerDsp.BAND_COUNT)
        var sFreq = 1000f
        var aFreq = 1000f
        var sGain = 0f
        var aGain = 0f
        var sQ = ParametricFilter.DEFAULT_Q
        var aQ = ParametricFilter.DEFAULT_Q
        var paramCoeff = BiquadCoefficients.IDENTITY
        var pz1 = 0f
        var pz2 = 0f
        var paramBlend = 1f
        var paramPreamp = 1f
        var wetMix = if (target.enabled) 1f else 0f
        var modeMix = if (target.activeMode == EqMode.PARAMETRIC) 1f else 0f
        var abMix = if (target.abBypass && target.enabled) 1f else 0f
        var smoothedAbMatch = 10.0.pow(
            (if (target.abBypass && target.enabled) EqualizerDsp.abMatchGainDb(target, sampleRate) else 0f) / 20.0,
        ).toFloat()
        var appliedAbMatch = smoothedAbMatch
        val ring = FloatArray(delay)
        val out = FloatArray(frames)
        fun computeParam() {
            paramCoeff = BiquadCoefficients.forFilter(
                ParametricFilter(true, ParametricFilterType.PEAKING, aFreq, aGain, aQ),
                sampleRate,
            )
        }
        for (n in 0 until frames) {
            while (nextChange < ordered.size && ordered[nextChange].first <= n) {
                target = ordered[nextChange].second.normalized()
                nextChange++
            }
            for (i in 0 until EqualizerDsp.BAND_COUNT) {
                val t = target.graphic.bands.getOrElse(i) { 0f }
                sBand[i] += (t - sBand[i]) * kParam.toFloat()
                if (abs(sBand[i] - aBand[i]) > 0.001f) {
                    aBand[i] = sBand[i]
                    bandCoeff[i] = BiquadCoefficients.forFilter(
                        ParametricFilter(
                            true,
                            ParametricFilterType.PEAKING,
                            EqualizerSettings.BAND_FREQUENCIES[i],
                            aBand[i],
                            EqualizerDsp.BAND_Q,
                        ),
                        sampleRate,
                    )
                }
            }
            val pf = target.parametric.filters.firstOrNull() ?: ParametricFilter()
            val tFreq = ParametricFilter.effectiveFrequency(pf.frequencyHz, sampleRate)
            val tGain = pf.gainDb
            val tQ = pf.q
            sFreq += (tFreq - sFreq) * kParam.toFloat()
            sGain += (tGain - sGain) * kParam.toFloat()
            sQ += (tQ - sQ) * kParam.toFloat()
            if (abs(sFreq - aFreq) > 0.05f || abs(sGain - aGain) > 0.005f || abs(sQ - aQ) > 0.002f) {
                aFreq = sFreq
                aGain = sGain
                aQ = sQ
                computeParam()
            }
            val tBlend = if (pf.enabled) 1f else 0f
            paramBlend += (tBlend - paramBlend) * kBypass.toFloat()
            val tPreamp = ParametricSettings.preampLinear(
                computeAutoHeadroom(target.parametric, sampleRate).totalPreampDb,
            )
            paramPreamp += (tPreamp - paramPreamp) * kParam.toFloat()
            val tWet = if (target.enabled) 1f else 0f
            wetMix += (tWet - wetMix) * kBypass.toFloat()
            val tMode = if (target.activeMode == EqMode.PARAMETRIC) 1f else 0f
            modeMix += (tMode - modeMix) * kBypass.toFloat()
            val tAb = if (target.abBypass && target.enabled) 1f else 0f
            abMix += (tAb - abMix) * kBypass.toFloat()
            val abActive = target.enabled && target.abBypass
            val tAbMatch = 10.0.pow(
                (if (abActive) EqualizerDsp.abMatchGainDb(target, sampleRate) else 0f) / 20.0,
            ).toFloat()
            smoothedAbMatch += (tAbMatch - smoothedAbMatch) * kParam.toFloat()
            appliedAbMatch = smoothedAbMatch

            val x = (0.2 * sin(2.0 * PI * 440.0 * n / sampleRate)).toFloat()
            var g = x * EqualizerSettings.preampLinearFor(target.graphic.preampDb)
            for (i in 0 until EqualizerDsp.BAND_COUNT) {
                val c = bandCoeff[i]
                val y = c.b0 * g + z1[i]
                z1[i] = c.b1 * g - c.a1 * y + z2[i]
                z2[i] = c.b2 * g - c.a2 * y
                g = y
            }
            val px = x * paramPreamp
            val py = paramCoeff.b0 * px + pz1
            pz1 = paramCoeff.b1 * px - paramCoeff.a1 * py + pz2
            pz2 = paramCoeff.b2 * px - paramCoeff.a2 * py
            val p = px + (py - px) * paramBlend
            val wet = g + (p - g) * modeMix
            val mixed = x + (wet - x) * wetMix
            val compared = x * appliedAbMatch
            val finalMixed = mixed + (compared - mixed) * abMix
            out[n] = ring[n % delay]
            ring[n % delay] = finalMixed
        }
        return out
    }

    private fun assertContinuity(
        label: String,
        initial: SoundIntelligenceSettings,
        changes: List<Pair<Int, SoundIntelligenceSettings>>,
        reference: FloatArray,
        transitionStart: Int,
        transitionEnd: Int,
        sampleRate: Int = 48_000,
    ) {
        val frames = (sampleRate * 1.2).roundToInt()
        val toneHz = 440.0
        val amp = 0.2
        val actual = render(initial, sampleRate = sampleRate, durationSec = 1.2, changes = changes) { _, t ->
            floatArrayOf(sine(toneHz, amp, t))
        }
        // Per-block coefficient updates carry an average half-block (16 frame)
        // latency relative to per-sample updates; aligning it leaves only the
        // true discretization/click residual.
        val align = max(1, (sampleRate * EqualizerDsp.LIMITER_LOOKAHEAD_SEC).roundToInt()) +
            EqualizerDsp.BLOCK_FRAMES / 2
        val from = transitionStart + 1_000
        val to = transitionEnd - 1_000
        var sumErr = 0.0
        var sumRef = 0.0
        for (n in from until to) {
            val ref = reference[n - align].toDouble()
            val err = actual[n].toDouble() - ref
            sumErr += err * err
            sumRef += ref * ref
        }
        val errorDb = 20.0 * log10(sqrt(sumErr / (to - from)) / sqrt(sumRef / (to - from)).coerceAtLeast(1e-12))
        val static = render(initial, sampleRate = sampleRate, durationSec = 1.2) { _, t ->
            floatArrayOf(sine(toneHz, amp, t))
        }
        val hfWindowStart = (transitionStart - 200).coerceAtLeast(2)
        val hfWindowEnd = (transitionEnd + 2_000).coerceAtMost(frames - 1)
        fun hfResidual(buf: FloatArray): Double {
            var sum = 0.0
            var count = 0
            for (n in hfWindowStart until hfWindowEnd) {
                val d = buf[n] - 2f * buf[n - 1] + buf[n - 2]
                sum += d.toDouble() * d
                count++
            }
            return sqrt(sum / count.coerceAtLeast(1))
        }
        val hf = hfResidual(actual)
        val hfFloor = hfResidual(static)
        val hfLimit = max(3.0 * hfFloor, 1e-4 /* -80 dBFS */)
        assertTrue(
            "$label reference error ${errorDb} dB exceeds -12 dB (hf=$hf floor=$hfFloor)",
            errorDb <= -12.0,
        )
        assertTrue(
            "$label broadband click energy $hf exceeds floor $hfLimit",
            hf <= hfLimit,
        )
    }

    private fun filterGainRampState(gainDb: Float): SoundIntelligenceSettings = settings(
        filters = listOf(ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, gainDb, 2f)),
        // Enough fixed preamp that automatic headroom stays at 0 dB across the
        // whole +12..-12 dB slider sweep, isolating the smoothing behaviour.
        profilePreampDb = -15f,
    )

    @Test
    fun `rapid slider movement stays continuous against per sample reference`() {
        val fs = 48_000
        val startFrame = 12_000
        val endFrame = 31_200
        val initial = filterGainRampState(12f)
        val changes = (startFrame..endFrame step 64).map { frame ->
            val p = (frame - startFrame).toDouble() / (endFrame - startFrame)
            frame to filterGainRampState((12f - 24f * p).toFloat())
        }
        assertContinuity(
            label = "rapid slider",
            initial = initial,
            changes = changes,
            reference = perSampleReference(initial, changes, (fs * 1.2).roundToInt(), fs),
            transitionStart = startFrame,
            transitionEnd = endFrame + 2_400,
        )
    }

    @Test
    fun `mode switch filter bypass and A B compare stay continuous`() {
        val fs = 48_000
        val switchFrame = 14_400
        val filter = ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 6f, 2f)
        val graphic = settings(
            filters = ParametricSettings.defaultFilters(),
            mode = EqMode.GRAPHIC,
            limiter = false,
        ).withGraphic { it.copy(bands = List(10) { 6f }) }
        val parametric = settings(
            filters = listOf(filter),
            mode = EqMode.PARAMETRIC,
            profilePreampDb = -6f,
        )
        val parametricBypassed = parametric.withParametric {
            it.withFilter(0) { f -> f.copy(enabled = false) }
        }
        val abBypass = parametric.withAbBypass(true)
        val frameCount = (fs * 1.2).roundToInt()

        assertContinuity(
            label = "mode switch",
            initial = graphic,
            changes = listOf(switchFrame to parametric),
            reference = perSampleReference(graphic, listOf(switchFrame to parametric), frameCount, fs),
            transitionStart = switchFrame,
            transitionEnd = switchFrame + 2_400,
        )

        val bypassChanges = listOf(switchFrame to parametricBypassed)
        assertContinuity(
            label = "filter bypass",
            initial = parametric,
            changes = bypassChanges,
            reference = perSampleReference(parametric, bypassChanges, frameCount, fs),
            transitionStart = switchFrame,
            transitionEnd = switchFrame + 2_400,
        )

        val abChanges = listOf(switchFrame to abBypass, (switchFrame + 4_800) to parametric)
        assertContinuity(
            label = "A/B compare",
            initial = parametric,
            changes = abChanges,
            reference = perSampleReference(parametric, abChanges, frameCount, fs),
            transitionStart = switchFrame,
            transitionEnd = switchFrame + 7_200,
        )
    }

    @Test
    fun `device profile switch stays continuous during steady sine`() {
        val fs = 48_000
        val switchFrame = 14_400
        val frameCount = (fs * 1.2).roundToInt()
        val global = SoundIntelligenceSettings.DEFAULT
        val deviceProfile = settings(
            filters = listOf(
                ParametricFilter(true, ParametricFilterType.LOW_SHELF, 120f, 4f, 0.7f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 3000f, -3f, 1.2f),
                ParametricFilter(true, ParametricFilterType.HIGH_SHELF, 8000f, 2f, 0.7f),
            ),
            mode = EqMode.PARAMETRIC,
            profilePreampDb = -4f,
            userPreampDb = -1f,
        )
        val backToGlobal = SoundIntelligenceSettings.DEFAULT
        val changes = listOf(switchFrame to deviceProfile, (switchFrame + 4_800) to backToGlobal)
        assertContinuity(
            label = "device profile switch",
            initial = global,
            changes = changes,
            reference = perSampleReference(global, changes, frameCount, fs),
            transitionStart = switchFrame,
            transitionEnd = switchFrame + 7_200,
        )
    }

    @Test
    fun `offload stays disabled whenever custom DSP is active`() {
        assertEquals(
            androidx.media3.exoplayer.audio.AudioSink.OFFLOAD_MODE_DISABLED,
            ActiveDspOffloadPolicy.offloadModeFor(true),
        )
        assertEquals(
            androidx.media3.exoplayer.audio.AudioSink.OFFLOAD_MODE_DISABLED,
            ActiveDspOffloadPolicy.offloadModeFor(false),
        )
        val root = File("src/main/java/com/techpalle/rythm")
        val factory = File(root, "playback/GainAutomationAudioProcessor.kt").readText()
        assertTrue("custom sink must explicitly disable offload", factory.contains("setOffloadMode("))
        val engine = File(root, "playback/PlaybackEngine.kt").readText()
        assertFalse("player must not enable audio offload preferences", engine.contains("AudioOffloadPreferences"))
    }

    @Test
    fun `both decks receive identical parametric settings across formats and sample rates`() {
        val profile = ParametricProfileCodec.parse(autoEqText(), "Test ParametricEQ.txt").profile!!
        val state = SoundIntelligenceSettings(
            activeMode = EqMode.PARAMETRIC,
            parametric = profile.settings.copy(userPreampDb = 1.5f),
        )
        for (rate in listOf(44_100, 48_000, 96_000)) {
            for (channels in listOf(1, 2)) {
                for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
                    val format = AudioFormat(rate, channels, encoding)
                    val deckA = EqualizerAudioProcessor()
                    val deckB = EqualizerAudioProcessor()
                    listOf(deckA, deckB).forEach {
                        it.updateSettings(state)
                        it.configure(format)
                        it.flush()
                    }
                    val frames = 2_048
                    val input = encode(format, frames) { frame, ch ->
                        (0.15 * sin(2.0 * PI * 440.0 * frame / rate) + 0.05 * ch).toFloat()
                    }
                    val a = deckA.processBuffer(input.duplicate(), format)
                    val b = deckB.processBuffer(input.duplicate(), format)
                    assertEquals("parity @ $rate ch=$channels enc=$encoding", a.size, b.size)
                    for (i in a.indices) {
                        assertEquals("sample $i @ $rate", a[i], b[i], 1e-6f)
                    }
                    assertTrue("non-silent output", a.any { abs(it) > 1e-4f })
                }
            }
        }
    }

    private fun autoEqText(): String = """
        Preamp: -5.4 dB
        Filter 1: ON LSC Fc 105 Hz Gain -0.5 dB Q 0.70
        Filter 2: ON PK Fc 209 Hz Gain -3.6 dB Q 0.45
        Filter 3: ON PK Fc 6825 Hz Gain 5.8 dB Q 0.75
        Filter 4: ON PK Fc 9337 Hz Gain 1.3 dB Q 2.57
    """.trimIndent()

    private fun encode(
        format: AudioFormat,
        frames: Int,
        signal: (frame: Int, channel: Int) -> Float,
    ): ByteBuffer {
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val buffer = ByteBuffer.allocateDirect(frames * format.channelCount * bytesPerSample)
            .order(ByteOrder.nativeOrder())
        for (frame in 0 until frames) {
            for (ch in 0 until format.channelCount) {
                val v = signal(frame, ch)
                if (format.encoding == C.ENCODING_PCM_FLOAT) buffer.putFloat(v)
                else buffer.putShort((v.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort())
            }
        }
        buffer.flip()
        return buffer
    }

    private fun EqualizerAudioProcessor.processBuffer(
        input: ByteBuffer,
        format: AudioFormat,
    ): FloatArray {
        queueInput(input)
        val out = getOutput()
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val copy = ByteBuffer.allocateDirect(out.remaining()).order(ByteOrder.nativeOrder())
        while (out.hasRemaining()) copy.put(out)
        copy.flip()
        return FloatArray(copy.remaining() / bytesPerSample) {
            if (format.encoding == C.ENCODING_PCM_FLOAT) copy.float
            else copy.short / 32768f
        }
    }

    @Test
    fun `graph preview curve matches DSP response source and is deterministic`() {
        val settings = com.techpalle.rythm.domain.SoundIntelligenceSettings(
            activeMode = com.techpalle.rythm.domain.EqMode.PARAMETRIC,
            parametric = com.techpalle.rythm.domain.ParametricSettings(
                filters = listOf(
                    com.techpalle.rythm.domain.ParametricFilter(
                        frequencyHz = 1000f,
                        gainDb = 6f,
                        q = 1.0f,
                        type = com.techpalle.rythm.domain.ParametricFilterType.PEAKING,
                        enabled = true,
                    ),
                ),
            ),
        )
        val curve = com.techpalle.rythm.playback.EqualizerDsp.soundIntelligencePreviewResponse(settings, pointCount = 256)
        assertEquals(256, curve.size)
        assertTrue(curve.all { it.isFinite() })
        val curve2 = com.techpalle.rythm.playback.EqualizerDsp.soundIntelligencePreviewResponse(settings, pointCount = 256)
        assertEquals(curve.toList(), curve2.toList())

        // Graph uses the same DSP response function as the engine preview.
        val minHz = 20f
        val maxHz = 20_000f
        val sr = 48_000
        for (i in listOf(0, 64, 128, 192, 255)) {
            val t = i.toFloat() / 255f
            val hz = minHz * (maxHz / minHz).pow(t)
            val expected = com.techpalle.rythm.playback.EqualizerDsp.soundIntelligenceResponseDb(settings, hz, sr)
            assertEquals("i=$i hz=$hz", expected, curve[i], 1e-4f)
        }
        // Shape sanity: boosted band is above edges (headroom shifts absolute level down).
        val peakIdx = curve.indices.maxBy { curve[it] }
        val peak = curve[peakIdx]
        val edge = curve.first()
        assertTrue("peak=$peak edge=$edge idx=$peakIdx", peak > edge + 3.0f)
    }
}
