package com.techpalle.rythm

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.playback.EqualizerAudioProcessor
import com.techpalle.rythm.playback.FadeSchedule
import com.techpalle.rythm.playback.GainAutomationAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3 chain contract: bit-exact bypass (PCM16 and float), float output
 * from the crossfade gain stage with no integer truncation, and TPDF dither at
 * the single final 16-bit quantiser step.
 */
class BypassDitherChainTest {

    private fun activePcm16(preampDb: Float = 0.5f, limiter: Boolean = false): EqualizerSettings =
        EqualizerSettings(
            enabled = true,
            bands = EqualizerSettings.DEFAULT_BANDS,
            preset = com.techpalle.rythm.domain.EqPreset.FLAT,
            bassBoost = 0f,
            soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
            preampDb = preampDb,
            limiterEnabled = limiter,
        )

    private fun pcm16Processor(
        settings: EqualizerSettings,
        sampleRate: Int = 48_000,
        channels: Int = 1,
    ): EqualizerAudioProcessor {
        val p = EqualizerAudioProcessor()
        p.updateSettings(settings)
        p.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
        p.flush()
        return p
    }

    private fun queueShorts(p: EqualizerAudioProcessor, shorts: ShortArray): ShortArray {
        val buffer = ByteBuffer.allocateDirect(shorts.size * 2).order(ByteOrder.nativeOrder())
        for (s in shorts) buffer.putShort(s)
        buffer.flip()
        p.queueInput(buffer)
        val out = p.getOutput()
        val result = ShortArray(out.remaining() / 2)
        for (i in result.indices) result[i] = out.short
        return result
    }

    @Test
    fun `flat and disabled equalizer with limiter off bypass PCM16 bit-exact without latency`() {
        val rng = java.util.Random(4242)
        val frames = 4800
        val input = ShortArray(frames) { rng.nextInt(65536).toShort() }
        val flat = EqualizerSettings(
            enabled = true,
            bands = EqualizerSettings.DEFAULT_BANDS,
            preset = com.techpalle.rythm.domain.EqPreset.FLAT,
            bassBoost = 0f,
            soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
            preampDb = 0f,
            limiterEnabled = false,
        )
        for ((label, settings) in listOf(
            "disabled" to flat.copy(enabled = false),
            "flat" to flat,
        )) {
            val p = pcm16Processor(settings)
            assertTrue("$label should be raw bypass", p.isRawBypassing())
            val out = queueShorts(p, input)
            assertEquals("$label output length", frames, out.size)
            for (i in 0 until frames) {
                assertEquals("$label sample $i", input[i], out[i])
            }
        }
    }

    @Test
    fun `real gain plus equalizer chain bypass is bit-exact PCM16 with no latency`() {
        val settings = EqualizerSettings(
            enabled = false,
            bands = EqualizerSettings.DEFAULT_BANDS,
            preset = com.techpalle.rythm.domain.EqPreset.FLAT,
            bassBoost = 0f,
            soundstageWidth = EqualizerSettings.NEUTRAL_SOUNDSTAGE_WIDTH,
            preampDb = 0f,
            limiterEnabled = false,
        )
        val rng = java.util.Random(99)
        val frames = 4096
        val input = ShortArray(frames * 2) { rng.nextInt(65536).toShort() }
        val gain = GainAutomationAudioProcessor()
        val gainOutFormat = gain.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_FLOAT, gainOutFormat.encoding)
        gain.flush()
        val eq = EqualizerAudioProcessor(forcePcm16Output = true)
        eq.updateSettings(settings)
        val eqOutFormat = eq.configure(gainOutFormat)
        assertEquals(C.ENCODING_PCM_16BIT, eqOutFormat.encoding)
        eq.flush()
        assertTrue(eq.isRawBypassing())
        val buffer = ByteBuffer.allocateDirect(input.size * 2).order(ByteOrder.nativeOrder())
        for (s in input) buffer.putShort(s)
        buffer.flip()
        gain.queueInput(buffer)
        eq.queueInput(gain.getOutput())
        val out = eq.getOutput()
        val result = ShortArray(out.remaining() / 2) { out.short }
        assertEquals(input.size, result.size)
        for (i in input.indices) {
            assertEquals("chain sample $i", input[i], result[i])
        }
    }

    @Test
    fun `neutral flat EQ with limiter on is not raw bypass because the limiter is active`() {
        val settings = activePcm16(preampDb = 0f, limiter = true)
        val p = pcm16Processor(settings)
        assertFalse(p.isRawBypassing())
    }

    @Test
    fun `EQ off bypasses the limiter unless always-on limiter is enabled`() {
        val rng = java.util.Random(7)
        val input = ShortArray(4800) { rng.nextInt(65536).toShort() }
        val off = com.techpalle.rythm.domain.SoundIntelligenceSettings(
            enabled = false,
            graphic = EqualizerSettings(bassBoost = 0f, limiterEnabled = true),
            alwaysOnLimiter = false,
        )
        val p1 = EqualizerAudioProcessor()
        p1.updateSettings(off)
        p1.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        p1.flush()
        assertTrue("EQ off + limiter switch on must still raw-bypass by default", p1.isRawBypassing())
        val out1 = queueShorts(p1, input)
        for (i in input.indices) assertEquals("bypass sample $i", input[i], out1[i])

        val alwaysOn = off.copy(alwaysOnLimiter = true)
        val p2 = EqualizerAudioProcessor()
        p2.updateSettings(alwaysOn)
        p2.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        p2.flush()
        assertFalse("always-on limiter must keep the DSP active with EQ off", p2.isRawBypassing())
    }

    @Test
    fun `silence through active PCM16 path has TPDF dither floor and is exact zero with dither off`() {
        val frames = 48_000
        val silence = ShortArray(frames)
        val withDither = pcm16Processor(activePcm16()).let { p ->
            p.ditherEnabled = true
            queueShorts(p, silence)
        }
        val withoutDither = pcm16Processor(activePcm16()).let { p ->
            p.ditherEnabled = false
            queueShorts(p, silence)
        }
        assertTrue("dither must produce a noise floor", withDither.any { it.toInt() != 0 })
        var sum = 0.0
        for (i in 1000 until frames - 1000) {
            val v = withDither[i].toDouble()
            sum += v * v
        }
        val rmsLsb = sqrt(sum / (frames - 2000))
        // TPDF dither has sqrt(1/6)=0.408 LSB RMS before rounding; the rounded
        // 16-bit idle channel has ~0.5 LSB RMS (-96.3 dBFS).
        assertEquals(0.5, rmsLsb, 0.04)
        assertTrue("dither samples stay tiny", withDither.maxOf { abs(it.toInt()) } <= 2)
        assertTrue("dither off must be digital silence", withoutDither.all { it.toInt() == 0 })
    }

    @Test
    fun `crossfade gain stage outputs float without integer truncation`() {
        val format = AudioFormat(1000, 1, C.ENCODING_PCM_16BIT)
        val p = GainAutomationAudioProcessor()
        p.configure(format)
        p.flush()
        // Unity: exact PCM16 -> float conversion.
        p.setSchedule(FadeSchedule.UNITY)
        val input = shortArrayOf(0, 1, -1, 32767, -32768, 12345)
        val buf = ByteBuffer.allocateDirect(input.size * 2).order(ByteOrder.nativeOrder())
        for (s in input) buf.putShort(s)
        buf.flip()
        p.queueInput(buf)
        val out = p.getOutput()
        val floats = FloatArray(input.size) { out.float }
        for (i in input.indices) {
            assertEquals("unity sample $i", input[i] / 32768f, floats[i], 0f)
        }

        // Fractional fade: a 1-LSB sample must remain a fractional float, not truncate to 0.
        val fade = GainAutomationAudioProcessor()
        fade.configure(format)
        fade.flush()
        fade.setSchedule(FadeSchedule.fadeOut(startPositionUs = 0L, durationUs = 2000L))
        val tiny = shortArrayOf(1, 1, 1)
        val buf2 = ByteBuffer.allocateDirect(tiny.size * 2).order(ByteOrder.nativeOrder())
        for (s in tiny) buf2.putShort(s)
        buf2.flip()
        fade.queueInput(buf2)
        val out2 = fade.getOutput()
        val f2 = FloatArray(tiny.size) { out2.float }
        assertTrue("first fade sample should be near unity", f2[0] > 0.9f / 32768f)
        val expectedMid = 1 / 32768f * FadeSchedule.fadeOut(0L, 2000L).gainAtPositionUs(1000L)
        assertEquals("mid-fade sample 1 uses float gain", expectedMid, f2[1], 1e-9f)
        assertTrue("old integer path would have truncated to zero", f2[1] > 0f)

        // Mute is exact float zero.
        val mute = GainAutomationAudioProcessor()
        mute.configure(format)
        mute.flush()
        mute.setSchedule(FadeSchedule(mode = FadeSchedule.Mode.MUTE))
        val buf3 = ByteBuffer.allocateDirect(tiny.size * 2).order(ByteOrder.nativeOrder())
        for (s in tiny) buf3.putShort(s)
        buf3.flip()
        mute.queueInput(buf3)
        val out3 = mute.getOutput()
        repeat(tiny.size) { assertEquals(0f, out3.float, 0f) }
    }
}
