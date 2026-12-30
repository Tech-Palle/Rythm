package com.techpalle.rythm.playback

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Media3 audio processor that runs [EqualizerDsp] inside each deck's
 * DefaultAudioSink pipeline (after the crossfade GainAutomationAudioProcessor,
 * before Sonic/silence handling and the master volume).
 *
 * It is created once per deck and never rebuilt. Settings arrive through
 * [updateSettings] (main thread) and are read on the audio thread at control
 * block boundaries, where all parameter changes are smoothed. No allocation
 * happens per audio frame; only small reusable scratch arrays are used.
 */
@UnstableApi
class EqualizerAudioProcessor : BaseAudioProcessor() {

    private val dsp = EqualizerDsp()
    private var scratch = FloatArray(CHUNK_FRAMES * 2)
    private var configured = false
    private var lastSampleRate = 0
    private var lastChannels = 0
    private var basePositionUs = 0L
    private var framesRead = 0L

    /** TPDF dither at the final 16-bit quantiser (on for processed audio). */
    @Volatile
    var ditherEnabled: Boolean = true

    @Volatile
    private var wantsBypass = true

    @Volatile
    private var bypassAtFlush = true

    private var rngState = 0x9E3779B9.toInt()

    /** Replaces graphic settings, keeping the current parametric state. */
    fun updateSettings(settings: EqualizerSettings) {
        setTarget(SoundIntelligenceSettings(enabled = settings.enabled, graphic = settings))
    }

    /** Replaces the complete dual-mode sound intelligence settings. */
    fun updateSettings(settings: SoundIntelligenceSettings) {
        setTarget(settings)
    }

    private fun setTarget(settings: SoundIntelligenceSettings) {
        val normalized = settings.normalized()
        wantsBypass = isBypassTarget(normalized)
        dsp.setTarget(normalized)
        AudioPipelineDiagnostics.onProcessorActivity(
            active = !wantsBypass,
            detail = "mode=${normalized.activeMode} enabled=${normalized.enabled} " +
                "neutral=${normalized.isNeutral()} limiter=${normalized.graphic.limiterEnabled}",
        )
    }

    private fun isBypassTarget(settings: SoundIntelligenceSettings): Boolean =
        (!settings.enabled || settings.abBypass || settings.isNeutral()) &&
            !settings.graphic.limiterEnabled

    /** True while the processor is copying raw input samples without any DSP. */
    internal fun isRawBypassing(): Boolean = bypassAtFlush && wantsBypass

    /** Arms crossfade-aware limiter ceiling allocation for this deck. */
    fun setCrossfadeFade(role: EqualizerDsp.FadeRole, startPositionUs: Long, durationUs: Long) {
        dsp.setCrossfadeFade(
            EqualizerDsp.CrossfadeFade(
                role = role,
                startPositionUs = startPositionUs.coerceAtLeast(0L),
                durationUs = durationUs.coerceAtLeast(0L),
            ),
        )
    }

    /** Returns this deck to the full single-deck limiter ceiling. */
    fun clearCrossfadeFade() {
        dsp.clearCrossfadeFade()
    }

    override fun onConfigure(inputFormat: AudioFormat): AudioFormat {
        val encoding = inputFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(
                "EqualizerAudioProcessor requires 16-bit or float PCM",
                inputFormat,
            )
        }
        if (inputFormat.channelCount !in 1..EqualizerDsp.MAX_CHANNELS) {
            throw AudioProcessor.UnhandledAudioFormatException(
                "EqualizerAudioProcessor supports 1..${EqualizerDsp.MAX_CHANNELS} channels",
                inputFormat,
            )
        }
        val channels = inputFormat.channelCount
        val needScratch = CHUNK_FRAMES * channels
        if (scratch.size < needScratch) scratch = FloatArray(needScratch)
        if (!configured || lastSampleRate != inputFormat.sampleRate || lastChannels != channels) {
            dsp.configure(inputFormat.sampleRate, channels)
            configured = true
            lastSampleRate = inputFormat.sampleRate
            lastChannels = channels
            Log.d(
                TAG,
                "configured sampleRate=${inputFormat.sampleRate} channels=$channels encoding=${inputFormat.encoding}",
            )
            AudioPipelineDiagnostics.onProcessorConfigured(
                "equalizer",
                inputFormat.encoding,
                inputFormat.sampleRate,
                channels,
            )
        }
        return inputFormat
    }

    override fun onFlush(streamMetadata: StreamMetadata) {
        dsp.resetStream()
        // Bypass is latched at flush boundaries so toggling EQ/limiter during
        // playback drains through the smoothed DSP path and never jumps in time.
        bypassAtFlush = wantsBypass
        rngState = 0x9E3779B9.toInt()
        basePositionUs = streamMetadata.positionOffsetUs.coerceAtLeast(0L)
        framesRead = 0L
    }

    override fun onReset() {
        configured = false
        lastSampleRate = 0
        lastChannels = 0
        basePositionUs = 0L
        framesRead = 0L
        bypassAtFlush = wantsBypass
        rngState = 0x9E3779B9.toInt()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val format = inputAudioFormat
        if (format == AudioFormat.NOT_SET || !configured) {
            // Pass through untouched rather than muting if a format was not configured.
            val output = replaceOutputBuffer(inputBuffer.remaining())
            output.put(inputBuffer)
            output.flip()
            return
        }
        if (bypassAtFlush && wantsBypass) {
            // Bit-exact bypass: untouched input bytes, no format conversion, no
            // filter, no dither and no look-ahead latency. Drop incomplete
            // trailing bytes so the pipeline cannot stall.
            val start = inputBuffer.position()
            val frames = inputBuffer.remaining() / format.bytesPerFrame
            val complete = frames * format.bytesPerFrame
            framesRead += frames
            val output = replaceOutputBuffer(complete)
            if (complete > 0) {
                val oldLimit = inputBuffer.limit()
                inputBuffer.limit(start + complete)
                output.put(inputBuffer)
                inputBuffer.limit(oldLimit)
            }
            inputBuffer.position(inputBuffer.limit())
            output.flip()
            return
        }
        val channels = format.channelCount
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val bytesPerFrame = bytesPerSample * channels
        val startPosition = inputBuffer.position()
        val totalFrames = inputBuffer.remaining() / bytesPerFrame
        if (totalFrames <= 0) {
            // Drop an incomplete trailing frame so the pipeline cannot stall.
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val output = replaceOutputBuffer(totalFrames * bytesPerFrame)
        var framesLeft = totalFrames
        var byteIn = startPosition
        var byteOut = 0
        while (framesLeft > 0) {
            val frames = min(framesLeft, CHUNK_FRAMES)
            val sampleCount = frames * channels
            if (isFloat) {
                for (i in 0 until sampleCount) {
                    scratch[i] = inputBuffer.getFloat(byteIn + i * 4)
                }
            } else {
                for (i in 0 until sampleCount) {
                    scratch[i] = inputBuffer.getShort(byteIn + i * 2) / 32768f
                }
            }
            dsp.setStreamPositionUs(
                basePositionUs + (framesRead * 1_000_000.0 / format.sampleRate).toLong(),
            )
            dsp.process(scratch, frames)
            framesRead += frames
            if (isFloat) {
                for (i in 0 until sampleCount) {
                    output.putFloat(byteOut + i * 4, scratch[i])
                }
            } else {
                val dryNow = dsp.isDryBypassNow()
                val dither = ditherEnabled && !dryNow
                for (i in 0 until sampleCount) {
                    val scaled = scratch[i] * 32768f + if (dither) tpdfLsb() else 0f
                    val value = scaled.roundToInt().coerceIn(-32768, 32767).toShort()
                    output.putShort(byteOut + i * 2, value)
                }
            }
            byteIn += frames * bytesPerFrame
            byteOut += frames * bytesPerFrame
            framesLeft -= frames
        }
        inputBuffer.position(startPosition + totalFrames * bytesPerFrame)
        if (inputBuffer.hasRemaining()) {
            // Drop leftover bytes of an incomplete trailing frame.
            inputBuffer.position(inputBuffer.limit())
        }
        output.position(byteOut)
        output.flip()
    }

    /** One triangular-PDF dither sample in LSB units: sum of two uniform [-0.5, 0.5). */
    private fun tpdfLsb(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        val a = (x ushr 8) * (1f / 16777216f) - 0.5f
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        val b = (x ushr 8) * (1f / 16777216f) - 0.5f
        return a + b
    }

    companion object {
        private const val TAG = "RythmEq"
        private const val CHUNK_FRAMES = 1024
    }
}
