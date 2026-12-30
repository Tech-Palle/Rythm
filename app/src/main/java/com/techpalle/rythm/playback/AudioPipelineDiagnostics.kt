package com.techpalle.rythm.playback

import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink

/**
 * Release-safe truth-table logging for the audio pipeline. Every field is
 * filled from real Media3 callbacks (source format, decoder output format,
 * Rythm processor configuration, AudioTrack configuration, audio session id
 * and AudioAttributes) and logged as one line with tag [TAG] whenever it
 * changes. No audio samples are logged and no UI depends on it.
 */
@UnstableApi
object AudioPipelineDiagnostics {
    private const val TAG = "RythmAudioPipeline"

    @Volatile private var source: String = "none"
    @Volatile private var decoderOutput: String = "none"
    @Volatile private var downstreamFormat: String = "none"
    @Volatile private var processorInput: String = "none"
    @Volatile private var processorOutput: String = "none"
    private val processorChain = LinkedHashMap<String, String>()
    @Volatile private var processorActive: String = "unknown"
    @Volatile private var trackConfig: String = "none"
    @Volatile private var sessionId: Int = 0
    @Volatile private var sessionAnnounced: Boolean = false
    @Volatile private var attributes: String = "none"

    fun encodingName(encoding: Int): String = when (encoding) {
        C.ENCODING_PCM_8BIT -> "PCM8"
        C.ENCODING_PCM_16BIT -> "PCM16"
        C.ENCODING_PCM_FLOAT -> "PCM_FLOAT"
        C.ENCODING_PCM_24BIT -> "PCM24"
        C.ENCODING_PCM_32BIT -> "PCM32"
        else -> "encoding($encoding)"
    }

    @Synchronized
    fun onSourceFormat(format: Format?) {
        source = if (format == null) {
            "none"
        } else {
            "codec=${format.sampleMimeType} codecs=${format.codecs} rate=${format.sampleRate} " +
                "ch=${format.channelCount} pcmEncoding=${encodingName(format.pcmEncoding)} " +
                "bitrate=${format.bitrate}"
        }
        logLocked("source")
    }

    /** Media3 downstream (extractor/decoder input) format event; PCM is reported by processors. */
    @Synchronized
    fun onDecoderOutput(format: Format) {
        downstreamFormat = "encoding=${encodingName(format.pcmEncoding)} (raw=${format.pcmEncoding}) " +
            "rate=${format.sampleRate} ch=${format.channelCount} mime=${format.sampleMimeType}"
        logLocked("downstreamFormat")
    }

    @Synchronized
    fun onProcessorConfigured(
        name: String,
        inputEncoding: Int,
        sampleRate: Int,
        channels: Int,
        outputEncoding: Int = inputEncoding,
    ) {
        val format = "in=${encodingName(inputEncoding)} out=${encodingName(outputEncoding)} rate=$sampleRate ch=$channels"
        processorChain[name] = format
        processorInput = processorChain.entries.joinToString(", ") { "${it.key} ${it.value}" }
        processorOutput = processorInput
        if (name == "gainAutomation") {
            // First processor in the deck chain: its input is the decoder PCM.
                decoderOutput = "encoding=${encodingName(inputEncoding)} rate=$sampleRate ch=$channels (decoder PCM from gainAutomation input)"
        }
        logLocked("processor")
    }

    @Synchronized
    fun onProcessorActivity(active: Boolean, detail: String = "") {
        processorActive = if (active) "processing" else "bypass" + if (detail.isEmpty()) "" else " ($detail)"
        logLocked("processorActivity")
    }

    @Synchronized
    fun onAudioTrackInitialized(config: AudioSink.AudioTrackConfig) {
        trackConfig = "encoding=${encodingName(config.encoding)} (raw=${config.encoding}) " +
            "sampleRate=${config.sampleRate} channelConfig=${config.channelConfig} " +
            "bufferSize=${config.bufferSize} tunneling=${config.tunneling} offload=${config.offload}"
        logLocked("audioTrack")
    }

    @Synchronized
    fun onAudioSessionId(sessionId: Int) {
        this.sessionId = sessionId
        logLocked("session")
    }

    @Synchronized
    fun onSessionAnnounced(announced: Boolean) {
        sessionAnnounced = announced
        logLocked("sessionAnnounced")
    }

    @Synchronized
    fun onAudioAttributes(attrs: AudioAttributes) {
        attributes = "usage=${attrs.usage} contentType=${attrs.contentType} " +
            "flags=${attrs.flags} allowedCapture=${attrs.allowedCapturePolicy}"
        logLocked("audioAttributes")
    }

    @Synchronized
    private fun logLocked(event: String) {
        Log.i(
            TAG,
            "event=$event | source[$source] | decoderPcm[$decoderOutput] | downstreamFormat[$downstreamFormat] | " +
                "processors[$processorInput, $processorActive] | audioTrack[$trackConfig] | " +
                "sessionId=$sessionId announced=$sessionAnnounced | attributes[$attributes]",
        )
    }
}
