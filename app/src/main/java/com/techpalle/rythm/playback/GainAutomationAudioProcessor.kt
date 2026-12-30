package com.techpalle.rythm.playback

import android.content.Context
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.techpalle.rythm.domain.CrossfadeLogic
import java.nio.ByteBuffer

/**
 * Immutable gain envelope evaluated in the media timeline's sample clock.
 *
 * Positions are microseconds from the start of the current media item. The
 * fade curves are the same equal-power curves used by the picker, applied
 * per audio frame by [GainAutomationAudioProcessor] inside Media3's audio
 * pipeline. The schedule is replaced atomically; frames already processed keep
 * the gain they were processed with, which is why the outgoing schedule is
 * armed ahead of the fade (see CrossfadeLogic.ARM_LEAD_MS).
 */
data class FadeSchedule(
    val mode: Mode = Mode.UNITY,
    val startPositionUs: Long = 0L,
    val durationUs: Long = 0L,
) {
    enum class Mode { UNITY, MUTE, FADE_IN, FADE_OUT }

    fun gainAtPositionUs(positionUs: Long): Float {
        return when (mode) {
            Mode.UNITY -> 1f
            Mode.MUTE -> 0f
            Mode.FADE_IN, Mode.FADE_OUT -> {
                if (durationUs <= 0L) {
                    if (mode == Mode.FADE_IN) 1f else 0f
                } else {
                    val raw = (positionUs - startPositionUs).toDouble() / durationUs.toDouble()
                    val progress = raw.coerceIn(0.0, 1.0).toFloat()
                    if (mode == Mode.FADE_IN) {
                        CrossfadeLogic.incomingVolume(progress)
                    } else {
                        CrossfadeLogic.outgoingVolume(progress)
                    }
                }
            }
        }
    }

    companion object {
        val UNITY = FadeSchedule()

        fun fadeOut(startPositionUs: Long, durationUs: Long): FadeSchedule =
            FadeSchedule(Mode.FADE_OUT, startPositionUs, durationUs)

        fun fadeIn(durationUs: Long, startPositionUs: Long = 0L): FadeSchedule =
            FadeSchedule(Mode.FADE_IN, startPositionUs, durationUs)
    }
}

/**
 * Sample-clock gain automation running inside Media3's audio processor chain
 * for one deck.
 *
 * [BaseAudioProcessor] receives a [StreamMetadata.positionOffsetUs] on every
 * flush/seek; that is the media position of the first frame queued after the
 * flush. We seed the frame counter from it and advance one frame per decoded
 * frame, so the envelope follows the decoded audio stream itself, not a UI
 * timer or wall clock. Both PCM 16-bit and float PCM are supported (the same
 * encodings as Media3's own GainProcessor).
 */
@UnstableApi
class GainAutomationAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var schedule: FadeSchedule = FadeSchedule.UNITY

    private var framesRead: Long = 0L
    private var basePositionUs: Long = 0L

    /** Replaces the envelope atomically for frames processed from now on. */
    fun setSchedule(next: FadeSchedule) {
        schedule = next
    }

    /** Restores unity gain (also clears any armed fade). */
    fun clearSchedule() {
        schedule = FadeSchedule.UNITY
    }

    override fun onConfigure(inputFormat: AudioFormat): AudioFormat {
        val encoding = inputFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(
                "GainAutomationAudioProcessor requires 16-bit or float PCM",
                inputFormat,
            )
        }
        AudioPipelineDiagnostics.onProcessorConfigured(
            "gainAutomation",
            inputFormat.encoding,
            inputFormat.sampleRate,
            inputFormat.channelCount,
        )
        return inputFormat
    }

    override fun onFlush(streamMetadata: StreamMetadata) {
        framesRead = 0L
        basePositionUs = streamMetadata.positionOffsetUs
    }

    override fun onReset() {
        framesRead = 0L
        basePositionUs = 0L
        schedule = FadeSchedule.UNITY
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val format = inputAudioFormat
        if (format == AudioFormat.NOT_SET) return
        val bytesPerFrame = format.bytesPerFrame
        check(inputBuffer.remaining() % bytesPerFrame == 0) { "Queued an incomplete frame." }
        val channels = format.channelCount
        val sampleRate = format.sampleRate.toLong().coerceAtLeast(1L)
        val current = schedule

        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (current.mode == FadeSchedule.Mode.UNITY) {
            framesRead += inputBuffer.remaining() / bytesPerFrame
            output.put(inputBuffer)
            output.flip()
            return
        }

        while (inputBuffer.remaining() >= bytesPerFrame) {
            val positionUs =
                basePositionUs + (framesRead * 1_000_000.0 / sampleRate).toLong()
            val gain = current.gainAtPositionUs(positionUs)
            when (format.encoding) {
                C.ENCODING_PCM_16BIT -> {
                    if (gain == 1f) {
                        for (c in 0 until channels) output.putShort(inputBuffer.short)
                    } else if (gain == 0f) {
                        for (c in 0 until channels) {
                            inputBuffer.short
                            output.putShort(0)
                        }
                    } else {
                        for (c in 0 until channels) {
                            val sample = inputBuffer.short
                            output.putShort((sample * gain).toInt().toShort())
                        }
                    }
                }
                C.ENCODING_PCM_FLOAT -> {
                    if (gain == 1f) {
                        for (c in 0 until channels) output.putFloat(inputBuffer.float)
                    } else if (gain == 0f) {
                        for (c in 0 until channels) {
                            inputBuffer.float
                            output.putFloat(0f)
                        }
                    } else {
                        for (c in 0 until channels) {
                            val sample = inputBuffer.float
                            output.putFloat(sample * gain)
                        }
                    }
                }
                else -> throw IllegalStateException("Unexpected PCM encoding: ${format.encoding}")
            }
            framesRead++
        }
        output.flip()
    }
}

/**
 * Builds Media3's default audio sink with the deck's processors prepended to
 * the standard chain: crossfade gain automation first, then the equalizer DSP
 * (silence skipping and Sonic follow automatically inside DefaultAudioSink).
 */
@UnstableApi
class GainRenderersFactory(
    context: Context,
    private val processors: Array<AudioProcessor>,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink? {
        val sink = DefaultAudioSink.Builder(context)
            .setAudioProcessors(processors)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .build()
        // Explicit guard: Media3 skips AudioProcessors in offload mode, so an
        // active DSP chain must never permit offload, even if a future change
        // enables offload preferences on the player or sink.
        if (Build.VERSION.SDK_INT >= 29) {
            sink.setOffloadMode(ActiveDspOffloadPolicy.offloadModeFor(activeDsp = true))
        }
        return sink
    }
}

/** Pure, testable policy ensuring active DSP never allows audio offload. */
@UnstableApi
internal object ActiveDspOffloadPolicy {
    fun offloadModeFor(activeDsp: Boolean): Int = AudioSink.OFFLOAD_MODE_DISABLED
}
