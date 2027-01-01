package com.techpalle.rythm

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.techpalle.rythm.domain.BiquadCoefficients
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.playback.EqualizerAudioProcessor
import com.techpalle.rythm.playback.EqualizerDsp
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Objective audio-quality measurements (generated signals only, no audio
 * files). Writes a plain text report to app/build/audio-quality-metrics.txt
 * so before/after numbers can be copied into docs/audio/DEEP_DIVE_LOG.md.
 */
class AudioQualityHarnessTest {

    private val report = StringBuilder()

    private fun line(text: String) {
        println("QUALITY $text")
        report.appendLine(text)
    }

    private fun fmt(value: Double): String = String.format(java.util.Locale.US, "%.3f", value)

    private fun renderDsp(
        settings: SoundIntelligenceSettings,
        sampleRate: Int = 48_000,
        channels: Int = 1,
        frames: Int,
        signal: (frame: Int, timeSec: Double) -> FloatArray,
    ): FloatArray {
        val out = FloatArray(frames * channels)
        val dsp = EqualizerDsp()
        dsp.setTarget(settings)
        dsp.configure(sampleRate, channels)
        var frame = 0
        val chunk = 256
        while (frame < frames) {
            val n = minOf(chunk, frames - frame)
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

    private fun graphic(
        bands: List<Float> = EqualizerSettings.DEFAULT_BANDS,
        preampDb: Float = 0f,
        bassBoost: Float = 0f,
        limiter: Boolean = false,
        enabled: Boolean = true,
        preset: EqPreset = EqPreset.FLAT,
    ): SoundIntelligenceSettings = SoundIntelligenceSettings(
        activeMode = EqMode.GRAPHIC,
        enabled = enabled,
        graphic = EqualizerSettings(
            enabled = true,
            bands = bands,
            preset = preset,
            preampDb = preampDb,
            bassBoost = bassBoost,
            soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
            limiterEnabled = limiter,
        ),
    )

    private fun parametric(
        filters: List<ParametricFilter>,
        profilePreampDb: Float = 0f,
        userPreampDb: Float = 0f,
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
        ),
    )

    private fun rms(values: FloatArray, from: Int, to: Int, stride: Int = 1, offset: Int = 0): Double {
        var sum = 0.0
        for (i in from until to) {
            val v = values[i * stride + offset].toDouble()
            sum += v * v
        }
        return sqrt(sum / (to - from))
    }

    private data class DoubleBiquad(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double) {
        fun magnitude(freq: Double, fs: Double): Double {
            val w = 2.0 * PI * freq / fs
            val c1 = cos(w)
            val s1 = sin(w)
            val c2 = cos(2 * w)
            val s2 = sin(2 * w)
            val nr = b0 + b1 * c1 + b2 * c2
            val ni = -(b1 * s1 + b2 * s2)
            val dr = 1.0 + a1 * c1 + a2 * c2
            val di = -(a1 * s1 + a2 * s2)
            return sqrt((nr * nr + ni * ni) / (dr * dr + di * di))
        }
    }

    /** Ideal double-precision RBJ reference that mirrors the DSP's documented chain (mono). */
    private fun idealGainDb(settings: SoundIntelligenceSettings, freq: Double, fs: Int): Double {
        val f = freq.coerceIn(1.0, fs * 0.45)
        var mag = 1.0
        if (settings.activeMode == EqMode.GRAPHIC) {
            val g = settings.graphic
            val trim = EqualizerDsp.presetTrimDb(g, fs)
            val preamp = 10.0.pow((EqualizerSettings.normalizePreamp(g.preampDb) + trim) / 20.0)
            mag *= preamp
            for (i in 0 until EqualizerSettings.BAND_COUNT) {
                val gain = g.bands.getOrElse(i) { 0f }.toDouble()
                if (abs(gain) < 0.001) continue
                val bandF = minOf(EqualizerSettings.BAND_FREQUENCIES[i].toDouble(), fs * 0.45)
                val w0 = 2 * PI * bandF / fs
                val a = 10.0.pow(gain / 40.0)
                val alpha = sin(w0) / (2.0 * 1.41)
                val b0 = 1 + alpha * a
                val b1 = -2 * cos(w0)
                val b2 = 1 - alpha * a
                val a0 = 1 + alpha / a
                val a1 = -2 * cos(w0)
                val a2 = 1 - alpha / a
                mag *= DoubleBiquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0).magnitude(f, fs.toDouble())
            }
            val bassDb = EqualizerSettings.bassBoostDbFor(g.bassBoost).toDouble()
            if (bassDb > 0.001) {
                val shelfF = minOf(100.0, fs * 0.45)
                val a = 10.0.pow(bassDb / 40.0)
                val w0 = 2 * PI * shelfF / fs
                val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.8 - 1.0) + 2.0)
                val t = 2 * sqrt(a) * alpha
                val b0 = a * ((a + 1) - (a - 1) * cos(w0) + t)
                val b1 = 2 * a * ((a - 1) - (a + 1) * cos(w0))
                val b2 = a * ((a + 1) - (a - 1) * cos(w0) - t)
                val a0 = (a + 1) + (a - 1) * cos(w0) + t
                val a1 = -2 * ((a - 1) + (a + 1) * cos(w0))
                val a2 = (a + 1) + (a - 1) * cos(w0) - t
                mag *= DoubleBiquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0).magnitude(f, fs.toDouble())
            }
        } else {
            val p = settings.parametric.normalized()
            val headroom = computeAutoHeadroom(p, fs)
            mag *= 10.0.pow(headroom.totalPreampDb / 20.0)
            for (filter in p.filters) {
                if (!filter.enabled) continue
                val c = BiquadCoefficients.forFilter(filter, fs)
                // Reference coefficients recomputed in double, not from float storage.
                val ref = idealParametricBiquad(filter, fs)
                mag *= ref.magnitude(f, fs.toDouble())
            }
        }
        return 20.0 * log10(mag.coerceAtLeast(1e-12))
    }

    private fun idealParametricBiquad(filter: ParametricFilter, fs: Int): DoubleBiquad {
        val clean = filter.normalized()
        val f = ParametricFilter.effectiveFrequency(clean.frequencyHz, fs).toDouble()
        val q = clean.q.toDouble()
        val gainDb = if (clean.type == ParametricFilterType.NOTCH) 0.0 else clean.gainDb.toDouble()
        val w0 = 2 * PI * f / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val a = 10.0.pow(gainDb / 40.0)
        val alpha = sinW0 / (2 * q)
        val twoSqrtAAlpha = 2 * sqrt(a) * alpha
        var b0 = 1.0
        var b1 = 0.0
        var b2 = 0.0
        var a0 = 1.0
        var a1 = 0.0
        var a2 = 0.0
        when (clean.type) {
            ParametricFilterType.PEAKING -> {
                b0 = 1 + alpha * a; b1 = -2 * cosW0; b2 = 1 - alpha * a
                a0 = 1 + alpha / a; a1 = -2 * cosW0; a2 = 1 - alpha / a
            }
            ParametricFilterType.LOW_SHELF -> {
                val sa = sinW0 / 2 * sqrt((a + 1 / a) * 1.0 + 2.0)
                val t = 2 * sqrt(a) * sa
                b0 = a * ((a + 1) - (a - 1) * cosW0 + t)
                b1 = 2 * a * ((a - 1) - (a + 1) * cosW0)
                b2 = a * ((a + 1) - (a - 1) * cosW0 - t)
                a0 = (a + 1) + (a - 1) * cosW0 + t
                a1 = -2 * ((a - 1) + (a + 1) * cosW0)
                a2 = (a + 1) + (a - 1) * cosW0 - t
            }
            ParametricFilterType.HIGH_SHELF -> {
                val sa = sinW0 / 2 * sqrt((a + 1 / a) * 1.0 + 2.0)
                val t = 2 * sqrt(a) * sa
                b0 = a * ((a + 1) + (a - 1) * cosW0 + t)
                b1 = -2 * a * ((a - 1) + (a + 1) * cosW0)
                b2 = a * ((a + 1) + (a - 1) * cosW0 - t)
                a0 = (a + 1) - (a - 1) * cosW0 + t
                a1 = 2 * ((a - 1) - (a + 1) * cosW0)
                a2 = (a + 1) - (a - 1) * cosW0 - t
            }
            ParametricFilterType.NOTCH -> {
                b0 = 1.0; b1 = -2 * cosW0; b2 = 1.0
                a0 = 1 + alpha; a1 = -2 * cosW0; a2 = 1 - alpha
            }
        }
        return DoubleBiquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun measuredToneDb(settings: SoundIntelligenceSettings, freq: Double, fs: Int, amp: Double): Double {
        val frames = (fs * 0.7).roundToInt()
        val out = renderDsp(settings, fs, 1, frames) { f, t -> floatArrayOf((amp * sin(2 * PI * freq * t)).toFloat()) }
        val from = (fs * 0.3).roundToInt()
        val to = (fs * 0.65).roundToInt()
        val level = rms(out, from, to)
        val input = amp / sqrt(2.0)
        return 20.0 * log10(level.coerceAtLeast(1e-12) / input)
    }

    private fun frequencyResponseError(label: String, settings: SoundIntelligenceSettings, fs: Int = 48_000) {
        val freqs = listOf(20.0, 25.0, 31.0, 40.0, 50.0, 62.0, 80.0, 100.0, 125.0, 160.0, 250.0, 400.0, 500.0,
            800.0, 1000.0, 1600.0, 2000.0, 3150.0, 4000.0, 6300.0, 8000.0, 10_000.0, 12_500.0, 16_000.0, 18_000.0)
        var maxErr = 0.0
        var worstFreq = 0.0
        var worstMeasured = 0.0
        var worstIdeal = 0.0
        var deepestMeasured = 0.0
        for (f in freqs) {
            if (f >= fs * 0.45) continue
            val ideal = idealGainDb(settings, f, fs)
            val measured = measuredToneDb(settings, f, fs, 0.0005)
            // Deep-null points are dominated by numerical noise floor; report
            // the achieved attenuation separately instead of a dB error.
            if (ideal < -60.0) {
                if (measured < deepestMeasured) deepestMeasured = measured
                continue
            }
            val err = abs(measured - ideal)
            if (err > maxErr) {
                maxErr = err
                worstFreq = f
                worstMeasured = measured
                worstIdeal = ideal
            }
        }
        line("RESPONSE_ERROR $label max_abs_db=${fmt(maxErr)} worst_hz=${fmt(worstFreq)} measured_db=${fmt(worstMeasured)} ideal_db=${fmt(worstIdeal)} deepest_null_db=${fmt(deepestMeasured)}")
    }

    private fun thdPlusN(samples: FloatArray, fs: Int, freq: Double, channels: Int = 1): Double {
        // Analyze a window of exactly 1000 cycles (1.0 s at 1 kHz / 48 kHz).
        val from = (fs * 0.5).roundToInt()
        val cycles = 1000
        val period = fs / freq
        val n = (cycles * period).roundToInt()
        val end = minOf(samples.size / channels, from + n)
        val count = end - from
        var sSin = 0.0
        var sCos = 0.0
        var sSs = 0.0
        var sCc = 0.0
        var sSc = 0.0
        var sX = 0.0
        var sXs = 0.0
        var sXc = 0.0
        for (i in 0 until count) {
            val x = samples[(from + i) * channels].toDouble()
            val w = 2 * PI * freq * i / fs
            val s = sin(w)
            val c = cos(w)
            sSin += s; sCos += c; sSs += s * s; sCc += c * c; sSc += s * c
            sX += x; sXs += x * s; sXc += x * c
        }
        // Solve [sSs sSc; sSc sCc] [a b] = [sXs sXc]
        val det = sSs * sCc - sSc * sSc
        val a = (sXs * sCc - sXc * sSc) / det
        val b = (sSs * sXc - sSc * sXs) / det
        var fund = 0.0
        var resid = 0.0
        for (i in 0 until count) {
            val x = samples[(from + i) * channels].toDouble()
            val w = 2 * PI * freq * i / fs
            val fit = a * sin(w) + b * cos(w)
            val r = x - fit
            fund += fit * fit
            resid += r * r
        }
        return 10.0 * log10((resid / fund).coerceAtLeast(1e-30))
    }

    private fun runProcessor(
        settings: SoundIntelligenceSettings,
        format: AudioFormat,
        input: ShortArray?, // null = float input
        floatInput: FloatArray? = null,
        frames: Int,
        dither: Boolean = true,
    ): FloatArray {
        val processor = EqualizerAudioProcessor()
        processor.ditherEnabled = dither
        processor.updateSettings(settings)
        val outFormat = processor.configure(format)
        processor.flush()
        val channels = format.channelCount
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val buffer = ByteBuffer.allocateDirect(frames * channels * bytesPerSample).order(ByteOrder.nativeOrder())
        if (format.encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until frames * channels) buffer.putFloat(floatInput!![i])
        } else {
            for (i in 0 until frames * channels) buffer.putShort(input!![i])
        }
        buffer.flip()
        processor.queueInput(buffer)
        val out = processor.getOutput()
        val result = FloatArray(frames * channels)
        val copy = ByteBuffer.allocateDirect(out.remaining()).order(ByteOrder.nativeOrder())
        copy.put(out)
        copy.flip()
        for (i in result.indices) {
            result[i] = if (outFormat.encoding == C.ENCODING_PCM_FLOAT) copy.float else copy.short / 32768f
        }
        return result
    }

    private fun runProcessorRaw(
        settings: SoundIntelligenceSettings,
        format: AudioFormat,
        inputShorts: ShortArray,
        frames: Int,
    ): ShortArray {
        val processor = EqualizerAudioProcessor()
        processor.updateSettings(settings)
        processor.configure(format)
        processor.flush()
        val channels = format.channelCount
        val buffer = ByteBuffer.allocateDirect(frames * channels * 2).order(ByteOrder.nativeOrder())
        for (s in inputShorts) buffer.putShort(s)
        buffer.flip()
        processor.queueInput(buffer)
        val out = processor.getOutput()
        val result = ShortArray(out.remaining() / 2)
        for (i in result.indices) result[i] = out.short
        return result
    }

    private fun notchSteadyStateDb(amp: Double = 0.01, fs: Int = 48_000): Double {
        val settings = parametric(listOf(ParametricFilter(true, ParametricFilterType.NOTCH, 1000f, 0f, 10f)))
        val frames = fs * 2
        val out = renderDsp(settings, fs, 1, frames) { f, t -> floatArrayOf((amp * sin(2 * PI * 1000.0 * t)).toFloat()) }
        val from = fs
        val to = fs * 2 - fs / 10
        return 20.0 * log10(rms(out, from, to).coerceAtLeast(1e-12) / (amp / sqrt(2.0)))
    }

    /** Same RBJ notch stored and run in 32-bit float coefficients/state (the old DSP). */
    private fun floatNotchReferenceDb(amp: Double = 0.01, fs: Int = 48_000): Double {
        val w0 = 2 * PI * 1000.0 / fs
        val alpha = sin(w0) / (2.0 * 10.0)
        val a0 = 1 + alpha
        val b0 = (1.0 / a0).toFloat()
        val b1 = (-2 * cos(w0) / a0).toFloat()
        val b2 = (1.0 / a0).toFloat()
        val a1 = (-2 * cos(w0) / a0).toFloat()
        val a2 = ((1 - alpha) / a0).toFloat()
        var z1 = 0f
        var z2 = 0f
        val frames = fs * 2
        val out = FloatArray(frames)
        for (i in 0 until frames) {
            val x = (amp * sin(2 * PI * 1000.0 * i / fs)).toFloat()
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            out[i] = y
        }
        return 20.0 * log10(rms(out, fs, frames - fs / 10).coerceAtLeast(1e-12) / (amp / sqrt(2.0)))
    }

    @Test
    fun collectAllMetrics() {
        val stereo = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val mono16 = AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)
        val fs = 48_000

        // ---------------------------------------------------------------
        // 1. Frequency response error vs ideal double reference
        // ---------------------------------------------------------------
        frequencyResponseError(
            "graphic_bass_boost_preset",
            graphic(EqPreset.BASS_BOOST.bands!!, preset = EqPreset.BASS_BOOST, bassBoost = EqualizerSettings.DEFAULT_BASS_BOOST),
        )
        frequencyResponseError("graphic_all_plus6", graphic(List(10) { 6f }))
        frequencyResponseError("graphic_all_minus9", graphic(List(10) { -9f }))
        frequencyResponseError("graphic_bass_shelf_8db", graphic(bassBoost = 100f))
        frequencyResponseError(
            "parametric_default_curve",
            parametric(listOf(
                ParametricFilter(true, ParametricFilterType.PEAKING, 31f, 8f, 1.41f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 125f, -4f, 1.41f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 3f, 2f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 8000f, -6f, 3f),
                ParametricFilter(true, ParametricFilterType.HIGH_SHELF, 10_000f, 4f, 0.71f),
                ParametricFilter(true, ParametricFilterType.LOW_SHELF, 100f, 5f, 0.71f),
            )),
        )
        frequencyResponseError(
            "parametric_low_q10_stress",
            parametric(listOf(
                ParametricFilter(true, ParametricFilterType.PEAKING, 31f, 12f, 10f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 45f, -12f, 10f),
                ParametricFilter(true, ParametricFilterType.PEAKING, 15_000f, 12f, 10f),
                ParametricFilter(true, ParametricFilterType.NOTCH, 1000f, 0f, 10f),
            )),
        )

        line("NOTCH_DEPTH q10_1khz double_dsp_db=${fmt(notchSteadyStateDb())} float_coeff_reference_db=${fmt(floatNotchReferenceDb())}")

        // ---------------------------------------------------------------
        // 2. THD+N, 1 kHz sine at -3 dBFS
        // ---------------------------------------------------------------
        val amp3 = 10.0.pow(-3.0 / 20.0)
        fun floatSine(settings: SoundIntelligenceSettings, amplitude: Double, frames: Int): FloatArray =
            renderDsp(settings, fs, 1, frames) { f, t -> floatArrayOf((amplitude * sin(2 * PI * 1000.0 * t)).toFloat()) }

        val frames = fs * 2
        val flatOff = graphic(limiter = false)
        val boost6 = graphic(preampDb = 6f, limiter = false)
        val boost6Limiter = graphic(preampDb = 6f, limiter = true)
        val paramBoost = parametric(
            listOf(ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 6f, 1.41f)),
            userPreampDb = 0f,
            limiter = false,
        )
        val paramBoostWithPreamp = parametric(
            listOf(ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 6f, 1.41f)),
            userPreampDb = 6f,
            limiter = false,
        )
        line("THDN float_flat_limiter_off=${fmt(thdPlusN(floatSine(flatOff, amp3, frames), fs, 1000.0))} dB")
        line("THDN float_graphic_preamp_plus6_limiter_off=${fmt(thdPlusN(floatSine(boost6, amp3, frames), fs, 1000.0))} dB (out peak=${fmt(rms(floatSine(boost6, amp3, frames), 24000, 96000) * sqrt(2.0))})")
        line("THDN float_graphic_preamp_plus6_limiter_on=${fmt(thdPlusN(floatSine(boost6Limiter, amp3, frames), fs, 1000.0))} dB")
        line("THDN float_parametric_peak_plus6_limiter_off=${fmt(thdPlusN(floatSine(paramBoost, amp3, frames), fs, 1000.0))} dB")
        line("THDN float_parametric_peak_plus6_userpreamp_plus6=${fmt(thdPlusN(floatSine(paramBoostWithPreamp, amp3, frames), fs, 1000.0))} dB")

        // PCM16 path through the real Media3 processor
        val pcmFrames = fs * 2
        val pcmFlat = ShortArray(pcmFrames) { i -> (amp3 * 32767.0 * sin(2 * PI * 1000.0 * i / fs)).roundToInt().toShort() }
        val flatOut = runProcessor(flatOff, mono16, pcmFlat, null, pcmFrames)
        val boostOut = runProcessor(boost6, mono16, pcmFlat, null, pcmFrames)
        val boostLimOut = runProcessor(boost6Limiter, mono16, pcmFlat, null, pcmFrames)
        line("THDN pcm16_flat_limiter_off=${fmt(thdPlusN(flatOut, fs, 1000.0))} dB")
        line("THDN pcm16_graphic_preamp_plus6_limiter_off=${fmt(thdPlusN(boostOut, fs, 1000.0))} dB out_peak=${fmt(abs(boostOut.maxOf { abs(it) }).toDouble())}")
        line("THDN pcm16_graphic_preamp_plus6_limiter_on=${fmt(thdPlusN(boostLimOut, fs, 1000.0))} dB out_peak=${fmt(abs(boostLimOut.maxOf { abs(it) }).toDouble())}")

        // ---------------------------------------------------------------
        // 3. Noise floor with silence input
        // ---------------------------------------------------------------
        val silence = ShortArray(fs) { 0 }
        val flatOutSilence = runProcessor(flatOff, mono16, silence, null, fs)
        val flatOutSilenceLim = runProcessor(graphic(limiter = true), mono16, silence, null, fs)
        val activeDither = runProcessor(graphic(preampDb = 0.5f, limiter = false), mono16, silence, null, fs, dither = true)
        val activeNoDither = runProcessor(graphic(preampDb = 0.5f, limiter = false), mono16, silence, null, fs, dither = false)
        line("NOISE pcm16_flat_silence_limiter_off_rms=${fmt(rms(flatOutSilence, 4800, 40000))} peak=${fmt(abs(flatOutSilence.maxOf { abs(it) }).toDouble())}")
        line("NOISE pcm16_flat_silence_limiter_on_rms=${fmt(rms(flatOutSilenceLim, 4800, 40000))} peak=${fmt(abs(flatOutSilenceLim.maxOf { abs(it) }).toDouble())}")
        line("NOISE pcm16_active_silence_dither_on_rms=${fmt(rms(activeDither, 4800, 40000) * 32768.0)} LSB (${fmt(20 * log10(rms(activeDither, 4800, 40000).coerceAtLeast(1e-12)))} dBFS)")
        line("NOISE pcm16_active_silence_dither_off_rms=${fmt(rms(activeNoDither, 4800, 40000) * 32768.0)} LSB")
        val floatSilence = renderDsp(flatOff, fs, 1, 4800) { _, _ -> floatArrayOf(0f) }
        line("NOISE float_flat_silence_peak=${fmt(abs(floatSilence.maxOf { abs(it) }).toDouble())}")

        // ---------------------------------------------------------------
        // 4. Bit-exact bypass null test (PCM16, 16-bit samples + float)
        // ---------------------------------------------------------------
        val rng = java.util.Random(12345)
        val testFrames = 4800
        val pcmSignal = ShortArray(testFrames) { rng.nextInt(65536).toShort() }
        fun nullTest(label: String, settings: SoundIntelligenceSettings) {
            val out = runProcessorRaw(settings, mono16, pcmSignal, testFrames)
            var mismatches = 0
            var maxDiff = 0
            var first = -1
            for (i in pcmSignal.indices) {
                val d = kotlin.math.abs(out[i].toInt() - pcmSignal[i].toInt())
                if (d != 0) {
                    mismatches++
                    if (first < 0) first = i
                    if (d > maxDiff) maxDiff = d
                }
            }
            line("BYPASS_NULL $label mismatches=$mismatches/$testFrames max_diff_lsb=$maxDiff first_mismatch=$first")
        }
        nullTest("pcm16_disabled_limiter_off", graphic(enabled = false, limiter = false))
        nullTest("pcm16_flat_enabled_limiter_off", graphic(limiter = false))
        nullTest("pcm16_disabled_limiter_on", graphic(enabled = false, limiter = true))
        nullTest("pcm16_flat_enabled_limiter_on", graphic(limiter = true))
        nullTest(
            "pcm16_master_off_limiter_on_heavy",
            graphic(enabled = false, limiter = true, bands = List(10) { 12f }, preampDb = 12f, bassBoost = 100f),
        )
        // Float bypass path
        val floatInput = FloatArray(testFrames) { (rng.nextFloat() * 2f - 1f) }
        fun floatNull(label: String, settings: SoundIntelligenceSettings) {
            val out = runProcessor(settings, AudioFormat(fs, 1, C.ENCODING_PCM_FLOAT), null, floatInput, testFrames)
            var mismatch = 0
            var first = -1
            for (i in floatInput.indices) {
                if (out[i] != floatInput[i]) {
                    mismatch++
                    if (first < 0) first = i
                }
            }
            line("BYPASS_NULL $label mismatches=$mismatch/$testFrames first_mismatch=$first")
        }
        floatNull("float_disabled_limiter_off", graphic(enabled = false, limiter = false))
        floatNull("float_disabled_limiter_on_heavy", graphic(enabled = false, limiter = true, bands = List(10) { 12f }, preampDb = 12f, bassBoost = 100f))

        // ---------------------------------------------------------------
        // 5. Presets: peak, RMS, clipping at -3 dBFS and full scale
        // ---------------------------------------------------------------
        val freqs = EqualizerSettings.BAND_FREQUENCIES
        fun multisine(peakTarget: Double, frames: Int): FloatArray {
            val raw = DoubleArray(frames)
            // Pink-ish multi-sine covering all ten bands + inter-band tones.
            val tones = listOf(31.0, 47.0, 62.0, 94.0, 125.0, 187.0, 250.0, 375.0, 500.0, 750.0, 1000.0, 1500.0,
                2000.0, 3000.0, 4000.0, 6000.0, 8000.0, 12_000.0, 16_000.0)
            for ((idx, f) in tones.withIndex()) {
                val amp = 1.0 / (1.0 + idx * 0.15)
                val phase = idx * 1.37
                for (i in 0 until frames) raw[i] += amp * sin(2 * PI * f * i / fs + phase)
            }
            val peak = raw.maxOf { abs(it) }
            val scale = peakTarget / peak
            return FloatArray(frames) { (raw[it] * scale).toFloat() }
        }
        for (targetDbName in listOf("-3dBFS" to 10.0.pow(-3.0 / 20.0), "0dBFS" to 1.0)) {
            val (name, target) = targetDbName
            val framesP = fs
            val signal = multisine(target, framesP)
            val flatPeak = signal.maxOf { abs(it) }.toDouble()
            val flatOut = renderDsp(flatOff, fs, 1, framesP) { f, _ -> floatArrayOf(signal[f]) }
            val flatRms = rms(flatOut, 4800, 40000)
            line("PRESET_SIGNAL $name input_peak=${fmt(20 * log10(flatPeak))} dBFS flat_rms=${fmt(20 * log10(flatRms))} dBFS")
            val presets = listOf(
                "Warm Studio" to EqPreset.WARM_STUDIO,
                "Bass Boost" to EqPreset.BASS_BOOST,
                "Vocal" to EqPreset.VOCAL,
                "Acoustic" to EqPreset.ACOUSTIC,
                "Rock" to EqPreset.ROCK,
                "Electronic" to EqPreset.ELECTRONIC,
                "Jazz" to EqPreset.JAZZ,
                "Classical" to EqPreset.CLASSICAL,
                "Late Night" to EqPreset.LATE_NIGHT,
            )
            for ((pname, preset) in presets) {
                // Mirror a real user selection at 35 % bass boost for the trim path.
                val offSettings = graphic(
                    bands = preset.bands!!,
                    preset = preset,
                    bassBoost = 35f,
                    limiter = false,
                )
                val offOut = renderDsp(offSettings, fs, 1, framesP) { f, _ -> floatArrayOf(signal[f]) }
                val offPeak = offOut.maxOf { abs(it) }.toDouble()
                val settledPeak = offOut.copyOfRange(4800, framesP).maxOf { abs(it) }.toDouble()
                val offRms = rms(offOut, 4800, 40000)
                val clipCount = offOut.count { abs(it) > 1.0f }
                val trim = EqualizerDsp.presetTrimDb(offSettings.graphic, fs)
                val onOut = renderDsp(
                    graphic(bands = preset.bands!!, preset = preset, bassBoost = 35f, limiter = true),
                    fs, 1, framesP,
                ) { f, _ -> floatArrayOf(signal[f]) }
                val onPeak = onOut.maxOf { abs(it) }.toDouble()
                val onRms = rms(onOut, 4800, 40000)
                val onClip = onOut.count { abs(it) > 1.0f }
                line(
                    "PRESET $name $pname trim_db=${fmt(trim.toDouble())} limiter_off_peak=${fmt(20 * log10(offPeak))}dBFS " +
                        "limiter_off_settled_peak=${fmt(20 * log10(settledPeak))}dBFS limiter_off_clip_samples=$clipCount " +
                        "rms_delta_vs_flat=${fmt(20 * log10(offRms / flatRms))}dB " +
                        "limiter_on_peak=${fmt(20 * log10(onPeak))}dBFS limiter_on_clip_samples=$onClip " +
                        "limiter_on_rms_delta_vs_flat=${fmt(20 * log10(onRms / flatRms))}dB",
                )
            }
        }

        // ---------------------------------------------------------------
        // 6. Preamp application / gain staging (Phase 2 baseline)
        // ---------------------------------------------------------------
        val preamp3 = measuredToneDb(graphic(preampDb = 6f), 1000.0, fs, 0.01)
        line("PREAMP graphic_plus6_measured_gain_db=${fmt(preamp3)} (expected +6.000)")
        val userParam = measuredToneDb(parametric(emptyList(), userPreampDb = 12f), 1000.0, fs, 0.001)
        line("PREAMP parametric_user_plus12_measured_gain_db=${fmt(userParam)} (expected 0.000: +12 user and -12 safety headroom)")
        val importedParam = measuredToneDb(parametric(emptyList(), profilePreampDb = -6f, userPreampDb = 0f), 1000.0, fs, 0.001)
        line("PREAMP parametric_imported_minus6_measured_gain_db=${fmt(importedParam)} (expected -6.000, applied once)")
        val importedPlusUser = measuredToneDb(parametric(emptyList(), profilePreampDb = -6f, userPreampDb = 12f), 1000.0, fs, 0.001)
        line("PREAMP parametric_imported_minus6_user_plus12_measured_gain_db=${fmt(importedPlusUser)} (expected 0.000: total 6 dB less 6 dB safety headroom)")

        // A/B compare loudness match: processed vs unprocessed dry at matched gain.
        val abSignal = multisine(10.0.pow(-6.0 / 20.0), fs)
        val abFrames = fs
        val abProcessed = graphic(bands = List(10) { 6f }, limiter = false)
        val abDry = abProcessed.withAbBypass(true)
        val procOut = renderDsp(abProcessed, fs, 1, abFrames) { f, _ -> floatArrayOf(abSignal[f]) }
        val dryOut = renderDsp(abDry, fs, 1, abFrames) { f, _ -> floatArrayOf(abSignal[f]) }
        val procRms = rms(procOut, 4800, 40000)
        val dryRms = rms(dryOut, 4800, 40000)
        line("AB_MATCH processed_rms_db=${fmt(20 * log10(procRms))} unprocessed_matched_rms_db=${fmt(20 * log10(dryRms))} delta_db=${fmt(20 * log10(dryRms / procRms))} (matched gain dB=${fmt(EqualizerDsp.abMatchGainDb(abProcessed, fs).toDouble())})")
        // Soundstage width 0 must be a true no-op (right channel stays silent for left-only input).
        val leftOnly = renderDsp(
            SoundIntelligenceSettings(
                activeMode = EqMode.GRAPHIC,
                enabled = true,
                graphic = EqualizerSettings(enabled = true, soundstageWidth = 0f),
            ),
            fs, 2, 4800,
        ) { f, t -> floatArrayOf((0.2 * sin(2 * PI * 1000.0 * t)).toFloat(), 0f) }
        var rightEnergy = 0.0
        for (f in 1200 until 4800) rightEnergy += leftOnly[f * 2 + 1].toDouble() * leftOnly[f * 2 + 1]
        line("WIDTH_NEUTRAL width_0_right_channel_rms=${fmt(sqrt(rightEnergy / 3600.0))} (expected 0.000)")

        val outDir = File("build")
        outDir.mkdirs()
        File(outDir, "audio-quality-metrics.txt").writeText(report.toString())
        assertTrue(report.isNotEmpty())
    }
}
