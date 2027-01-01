package com.techpalle.rythm

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.playback.EqualizerAudioProcessor
import com.techpalle.rythm.playback.EqualizerDsp
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the real [EqualizerAudioProcessor] (Media3 BaseAudioProcessor) on the
 * JVM so the PCM 16-bit and float conversion paths, buffer handling, sample
 * rates and flush behaviour are verified without a device.
 */
class EqualizerAudioProcessorTest {

    private fun flat(limiter: Boolean = false): EqualizerSettings =
        EqualizerSettings(enabled = true, bassBoost = 0f, limiterEnabled = limiter)

    private fun configure(
        settings: EqualizerSettings,
        format: AudioFormat,
    ): EqualizerAudioProcessor {
        val processor = EqualizerAudioProcessor()
        processor.updateSettings(settings)
        processor.configure(format)
        // Media3 flushes a processor after configure; the flush publishes the
        // configured audio format to queueInput.
        processor.flush()
        return processor
    }

    private fun encode(
        format: AudioFormat,
        frames: Int,
        signal: (frame: Int, channel: Int) -> Float,
    ): ByteBuffer {
        val channels = format.channelCount
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val buffer = ByteBuffer
            .allocateDirect(frames * channels * bytesPerSample)
            .order(ByteOrder.nativeOrder())
        for (frame in 0 until frames) {
            for (channel in 0 until channels) {
                val value = signal(frame, channel)
                if (format.encoding == C.ENCODING_PCM_FLOAT) {
                    buffer.putFloat(value)
                } else {
                    buffer.putShort(
                        (value.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort(),
                    )
                }
            }
        }
        buffer.flip()
        return buffer
    }

    private fun decode(format: AudioFormat, byteCount: Int, source: ByteBuffer): FloatArray {
        val bytesPerSample = if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val copy = ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
        while (source.hasRemaining()) copy.put(source)
        copy.flip()
        val samples = FloatArray(byteCount / bytesPerSample)
        for (i in samples.indices) {
            samples[i] = if (format.encoding == C.ENCODING_PCM_FLOAT) {
                copy.float
            } else {
                copy.short / 32768f
            }
        }
        return samples
    }

    private fun run(
        processor: EqualizerAudioProcessor,
        format: AudioFormat,
        frames: Int,
        signal: (frame: Int, channel: Int) -> Float,
    ): FloatArray {
        val input = encode(format, frames, signal)
        processor.queueInput(input)
        val output = processor.getOutput()
        val expectedBytes = frames * format.channelCount *
            if (format.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        assertEquals(expectedBytes, output.remaining())
        return decode(format, expectedBytes, output)
    }

    private fun sine(frequency: Double, amplitude: Double, frame: Int, sampleRate: Int): Float =
        (amplitude * sin(2.0 * PI * frequency * frame / sampleRate)).toFloat()

    private fun rms(samples: FloatArray, channels: Int, channel: Int, fromFrame: Int, toFrame: Int): Double {
        var sum = 0.0
        for (frame in fromFrame until toFrame) {
            val v = samples[frame * channels + channel].toDouble()
            sum += v * v
        }
        return sqrt(sum / (toFrame - fromFrame))
    }

    private fun peak(samples: FloatArray, channels: Int = 1): Double {
        var peak = 0.0
        for (i in 0 until samples.size / channels) {
            for (c in 0 until channels) {
                peak = max(peak, abs(samples[i * channels + c].toDouble()))
            }
        }
        return peak
    }

    @Test
    fun `pcm16 mono 48000 keeps flat level through conversion`() {
        val format = AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)
        val processor = configure(flat(), format)
        val frames = 48_000
        val out = run(processor, format, frames) { f, _ ->
            sine(1_000.0, 0.5, f, 48_000)
        }
        val level = rms(out, 1, 0, 12_000, 44_000)
        assertEquals(0.5 / sqrt(2.0), level, 0.002)
        assertEquals(0.5, peak(out), 0.003)
        assertTrue(out.all { it.isFinite() })
    }

    @Test
    fun `float stereo 48000 keeps channels separate and levels intact`() {
        val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val processor = configure(flat(), format)
        val frames = 48_000
        val out = run(processor, format, frames) { f, ch ->
            if (ch == 0) sine(440.0, 0.3, f, 48_000) else sine(660.0, 0.2, f, 48_000)
        }
        assertEquals(0.3 / sqrt(2.0), rms(out, 2, 0, 12_000, 44_000), 0.002)
        assertEquals(0.2 / sqrt(2.0), rms(out, 2, 1, 12_000, 44_000), 0.002)
        assertTrue(out.all { it.isFinite() })
    }

    @Test
    fun `float mono 96000 applies the 16k band boost`() {
        val format = AudioFormat(96_000, 1, C.ENCODING_PCM_FLOAT)
        val settings = flat().withBand(9, 6f)
        val processor = configure(settings, format)
        val frames = 96_000
        val out = run(processor, format, frames) { f, _ ->
            sine(16_000.0, 0.2, f, 96_000)
        }
        val level = rms(out, 1, 0, 48_000, 92_000)
        val gainDb = 20.0 * kotlin.math.log10(level / (0.2 / sqrt(2.0)))
        assertEquals(6.0, gainDb, 1.0)
    }

    @Test
    fun `pcm16 limiter clamps a boosted full scale signal without wrapping`() {
        val format = AudioFormat(44_100, 1, C.ENCODING_PCM_16BIT)
        val settings = flat(limiter = true).withPreampDb(6f)
        val processor = configure(settings, format)
        val frames = 44_100
        val out = run(processor, format, frames) { f, _ ->
            sine(1_000.0, 0.92, f, 44_100)
        }
        val outPeak = peak(out)
        // 44.1 kHz gets the rate-aware resampler margin (-1.0 - 1.5 dBFS).
        val ceiling441 = Math.pow(10.0, (EqualizerDsp.LIMITER_CEILING_DB - EqualizerDsp.RESAMPLED_CEILING_MARGIN_DB) / 20.0)
        assertTrue("limiter peak $outPeak above ceiling $ceiling441", outPeak <= ceiling441 + 0.003)
        assertTrue("limiter did not engage: $outPeak", outPeak > ceiling441 - 0.02)
        assertTrue(out.all { it.isFinite() })
    }

    @Test
    fun `flush clears limiter and filter state between streams`() {
        val format = AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT)
        val hot = flat(limiter = true).withPreampDb(6f)
        val processor = configure(hot, format)
        val frames = 24_000
        val first = run(processor, format, frames) { f, _ -> sine(1_000.0, 0.9, f, 48_000) }
        assertTrue(first.all { it.isFinite() })
        processor.flush()
        // After a flush the limiter envelope and filter memory are reset, so a
        // quiet flat signal comes out at unity level again.
        val quiet = flat(limiter = true)
        processor.updateSettings(quiet)
        val second = run(processor, format, frames) { f, _ ->
            sine(1_000.0, 0.05, f, 48_000)
        }
        val level = rms(second, 1, 0, 12_000, 22_000)
        assertEquals(0.05 / sqrt(2.0), level, 0.002)
    }

    @Test
    fun `master switch off with limiter on is a bit exact bypass in pcm16 and float`() {
        // PCM16: no limiter, no gain change, no dither - exact input bytes back.
        val pcm = AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        val heavy = flat(limiter = true).copy(
            enabled = false,
            bands = List(10) { 12f },
            bassBoost = 100f,
            soundstageWidth = 100f,
            preampDb = 12f,
        )
        val processor16 = configure(heavy, pcm)
        val frames = 1_000
        val input16 = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (f in 0 until frames) {
            input16.putShort(((f * 19) % 30000 - 15000).toShort())
            input16.putShort(((f * 31) % 30000 - 15000).toShort())
        }
        input16.flip()
        val expected = ByteArray(input16.remaining())
        input16.duplicate().get(expected)
        processor16.queueInput(input16)
        val out = processor16.getOutput()
        val actual = ByteArray(out.remaining())
        out.get(actual)
        assertTrue("PCM16 master-off bypass bytes must be identical", expected.contentEquals(actual))

        // Float: bit-exact passthrough, including values above 1.0.
        val flt = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val processorFloat = configure(heavy, flt)
        val inputF = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
        for (f in 0 until frames) {
            inputF.putFloat(1.5f)
            inputF.putFloat(-1.5f)
        }
        inputF.flip()
        processorFloat.queueInput(inputF)
        val outF = processorFloat.getOutput()
        val copy = ByteBuffer.allocateDirect(outF.remaining()).order(ByteOrder.nativeOrder())
        while (outF.hasRemaining()) copy.put(outF)
        copy.flip()
        repeat(frames) {
            assertEquals(1.5f, copy.float, 0f)
            assertEquals(-1.5f, copy.float, 0f)
        }
    }

    @Test
    fun `always-on limiter protects hot float input while master eq is off`() {
        val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val frames = 512
        fun run(settings: SoundIntelligenceSettings): FloatArray {
            val processor = EqualizerAudioProcessor()
            processor.updateSettings(settings)
            processor.configure(format)
            processor.flush()
            processor.queueInput(encode(format, frames) { _, ch -> if (ch == 0) 1.4f else -1.4f })
            val out = processor.getOutput()
            return decode(format, out.remaining(), out)
        }
        val off = SoundIntelligenceSettings(
            enabled = false,
            graphic = flat(limiter = true),
        )
        val bypass = run(off)
        assertTrue("raw bypass must pass 1.4 through, got ${bypass.maxOf { abs(it) }}", bypass.maxOf { abs(it) } > 1.39f)
        val limited = run(off.copy(alwaysOnLimiter = true))
        val limitedPeak = limited.maxOf { abs(it) }
        assertTrue(
            "always-on limiter must hold the ceiling, got $limitedPeak",
            limitedPeak <= EqualizerDsp.LIMITER_CEILING + 0.01f,
        )
        assertTrue("always-on limiter did not engage: $limitedPeak", limitedPeak > 0.5f)
    }

    @Test
    fun `unsupported channel count and encoding are rejected as unhandled`() {
        val nineChannels = AudioFormat(48_000, 9, C.ENCODING_PCM_16BIT)
        assertThrows(AudioProcessor.UnhandledAudioFormatException::class.java) {
            EqualizerAudioProcessor().configure(nineChannels)
        }
        val eightBit = AudioFormat(48_000, 2, C.ENCODING_PCM_8BIT)
        assertThrows(AudioProcessor.UnhandledAudioFormatException::class.java) {
            EqualizerAudioProcessor().configure(eightBit)
        }
    }

    @Test
    fun `incomplete trailing frame is dropped so the pipeline cannot stall`() {
        val format = AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)
        val processor = configure(flat(), format)
        val buffer = ByteBuffer.allocateDirect(3).order(ByteOrder.nativeOrder())
        buffer.putShort(1000)
        buffer.put(0)
        buffer.flip()
        processor.queueInput(buffer)
        assertTrue("processor did not consume the input", !buffer.hasRemaining())
        val output = processor.getOutput()
        assertEquals(2, output.remaining())
    }
}
