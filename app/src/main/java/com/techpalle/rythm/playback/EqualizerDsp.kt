package com.techpalle.rythm.playback

import com.techpalle.rythm.domain.AutoHeadroom
import com.techpalle.rythm.domain.BiquadCoefficients
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.domain.parametricFiltersResponseDb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time DSP core of the equalizer. Pure Kotlin (no Android imports) so it
 * can be rendered and verified in JVM unit tests.
 *
 * Signal path (per frame):
 *   input -> preamp -> 10 peaking biquads (31 Hz..16 kHz) -> 100 Hz low shelf
 *         -> mid/side stereo width -> dry/wet master bypass blend
 *         -> look-ahead peak limiter
 *
 * Design decisions:
 * - Peaking filters use the RBJ Audio EQ Cookbook formulas with a constant
 *   Q of 1.41 (one-octave bandwidth at the octave-spaced band centres), which
 *   gives predictable overlap between adjacent bands without narrow resonances.
 * - Every centre frequency is clamped to 0.45 * sampleRate so the 16 kHz band
 *   never crosses Nyquist on low sample rates (e.g. 32 kHz).
 * - Band gains, preamp, bass shelf, side gain and the bypass mix are smoothed
 *   with a one-pole filter per 32-frame control block (~25 ms). Biquad
 *   coefficients are recomputed only when a smoothed value moved, so no audio
 *   graph is rebuilt and slider/preset changes never step a parameter.
 * - Output limiter: look-ahead peak limiter with a -1 dBFS ceiling, 2 ms
 *   look-ahead delay, ~0.5 ms attack smoothing and ~120 ms release. It is a
 *   true peak limiter (the output sample is clamped to the ceiling gain), not
 *   a compressor, and its enabled state is independent of the EQ master bypass.
 * - Crossfade protection: the two playback decks are independent audio sinks
 *   with no shared mixing point, so the limiter ceiling is split between them
 *   while a crossfade is active. Each deck's ceiling is proportional to its
 *   sample-clock fade gain, so the sum of both decks stays at or below the
 *   -1 dBFS ceiling and the fade balance is preserved.
 * - Master bypass cross-fades to the untouched dry signal; the limiter still
 *   runs on the result when it is enabled. Re-enabling cross-fades back to the
 *   retained wet settings.
 */
class EqualizerDsp {

    /** Role of a deck in an active crossfade for limiter ceiling allocation. */
    enum class FadeRole { NONE, OUTGOING, INCOMING }

    /** Sample-clock description of the crossfade window for this deck. */
    data class CrossfadeFade(
        val role: FadeRole,
        val startPositionUs: Long,
        val durationUs: Long,
    ) {
        companion object {
            val NONE = CrossfadeFade(FadeRole.NONE, 0L, 0L)
        }
    }

    private class TargetParams(
        val enabled: Boolean,
        val mode: EqMode,
        val abBypass: Boolean,
        /** Linear gain applied to the dry signal during A/B compare so both sides match loudness. */
        val abMatchGain: Float,
        val bandDb: FloatArray,
        val preampLinear: Float,
        val bassDb: Float,
        val sideGain: Float,
        val limiterEnabled: Boolean,
        val paramCount: Int,
        val paramEnabled: BooleanArray,
        val paramTypes: Array<ParametricFilterType>,
        val paramFreq: FloatArray,
        val paramGain: FloatArray,
        val paramQ: FloatArray,
        val paramPreampLinear: Float,
        val headroom: AutoHeadroom,
    )

    @Volatile
    private var target: TargetParams = buildTarget(SoundIntelligenceSettings.DEFAULT, PREVIEW_SAMPLE_RATE)

    /** Retained so frequency clamping and headroom can be recomputed on sample-rate changes. */
    @Volatile
    private var currentSettings: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT

    @Volatile
    private var crossfadeFade: CrossfadeFade = CrossfadeFade.NONE
    private var streamPositionUs: Long = 0L
    private var appliedCeiling = LIMITER_CEILING

    private var configured = false
    private var sampleRate = 0
    private var channels = 0

    // Smoothed control values.
    private val smoothedBandDb = FloatArray(BAND_COUNT)
    private val appliedBandDb = FloatArray(BAND_COUNT)
    private var smoothedPreamp = 1f
    private var smoothedBassDb = 0f
    private var smoothedSideGain = 1f
    private var wetMix = 0f
    private var modeMix = 0f
    private var abMix = 0f
    private var smoothedAbMatch = 1f
    private var appliedAbMatch = 1f
    private var appliedPreamp = 1f
    private var appliedBassDb = 0f
    private var appliedSideGain = 1f

    // Parametric bank: all arrays pre-allocated once for MAX_PARAM_FILTERS.
    private val smoothedParamFreq = FloatArray(MAX_PARAM_FILTERS) { 1000f }
    private val smoothedParamGain = FloatArray(MAX_PARAM_FILTERS)
    private val smoothedParamQ = FloatArray(MAX_PARAM_FILTERS) { ParametricFilter.DEFAULT_Q }
    private val appliedParamFreq = FloatArray(MAX_PARAM_FILTERS) { 1000f }
    private val appliedParamGain = FloatArray(MAX_PARAM_FILTERS)
    private val appliedParamQ = FloatArray(MAX_PARAM_FILTERS) { ParametricFilter.DEFAULT_Q }
    private val paramTypes: Array<ParametricFilterType> =
        Array(MAX_PARAM_FILTERS) { ParametricFilterType.PEAKING }
    private val paramEnabled = BooleanArray(MAX_PARAM_FILTERS)
    private val paramBlend = FloatArray(MAX_PARAM_FILTERS)
    // Filter-type morph: when a filter's topology changes, the previous
    // coefficients and filter state are kept and cross-faded out over ~20 ms
    // so switching Peaking/Shelf/Notch cannot step the output (F-08).
    private val prevParamB0 = DoubleArray(MAX_PARAM_FILTERS) { 1.0 }
    private val prevParamB1 = DoubleArray(MAX_PARAM_FILTERS)
    private val prevParamB2 = DoubleArray(MAX_PARAM_FILTERS)
    private val prevParamA1 = DoubleArray(MAX_PARAM_FILTERS)
    private val prevParamA2 = DoubleArray(MAX_PARAM_FILTERS)
    private val paramTypeMorph = FloatArray(MAX_PARAM_FILTERS) { 1f }
    private var prevParamZ1 = Array(1) { DoubleArray(MAX_PARAM_FILTERS) }
    private var prevParamZ2 = Array(1) { DoubleArray(MAX_PARAM_FILTERS) }
    private var paramActiveCount = 0
    private val paramB0 = DoubleArray(MAX_PARAM_FILTERS) { 1.0 }
    private val paramB1 = DoubleArray(MAX_PARAM_FILTERS)
    private val paramB2 = DoubleArray(MAX_PARAM_FILTERS)
    private val paramA1 = DoubleArray(MAX_PARAM_FILTERS)
    private val paramA2 = DoubleArray(MAX_PARAM_FILTERS)
    private var smoothedParamPreamp = 1f
    private var appliedParamPreamp = 1f

    // Filter coefficients (normalized a0 = 1), double precision. Low-frequency
    // high-Q filters lose accuracy and notch depth in 32-bit float coefficients.
    private val bandB0 = DoubleArray(BAND_COUNT)
    private val bandB1 = DoubleArray(BAND_COUNT)
    private val bandB2 = DoubleArray(BAND_COUNT)
    private val bandA1 = DoubleArray(BAND_COUNT)
    private val bandA2 = DoubleArray(BAND_COUNT)
    private var bassB0 = 1.0
    private var bassB1 = 0.0
    private var bassB2 = 0.0
    private var bassA1 = 0.0
    private var bassA2 = 0.0

    // Direct Form II transposed state: [channel][band], double precision.
    private var bandZ1 = Array(1) { DoubleArray(BAND_COUNT) }
    private var bandZ2 = Array(1) { DoubleArray(BAND_COUNT) }
    private var bassZ1 = DoubleArray(1)
    private var bassZ2 = DoubleArray(1)
    private var paramZ1 = Array(1) { DoubleArray(MAX_PARAM_FILTERS) }
    private var paramZ2 = Array(1) { DoubleArray(MAX_PARAM_FILTERS) }

    // Per-block smoothing coefficients.
    private var paramSmoothK = 1f
    private var bypassSmoothK = 1f
    private var limiterAttackK = 1f
    private var limiterReleaseK = 1f

    // Limiter state.
    private var ringSize = 1
    private var ringIndex = 0
    private var ringSamples = Array(1) { DoubleArray(1) }
    private var ringGain = FloatArray(1)
    private var ringReductionCount = 0
    private var limiterEnvelope = 1f
    private var limiterOn = true

    /** Replaces the target settings; smooth transitions happen on the audio thread. */
    fun setTarget(settings: EqualizerSettings) {
        val clean = settings.normalized()
        setTarget(SoundIntelligenceSettings(enabled = clean.enabled, graphic = clean))
    }

    /** Replaces the complete dual-mode sound intelligence settings. */
    fun setTarget(settings: SoundIntelligenceSettings) {
        currentSettings = settings.normalized()
        target = buildTarget(currentSettings, if (configured) sampleRate else PREVIEW_SAMPLE_RATE)
    }

    private fun buildTarget(settings: SoundIntelligenceSettings, sampleRate: Int): TargetParams {
        val graphic = settings.graphic
        val parametric = settings.parametric
        val headroom = computeAutoHeadroom(parametric, sampleRate)
        val count = minOf(parametric.filters.size, MAX_PARAM_FILTERS)
        val enabled = BooleanArray(MAX_PARAM_FILTERS)
        val types = Array(MAX_PARAM_FILTERS) { ParametricFilterType.PEAKING }
        val freq = FloatArray(MAX_PARAM_FILTERS)
        val gain = FloatArray(MAX_PARAM_FILTERS)
        val q = FloatArray(MAX_PARAM_FILTERS)
        for (i in 0 until count) {
            val f = parametric.filters[i].normalized()
            enabled[i] = f.enabled
            types[i] = f.type
            freq[i] = ParametricFilter.effectiveFrequency(f.frequencyHz, sampleRate)
            gain[i] = f.gainDb
            q[i] = f.q
        }
        val limiterActive = settings.effectiveLimiterEnabled()
        val neutral = settings.isNeutral() && !limiterActive
        val presetTrim = presetTrimDb(graphic, sampleRate)
        val abActive = settings.enabled && settings.abBypass && !neutral
        val abMatch = 10.0.pow((if (abActive) abMatchGainDb(settings, sampleRate) else 0f) / 20.0).toFloat()
        return TargetParams(
            // Master switch off is handled as a raw bypass before the DSP; a
            // neutral curve with limiter off settles to wet mix 0 (dry).
            enabled = settings.enabled && !neutral,
            mode = settings.activeMode,
            abBypass = settings.abBypass,
            abMatchGain = abMatch,
            bandDb = FloatArray(BAND_COUNT) { graphic.bands.getOrElse(it) { 0f } },
            // Named presets carry an automatic peak-normalisation trim so
            // their shaped response cannot exceed 0 dBFS at unity input. The
            // trim is linear gain, so it does not change the preset's tone
            // balance; the user preamp is added on top unchanged.
            preampLinear = 10.0.pow((graphic.preampDb + presetTrim) / 20.0).toFloat(),
            bassDb = EqualizerSettings.bassBoostDbFor(graphic.bassBoost),
            sideGain = EqualizerSettings.sideGainFor(graphic.soundstageWidth),
            // EQ on: follows the limiter switch. EQ off: runs only when the
            // optional always-on limiter is enabled.
            limiterEnabled = limiterActive,
            paramCount = count,
            paramEnabled = enabled,
            paramTypes = types,
            paramFreq = freq,
            paramGain = gain,
            paramQ = q,
            paramPreampLinear = ParametricSettings.preampLinear(headroom.totalPreampDb),
            headroom = headroom,
        )
    }

    /** Arms crossfade-aware limiter ceiling allocation for this deck. */
    fun setCrossfadeFade(fade: CrossfadeFade) {
        crossfadeFade = fade
    }

    /** Returns this deck to the full single-deck limiter ceiling. */
    fun clearCrossfadeFade() {
        crossfadeFade = CrossfadeFade.NONE
    }

    /** Sets the media position (microseconds) of the next processed frame. */
    fun setStreamPositionUs(positionUs: Long) {
        streamPositionUs = positionUs.coerceAtLeast(0L)
    }

    /** True when the processed path is currently pure dry (no EQ, A/B gain or limiter). */
    fun isDryBypassNow(): Boolean = wetMix <= 0f && abMix <= 0f && !limiterOn

    /** Applies the current target immediately without smoothing (test/startup helper). */
    fun snapToTarget() {
        val snapshot = target
        for (i in 0 until BAND_COUNT) {
            smoothedBandDb[i] = snapshot.bandDb[i]
            appliedBandDb[i] = snapshot.bandDb[i]
        }
        smoothedPreamp = snapshot.preampLinear
        appliedPreamp = snapshot.preampLinear
        smoothedBassDb = snapshot.bassDb
        appliedBassDb = snapshot.bassDb
        smoothedSideGain = snapshot.sideGain
        appliedSideGain = snapshot.sideGain
        wetMix = if (snapshot.enabled) 1f else 0f
        modeMix = if (snapshot.mode == EqMode.PARAMETRIC) 1f else 0f
        abMix = if (snapshot.abBypass && snapshot.enabled) 1f else 0f
        smoothedAbMatch = snapshot.abMatchGain
        appliedAbMatch = snapshot.abMatchGain
        limiterOn = snapshot.limiterEnabled
        snapParametric(snapshot)
        if (configured) recomputeCoefficients(force = true)
    }

    private fun snapParametric(snapshot: TargetParams) {
        paramActiveCount = snapshot.paramCount
        for (i in 0 until MAX_PARAM_FILTERS) {
            paramEnabled[i] = i < snapshot.paramCount && snapshot.paramEnabled[i]
            paramTypes[i] = if (i < snapshot.paramCount) snapshot.paramTypes[i] else ParametricFilterType.PEAKING
            paramTypeMorph[i] = 1f
            paramBlend[i] = if (paramEnabled[i]) 1f else 0f
            val freqHz = if (i < snapshot.paramCount) snapshot.paramFreq[i] else 1000f
            val gainDb = if (i < snapshot.paramCount) snapshot.paramGain[i] else 0f
            val qValue = if (i < snapshot.paramCount) snapshot.paramQ[i] else ParametricFilter.DEFAULT_Q
            smoothedParamFreq[i] = freqHz
            appliedParamFreq[i] = freqHz
            smoothedParamGain[i] = gainDb
            appliedParamGain[i] = gainDb
            smoothedParamQ[i] = qValue
            appliedParamQ[i] = qValue
            recomputeParamFilter(i)
        }
        smoothedParamPreamp = snapshot.paramPreampLinear
        appliedParamPreamp = snapshot.paramPreampLinear
    }

    /** Configures the sample format. Clears all filter and limiter state. */
    fun configure(sampleRate: Int, channelCount: Int) {
        val safeRate = sampleRate.coerceAtLeast(8_000)
        val safeChannels = channelCount.coerceIn(1, MAX_CHANNELS)
        this.sampleRate = safeRate
        this.channels = safeChannels
        configured = true

        bandZ1 = Array(safeChannels) { DoubleArray(BAND_COUNT) }
        bandZ2 = Array(safeChannels) { DoubleArray(BAND_COUNT) }
        bassZ1 = DoubleArray(safeChannels)
        bassZ2 = DoubleArray(safeChannels)
        paramZ1 = Array(safeChannels) { DoubleArray(MAX_PARAM_FILTERS) }
        paramZ2 = Array(safeChannels) { DoubleArray(MAX_PARAM_FILTERS) }
        prevParamZ1 = Array(safeChannels) { DoubleArray(MAX_PARAM_FILTERS) }
        prevParamZ2 = Array(safeChannels) { DoubleArray(MAX_PARAM_FILTERS) }
        // Recompute headroom with the real stream sample rate and re-clamp frequencies.
        target = buildTarget(currentSettings, safeRate)

        paramSmoothK = (1.0 - exp(-BLOCK_FRAMES / (safeRate * PARAM_SMOOTH_SEC))).toFloat()
        bypassSmoothK = (1.0 - exp(-BLOCK_FRAMES / (safeRate * BYPASS_SMOOTH_SEC))).toFloat()
        limiterAttackK = (1.0 - exp(-1.0 / (safeRate * LIMITER_ATTACK_SEC))).toFloat()
        limiterReleaseK = (1.0 - exp(-1.0 / (safeRate * LIMITER_RELEASE_SEC))).toFloat()

        ringSize = max(1, (safeRate * LIMITER_LOOKAHEAD_SEC).toInt())
        ringIndex = 0
        ringSamples = Array(safeChannels) { DoubleArray(ringSize) }
        ringGain = FloatArray(ringSize) { 1f }
        ringReductionCount = 0
        limiterEnvelope = 1f

        snapToTarget()
    }

    /**
     * Clears stream-dependent state (flush/seek/track change): filter memory,
     * limiter delay ring and envelope. Keeps the current target and settings.
     */
    fun resetStream() {
        if (!configured) return
        for (ch in 0 until channels) {
            bandZ1[ch].fill(0.0)
            bandZ2[ch].fill(0.0)
            bassZ1[ch] = 0.0
            bassZ2[ch] = 0.0
            paramZ1[ch].fill(0.0)
            paramZ2[ch].fill(0.0)
            prevParamZ1[ch].fill(0.0)
            prevParamZ2[ch].fill(0.0)
            ringSamples[ch].fill(0.0)
        }
        ringGain.fill(1f)
        ringReductionCount = 0
        ringIndex = 0
        limiterEnvelope = 1f
        limiterOn = target.limiterEnabled
        wetMix = if (target.enabled) 1f else 0f
        modeMix = if (target.mode == EqMode.PARAMETRIC) 1f else 0f
        abMix = if (target.abBypass && target.enabled) 1f else 0f
        smoothedAbMatch = target.abMatchGain
        appliedAbMatch = target.abMatchGain
        for (i in 0 until BAND_COUNT) {
            smoothedBandDb[i] = target.bandDb[i]
            appliedBandDb[i] = target.bandDb[i]
        }
        smoothedPreamp = target.preampLinear
        appliedPreamp = target.preampLinear
        smoothedBassDb = target.bassDb
        appliedBassDb = target.bassDb
        smoothedSideGain = target.sideGain
        appliedSideGain = target.sideGain
        snapParametric(target)
        recomputeCoefficients(force = true)
    }

    /**
     * Processes [frames] interleaved float frames in place.
     * [samples] must hold frames * channels values.
     */
    fun process(samples: FloatArray, frames: Int) {
        if (!configured || frames <= 0 || channels <= 0) return
        var frameOffset = 0
        var remaining = frames
        while (remaining > 0) {
            val block = min(remaining, BLOCK_FRAMES)
            updateControlBlock()
            processBlock(samples, frameOffset, block)
            streamPositionUs += (block * 1_000_000.0 / sampleRate).toLong()
            frameOffset += block * channels
            remaining -= block
        }
    }

    private fun updateControlBlock() {
        updateLimiterCeiling()
        val snapshot = target
        for (i in 0 until BAND_COUNT) {
            smoothedBandDb[i] += (snapshot.bandDb[i] - smoothedBandDb[i]) * paramSmoothK
        }
        smoothedPreamp += (snapshot.preampLinear - smoothedPreamp) * paramSmoothK
        smoothedBassDb += (snapshot.bassDb - smoothedBassDb) * paramSmoothK
        smoothedSideGain += (snapshot.sideGain - smoothedSideGain) * paramSmoothK
        val targetWet = if (snapshot.enabled) 1f else 0f
        wetMix += (targetWet - wetMix) * bypassSmoothK
        if (abs(wetMix - targetWet) < 0.0002f) wetMix = targetWet
        val targetMode = if (snapshot.mode == EqMode.PARAMETRIC) 1f else 0f
        modeMix += (targetMode - modeMix) * bypassSmoothK
        if (abs(modeMix - targetMode) < 0.0002f) modeMix = targetMode
        val targetAb = if (snapshot.abBypass && snapshot.enabled) 1f else 0f
        abMix += (targetAb - abMix) * bypassSmoothK
        if (abs(abMix - targetAb) < 0.0002f) abMix = targetAb
        smoothedAbMatch += (snapshot.abMatchGain - smoothedAbMatch) * paramSmoothK
        appliedAbMatch = smoothedAbMatch
        limiterOn = snapshot.limiterEnabled

        if (abs(smoothedPreamp - appliedPreamp) > 0.0001f) {
            appliedPreamp = smoothedPreamp
        }
        if (abs(smoothedBassDb - appliedBassDb) > 0.001f) {
            appliedBassDb = smoothedBassDb
            computeLowShelf(appliedBassDb.coerceIn(0f, EqualizerSettings.BASS_MAX_DB))
        }
        for (i in 0 until BAND_COUNT) {
            if (abs(smoothedBandDb[i] - appliedBandDb[i]) > 0.001f) {
                appliedBandDb[i] = smoothedBandDb[i]
                computePeaking(i, appliedBandDb[i])
            }
        }
        appliedSideGain = smoothedSideGain
        updateParametricControl(snapshot)
    }

    /**
     * Smooths parametric filter frequency, gain and Q per control block, then
     * recomputes RBJ coefficients only for filters whose smoothed values moved.
     * There is no universal sample-to-sample jump limit; the one-pole smoothing
     * time constant is shared with the graphic EQ and A/B bypass.
     */
    private fun updateParametricControl(snapshot: TargetParams) {
        paramActiveCount = snapshot.paramCount
        for (i in 0 until MAX_PARAM_FILTERS) {
            val active = i < snapshot.paramCount && snapshot.paramEnabled[i]
            paramEnabled[i] = active
            val targetBlend = if (active) 1f else 0f
            paramBlend[i] += (targetBlend - paramBlend[i]) * bypassSmoothK
            if (abs(paramBlend[i] - targetBlend) < 0.0002f) paramBlend[i] = targetBlend
            if (i < snapshot.paramCount && snapshot.paramTypes[i] != paramTypes[i]) {
                // Topology change: freeze the old filter (coefficients + state)
                // and cross-fade to the new one instead of stepping the output.
                prevParamB0[i] = paramB0[i]
                prevParamB1[i] = paramB1[i]
                prevParamB2[i] = paramB2[i]
                prevParamA1[i] = paramA1[i]
                prevParamA2[i] = paramA2[i]
                for (ch in 0 until channels) {
                    prevParamZ1[ch][i] = paramZ1[ch][i]
                    prevParamZ2[ch][i] = paramZ2[ch][i]
                }
                paramTypes[i] = snapshot.paramTypes[i]
                paramTypeMorph[i] = 0f
                recomputeParamFilter(i)
            }
            if (paramTypeMorph[i] < 1f) {
                paramTypeMorph[i] += (1f - paramTypeMorph[i]) * bypassSmoothK
                if (abs(paramTypeMorph[i] - 1f) < 0.0002f) paramTypeMorph[i] = 1f
            }
            val targetFreq = if (i < snapshot.paramCount) snapshot.paramFreq[i] else 1000f
            val targetGain = if (i < snapshot.paramCount) snapshot.paramGain[i] else 0f
            val targetQ = if (i < snapshot.paramCount) snapshot.paramQ[i] else ParametricFilter.DEFAULT_Q
            smoothedParamFreq[i] += (targetFreq - smoothedParamFreq[i]) * paramSmoothK
            smoothedParamGain[i] += (targetGain - smoothedParamGain[i]) * paramSmoothK
            smoothedParamQ[i] += (targetQ - smoothedParamQ[i]) * paramSmoothK
            if (abs(smoothedParamFreq[i] - appliedParamFreq[i]) > 0.05f ||
                abs(smoothedParamGain[i] - appliedParamGain[i]) > 0.005f ||
                abs(smoothedParamQ[i] - appliedParamQ[i]) > 0.002f
            ) {
                appliedParamFreq[i] = smoothedParamFreq[i]
                appliedParamGain[i] = smoothedParamGain[i]
                appliedParamQ[i] = smoothedParamQ[i]
                recomputeParamFilter(i)
            }
        }
        smoothedParamPreamp += (snapshot.paramPreampLinear - smoothedParamPreamp) * paramSmoothK
        if (abs(smoothedParamPreamp - appliedParamPreamp) > 0.0001f) {
            appliedParamPreamp = smoothedParamPreamp
        }
    }

    private fun recomputeParamFilter(index: Int) {
        val filter = ParametricFilter(
            enabled = true,
            type = paramTypes[index],
            frequencyHz = appliedParamFreq[index],
            gainDb = appliedParamGain[index],
            q = appliedParamQ[index],
        ).normalized()
        val fs = sampleRate.coerceAtLeast(8_000).toDouble()
        val f = ParametricFilter.effectiveFrequency(filter.frequencyHz, sampleRate).toDouble()
        val q = filter.q.toDouble().coerceIn(
            ParametricFilter.MIN_Q.toDouble(),
            ParametricFilter.MAX_Q.toDouble(),
        )
        val gainDb = if (filter.type == ParametricFilterType.NOTCH) {
            0.0
        } else {
            filter.gainDb.toDouble().coerceIn(
                ParametricFilter.MIN_GAIN_DB.toDouble(),
                ParametricFilter.MAX_GAIN_DB.toDouble(),
            )
        }
        val w0 = 2.0 * PI * f / fs
        if (w0 <= 0.0 || w0 >= PI) {
            paramB0[index] = 1.0; paramB1[index] = 0.0; paramB2[index] = 0.0
            paramA1[index] = 0.0; paramA2[index] = 0.0
            return
        }
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val a = 10.0.pow(gainDb / 40.0)
        val alpha = sinW0 / (2.0 * q)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        var b0 = 1.0
        var b1 = 0.0
        var b2 = 0.0
        var a0 = 1.0
        var a1 = 0.0
        var a2 = 0.0
        when (filter.type) {
            ParametricFilterType.PEAKING -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW0
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha / a
            }
            ParametricFilterType.LOW_SHELF -> {
                val shelfAlpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * 1.0 + 2.0)
                val t = 2.0 * sqrt(a) * shelfAlpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + t)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - t)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + t
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - t
            }
            ParametricFilterType.HIGH_SHELF -> {
                val shelfAlpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * 1.0 + 2.0)
                val t = 2.0 * sqrt(a) * shelfAlpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + t)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - t)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + t
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - t
            }
            ParametricFilterType.NOTCH -> {
                b0 = 1.0
                b1 = -2.0 * cosW0
                b2 = 1.0
                a0 = 1.0 + alpha
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha
            }
        }
        if (a0 <= 1e-9 || !a0.isFinite() || abs(a2 / a0) >= 1.0) {
            paramB0[index] = 1.0; paramB1[index] = 0.0; paramB2[index] = 0.0
            paramA1[index] = 0.0; paramA2[index] = 0.0
            return
        }
        paramB0[index] = b0 / a0
        paramB1[index] = b1 / a0
        paramB2[index] = b2 / a0
        paramA1[index] = a1 / a0
        paramA2[index] = a2 / a0
    }

    /**
     * Splits the limiter ceiling between the two crossfade decks. The two
     * decks are independent audio sinks, so combined output protection is done
     * by giving each deck a share of the ceiling that follows its own
     * equal-power fade gain. The small margin on the other deck's gain keeps
     * the sum guarantee when the two sample clocks are a few milliseconds
     * apart. Outside a fade the full ceiling is used.
     */
    /**
     * Sample ceiling for the active stream rate. AudioFlinger's primary output
     * on the target device runs at [MIXER_RATE_HZ] (48 kHz) and resamples other
     * rates AFTER this processor. A 44.1 -> 48 kHz resampler can overshoot the
     * limited samples by about 1 dB, turning a -1 dBFS ceiling into 0 dBFS
     * full-scale samples in the captured output. Streams at another rate get a
     * small extra ceiling margin so the post-resample output cannot clip.
     */
    private fun baseCeiling(): Float {
        val marginDb = if (sampleRate != 0 && sampleRate != MIXER_RATE_HZ) {
            RESAMPLED_CEILING_MARGIN_DB
        } else {
            0f
        }
        return 10.0.pow((LIMITER_CEILING_DB - marginDb) / 20.0).toFloat()
    }

    private fun updateLimiterCeiling() {
        val fade = crossfadeFade
        if (fade.role == FadeRole.NONE || fade.durationUs <= 0L) {
            appliedCeiling = baseCeiling()
            return
        }
        val raw = (streamPositionUs - fade.startPositionUs).toDouble() /
            fade.durationUs.toDouble()
        val progress = raw.coerceIn(0.0, 1.0)
        val eased = progress * progress * (3.0 - 2.0 * progress)
        val theta = eased * PI / 2.0
        val self: Double
        val other: Double
        if (fade.role == FadeRole.OUTGOING) {
            self = cos(theta)
            other = sin(theta)
        } else {
            self = sin(theta)
            other = cos(theta)
        }
        val denom = self + CROSSFADE_OTHER_MARGIN * other
        val share = if (denom > 1e-9) self / denom else 0.0
        val base = baseCeiling()
        appliedCeiling = (base * share).toFloat().coerceIn(0f, base)
    }

    private fun recomputeCoefficients(force: Boolean) {
        if (!configured) return
        computeLowShelf(appliedBassDb.coerceIn(0f, EqualizerSettings.BASS_MAX_DB))
        for (i in 0 until BAND_COUNT) {
            computePeaking(i, if (force) smoothedBandDb[i] else appliedBandDb[i])
        }
        if (force) {
            for (i in 0 until MAX_PARAM_FILTERS) recomputeParamFilter(i)
        }
    }


    private fun computePeaking(index: Int, gainDb: Float) {
        val fs = sampleRate.coerceAtLeast(8_000).toDouble()
        val frequency = BAND_FREQUENCIES[index].toDouble().coerceAtMost(fs * NYQUIST_FRACTION)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * frequency / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * BAND_Q)
        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a
        bandB0[index] = b0 / a0
        bandB1[index] = b1 / a0
        bandB2[index] = b2 / a0
        bandA1[index] = a1 / a0
        bandA2[index] = a2 / a0
    }

    private fun computeLowShelf(gainDb: Float) {
        val fs = sampleRate.coerceAtLeast(8_000).toDouble()
        val frequency = BASS_SHELF_HZ.toDouble().coerceAtMost(fs * NYQUIST_FRACTION)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * frequency / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / BASS_SHELF_SLOPE - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        bassB0 = b0 / a0
        bassB1 = b1 / a0
        bassB2 = b2 / a0
        bassA1 = a1 / a0
        bassA2 = a2 / a0
    }

    private fun processBlock(samples: FloatArray, frameOffset: Int, frames: Int) {
        val channelCount = channels
        val ceiling = appliedCeiling.toDouble()
        val preamp = appliedPreamp.toDouble()
        val paramPreamp = appliedParamPreamp.toDouble()
        val sideGain = appliedSideGain.toDouble()
        val wet = wetMix.toDouble()
        val mix = modeMix.toDouble()
        val ab = abMix.toDouble()
        val abGain = appliedAbMatch.toDouble()
        val count = paramActiveCount
        val stereo = channelCount == 2
        var base = frameOffset
        for (frame in 0 until frames) {
            // Both filter banks always run so their state stays warm across
            // mode switches; modeMix cross-fades between them smoothly. Only
            // the selected mode reaches the output; graphic bass/width stay in
            // the graphic path and parametric filters/preamps stay in the
            // parametric path.
            for (ch in 0 until channelCount) {
                val input = samples[base + ch].toDouble()
                var graphicValue = input * preamp
                val z1 = bandZ1[ch]
                val z2 = bandZ2[ch]
                for (band in 0 until BAND_COUNT) {
                    val x = graphicValue
                    val y = bandB0[band] * x + z1[band]
                    z1[band] = bandB1[band] * x - bandA1[band] * y + z2[band]
                    z2[band] = bandB2[band] * x - bandA2[band] * y
                    graphicValue = y
                }
                val bx = graphicValue
                val by = bassB0 * bx + bassZ1[ch]
                bassZ1[ch] = bassB1 * bx - bassA1 * by + bassZ2[ch]
                bassZ2[ch] = bassB2 * bx - bassA2 * by
                graphicScratch[ch] = by
            }
            if (stereo) {
                val mid = (graphicScratch[0] + graphicScratch[1]) * 0.5
                val side = (graphicScratch[0] - graphicScratch[1]) * 0.5 * sideGain
                graphicScratch[0] = mid + side
                graphicScratch[1] = mid - side
            }
            for (ch in 0 until channelCount) {
                val input = samples[base + ch].toDouble()
                var paramValue = input * paramPreamp
                val pz1 = paramZ1[ch]
                val pz2 = paramZ2[ch]
                for (p in 0 until count) {
                    val x = paramValue
                    val y = paramB0[p] * x + pz1[p]
                    pz1[p] = paramB1[p] * x - paramA1[p] * y + pz2[p]
                    pz2[p] = paramB2[p] * x - paramA2[p] * y
                    val morph = paramTypeMorph[p].toDouble()
                    val filtered = if (morph >= 1.0) {
                        y
                    } else {
                        // Run the frozen previous topology alongside and
                        // cross-fade its output out over ~20 ms.
                        val oldZ1 = prevParamZ1[ch]
                        val oldZ2 = prevParamZ2[ch]
                        val oldY = prevParamB0[p] * x + oldZ1[p]
                        oldZ1[p] = prevParamB1[p] * x - prevParamA1[p] * oldY + oldZ2[p]
                        oldZ2[p] = prevParamB2[p] * x - prevParamA2[p] * oldY
                        oldY + (y - oldY) * morph
                    }
                    // Filter state always runs (warm bypass); blend decides how
                    // much of this filter reaches the signal, so enable/disable
                    // is as smooth as mode and master bypass.
                    val blend = paramBlend[p].toDouble()
                    paramValue = if (blend >= 1.0) filtered else x + (filtered - x) * blend
                }
                parametricScratch[ch] = paramValue
            }

            // Dry/wet master blend, mode selection and A/B matched-loudness
            // compare. A/B keeps the dry signal at the processed average level.
            var peak = 0.0
            for (ch in 0 until channelCount) {
                val dry = samples[base + ch].toDouble()
                val selected = when {
                    mix <= 0.0 -> graphicScratch[ch]
                    mix >= 1.0 -> parametricScratch[ch]
                    else -> graphicScratch[ch] + (parametricScratch[ch] - graphicScratch[ch]) * mix
                }
                val mixed = when {
                    wet <= 0.0 -> dry
                    wet >= 1.0 -> selected
                    else -> dry + (selected - dry) * wet
                }
                val compared = dry * abGain
                val finalMixed = when {
                    ab <= 0.0 -> mixed
                    ab >= 1.0 -> compared
                    else -> mixed + (compared - mixed) * ab
                }
                mixedScratch[ch] = finalMixed
                peak = max(peak, abs(finalMixed))
            }
            // Pre-limiter hot signal (not output clipping: the limiter below catches it).
            if (peak > 1.0) ClipMonitor.noteClip()

            // Look-ahead peak limiter.
            val requiredGain = if (limiterOn && peak > ceiling) (ceiling / peak).toFloat() else 1f
            var minGain = requiredGain
            // Fast path: when no frame in the look-ahead window needs reduction,
            // skip the window scan entirely (most playback frames).
            // While the limiter is disabled the envelope only releases: stale
            // window entries must not pull the gain down while bypassed.
            if (limiterOn && (ringReductionCount > 0 || requiredGain < 1f)) {
                for (i in 0 until ringSize) {
                    val g = ringGain[i]
                    if (g < minGain) minGain = g
                }
            }
            if (minGain < limiterEnvelope) {
                limiterEnvelope += (minGain - limiterEnvelope) * limiterAttackK
            } else {
                limiterEnvelope += (1f - limiterEnvelope) * limiterReleaseK
            }
            val currentlyStored = ringGain[ringIndex]
            val outputGain = if (limiterOn) {
                min(limiterEnvelope, currentlyStored)
            } else {
                min(limiterEnvelope, 1f)
            }
            // The delayed output frame (look-ahead) is what leaves the limiter.
            for (ch in 0 until channelCount) {
                val delayed = ringSamples[ch][ringIndex]
                samples[base + ch] = (delayed * outputGain).toFloat()
            }
            for (ch in 0 until channelCount) {
                ringSamples[ch][ringIndex] = mixedScratch[ch]
            }
            if (currentlyStored < 1f) ringReductionCount--
            if (requiredGain < 1f) ringReductionCount++
            ringGain[ringIndex] = requiredGain
            ringIndex++
            if (ringIndex >= ringSize) ringIndex = 0
            base += channelCount
        }
    }

    private val wetScratch = DoubleArray(MAX_CHANNELS)
    private val graphicScratch = DoubleArray(MAX_CHANNELS)
    private val parametricScratch = DoubleArray(MAX_CHANNELS)
    private val mixedScratch = DoubleArray(MAX_CHANNELS)

    companion object {
        const val BAND_COUNT = 10
        val MAX_PARAM_FILTERS: Int = ParametricSettings.MAX_FILTER_COUNT
        const val MAX_CHANNELS = 8
        const val BAND_Q = 1.41f
        const val BASS_SHELF_HZ = 100f
        const val BASS_SHELF_SLOPE = 0.8f
        const val LIMITER_CEILING_DB = EqualizerSettings.LIMITER_CEILING_DB
        val LIMITER_CEILING: Float = 10.0.pow(LIMITER_CEILING_DB / 20.0).toFloat()
        /** AudioFlinger primary output rate on the target device (measured). */
        const val MIXER_RATE_HZ = 48_000
        /** Extra ceiling margin for streams the mixer resamples (44.1/96 kHz). */
        const val RESAMPLED_CEILING_MARGIN_DB = 1.5f
        /** Maximum automatic attenuation the preset loudness trim may apply. */
        const val PRESET_MAX_AUTO_CUT_DB = 6.0f
        const val LIMITER_LOOKAHEAD_SEC = 0.002f
        const val LIMITER_ATTACK_SEC = 0.0005f
        const val LIMITER_RELEASE_SEC = 0.12f
        const val PARAM_SMOOTH_SEC = 0.025f
        const val BYPASS_SMOOTH_SEC = 0.02f
        /** Safety margin on the other deck's fade gain for clock skew. */
        const val CROSSFADE_OTHER_MARGIN = 1.05f
        const val NYQUIST_FRACTION = 0.45f
        const val BLOCK_FRAMES = 32

        val BAND_FREQUENCIES: FloatArray = EqualizerSettings.BAND_FREQUENCIES.toFloatArray()

        private const val PREVIEW_SAMPLE_RATE = ParametricSettings.PREVIEW_SAMPLE_RATE

        /** Clamped centre frequency of a band for a given sample rate. */
        fun effectiveBandFrequency(band: Int, sampleRate: Int): Float {
            val index = band.coerceIn(0, BAND_COUNT - 1)
            val nyquistLimit = sampleRate.coerceAtLeast(8_000) * NYQUIST_FRACTION
            return BAND_FREQUENCIES[index].coerceAtMost(nyquistLimit)
        }

        /**
         * Magnitude response of the wet EQ path (bands + bass shelf) in dB at
         * [frequency] for the given settings and sample rate. Used by the UI
         * frequency-response preview and by tests.
         */
        /**
         * Automatic loudness trim in dB for named non-flat presets.
         *
         * Matches K-weighted (BS.1770 stage-1 shelf + stage-2 high-pass)
         * loudness of the preset BAND curve to Flat for a pink-noise reference.
         * Pink noise has an approximately 1/f power spectral density; on a
         * log-frequency grid the 1/f PSD times df (~ f * dlogf) is constant, so
         * the loudness gain is the K-weighted mean-square ratio of |H_eq|^2.
         *
         * The bass-boost shelf is deliberately excluded: the trim follows the
         * preset curve only and never the user's bass-slider value. Automatic
         * attenuation is capped at [PRESET_MAX_AUTO_CUT_DB]; residual peaks are
         * left to the limiter. FLAT and CUSTOM return 0 dB so user curves keep
         * their exact requested gain.
         */
        fun presetTrimDb(
            settings: EqualizerSettings,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): Float {
            val clean = settings.normalized()
            if (clean.preset == EqPreset.FLAT || clean.preset == EqPreset.CUSTOM) return 0f
            val gainDb = presetLoudnessGainDb(clean, sampleRate)
            return capPresetTrimDb((-gainDb).toFloat())
        }

        /** Caps automatic attenuation at 6 dB; make-up (positive) trim passes. */
        fun capPresetTrimDb(rawTrimDb: Float): Float =
            max(-PRESET_MAX_AUTO_CUT_DB, rawTrimDb)

        /**
         * K-weighted loudness gain of the preset's ten-band curve relative to
         * unity for a pink-noise reference, in dB. The bass shelf, preamp and
         * any user gain are excluded so this describes the preset curve itself.
         */
        fun presetLoudnessGainDb(clean: EqualizerSettings, sampleRate: Int): Double {
            val fs = sampleRate.coerceAtLeast(8_000).toDouble()
            val maxF = min(20_000.0, fs * NYQUIST_FRACTION * 0.998)
            if (maxF <= 21.0) return 0.0
            val k = kWeightingCoefficients(fs)
            val points = 512
            var weightedEqPower = 0.0
            var weightedUnityPower = 0.0
            for (i in 0..points) {
                val t = i.toDouble() / points.toDouble()
                val f = 20.0 * (maxF / 20.0).pow(t)
                val w = 2.0 * PI * f / fs
                val cosW = cos(w)
                val sinW = sin(w)
                val cos2W = cos(2.0 * w)
                val sin2W = sin(2.0 * w)
                val eqMagnitude = graphicBandsLinearMagnitude(clean, cosW, sinW, cos2W, sin2W, f, fs)
                val shelfMagnitude = biquadMagnitude(
                    k.shelf[0], k.shelf[1], k.shelf[2], k.shelf[3], k.shelf[4], k.shelf[5],
                    cosW, sinW, cos2W, sin2W,
                )
                val highPassMagnitude = biquadMagnitude(
                    k.highPass[0], k.highPass[1], k.highPass[2], k.highPass[3], k.highPass[4], k.highPass[5],
                    cosW, sinW, cos2W, sin2W,
                )
                val kPower = (shelfMagnitude * highPassMagnitude).let { it * it }
                weightedEqPower += kPower * eqMagnitude * eqMagnitude
                weightedUnityPower += kPower
            }
            if (weightedUnityPower <= 0.0) return 0.0
            return 10.0 * log10(weightedEqPower / weightedUnityPower)
        }

        /** Six raw RBJ coefficients per K-weighting stage (b0,b1,b2,a0,a1,a2). */
        private class KWeighting(val shelf: DoubleArray, val highPass: DoubleArray)

        /** BS.1770 K-weighting: +4 dB high shelf at ~1682 Hz, Q 0.707, then a ~38 Hz high-pass Q 0.5. */
        private fun kWeightingCoefficients(fs: Double): KWeighting {
            // Stage 1: high shelf, gain +4 dB.
            val shelfGain = 4.0
            val a = 10.0.pow(shelfGain / 40.0)
            val w0s = 2.0 * PI * 1681.97445 / fs
            val cosS = cos(w0s)
            val sinS = sin(w0s)
            val alphaS = sinS / (2.0 * 0.707175237)
            val rootA = sqrt(a)
            val shelf = doubleArrayOf(
                a * ((a + 1.0) + (a - 1.0) * cosS + 2.0 * rootA * alphaS),
                -2.0 * a * ((a - 1.0) + (a + 1.0) * cosS),
                a * ((a + 1.0) + (a - 1.0) * cosS - 2.0 * rootA * alphaS),
                (a + 1.0) - (a - 1.0) * cosS + 2.0 * rootA * alphaS,
                2.0 * ((a - 1.0) - (a + 1.0) * cosS),
                (a + 1.0) - (a - 1.0) * cosS - 2.0 * rootA * alphaS,
            )
            // Stage 2: high-pass.
            val w0h = 2.0 * PI * 38.13547 / fs
            val cosH = cos(w0h)
            val sinH = sin(w0h)
            val alphaH = sinH / (2.0 * 0.5)
            val highPass = doubleArrayOf(
                (1.0 + cosH) / 2.0,
                -(1.0 + cosH),
                (1.0 + cosH) / 2.0,
                1.0 + alphaH,
                -2.0 * cosH,
                1.0 - alphaH,
            )
            return KWeighting(shelf, highPass)
        }

        /** Product of the ten peaking-band magnitudes (no bass shelf, no trim). */
        private fun graphicBandsLinearMagnitude(
            clean: EqualizerSettings,
            cosW: Double,
            sinW: Double,
            cos2W: Double,
            sin2W: Double,
            frequency: Double,
            fs: Double,
        ): Double {
            var magnitude = 1.0
            for (i in 0 until BAND_COUNT) {
                val gainDb = clean.bands.getOrElse(i) { 0f }
                if (abs(gainDb) < 0.001f) continue
                val bandF = min(BAND_FREQUENCIES[i].toDouble(), fs * NYQUIST_FRACTION)
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * bandF / fs
                val alpha = sin(w0) / (2.0 * BAND_Q)
                val b0 = 1.0 + alpha * a
                val b1 = -2.0 * cos(w0)
                val b2 = 1.0 - alpha * a
                val a0 = 1.0 + alpha / a
                val a1 = -2.0 * cos(w0)
                val a2 = 1.0 - alpha / a
                magnitude *= biquadMagnitude(b0, b1, b2, a0, a1, a2, cosW, sinW, cos2W, sin2W)
            }
            return magnitude
        }

        /** Wet graphic response (bands + bass shelf) in dB, excluding any preset trim. */
        private fun rawGraphicMagnitudeDb(clean: EqualizerSettings, frequency: Double, fs: Double): Double {
            val f = frequency.coerceIn(1.0, 20_000.0)
            val w = 2.0 * PI * f / fs
            val cosW = cos(w)
            val sinW = sin(w)
            val cos2W = cos(2.0 * w)
            val sin2W = sin(2.0 * w)
            var magnitude = graphicBandsLinearMagnitude(clean, cosW, sinW, cos2W, sin2W, f, fs)

            val bassDb = EqualizerSettings.bassBoostDbFor(clean.bassBoost)
            if (bassDb > 0.001f) {
                magnitude *= bassShelfLinearMagnitude(bassDb, f, fs)
            }
            return 20.0 * kotlin.math.log10(magnitude.coerceAtLeast(1e-9))
        }

        /**
         * Average broadband gain in dB of the active processed path (graphic
         * bands + bass + preamp/trim, or parametric filters + total preamp),
         * used only for A/B compare loudness matching. Width is spatial and
         * excluded. Evaluated on a log-frequency grid at the stream rate.
         */
        fun abMatchGainDb(settings: SoundIntelligenceSettings, sampleRate: Int): Float {
            val clean = settings.normalized()
            if (!clean.enabled || clean.isNeutral()) return 0f
            val fs = sampleRate.coerceAtLeast(8_000)
            val maxHz = minOf(20_000.0, fs * NYQUIST_FRACTION * 0.998)
            if (maxHz <= 21.0) return 0f
            val graphic = clean.activeMode == EqMode.GRAPHIC
            val trim = if (graphic) presetTrimDb(clean.graphic, fs) else 0f
            val graphicPreamp = if (graphic) clean.graphic.preampDb + trim else 0f
            val paramHeadroom = if (!graphic) computeAutoHeadroom(clean.parametric, fs) else null
            val points = 128
            var powerSum = 0.0
            for (i in 0 until points) {
                val t = (i + 0.5) / points
                val hz = (20.0 * (maxHz / 20.0).pow(t)).toFloat()
                val db = if (graphic) {
                    rawGraphicMagnitudeDb(clean.graphic, hz.toDouble(), fs.toDouble()) + graphicPreamp
                } else {
                    val p = clean.parametric
                    parametricFiltersResponseDb(p.filters, hz, fs) + (paramHeadroom?.totalPreampDb ?: 0f)
                }
                val finite = if (db.isFinite()) db else 0.0
                powerSum += 10.0.pow(finite / 10.0)
            }
            val avgDb = 10.0 * log10((powerSum / points).coerceAtLeast(1e-12))
            return avgDb.coerceIn(-36.0, 12.0).toFloat()
        }

        private fun graphicMagnitudeDb(
            clean: EqualizerSettings,
            frequency: Float,
            sampleRate: Int,
            trimDb: Float,
        ): Float {
            val fs = sampleRate.coerceAtLeast(8_000).toDouble()
            val f = frequency.coerceIn(1f, 20_000f).toDouble()
            if (f >= fs * NYQUIST_FRACTION) return 0f
            return (rawGraphicMagnitudeDb(clean, f, fs) + trimDb).toFloat()
        }

        fun magnitudeResponseDb(
            settings: EqualizerSettings,
            frequency: Float,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): Float {
            val clean = settings.normalized()
            val trim = presetTrimDb(clean, sampleRate)
            return graphicMagnitudeDb(clean, frequency, sampleRate, trim)
        }

        private fun bassShelfLinearMagnitude(bassDb: Float, f: Double, fs: Double): Double {
            val shelfF = min(BASS_SHELF_HZ.toDouble(), fs * NYQUIST_FRACTION)
            val a = 10.0.pow(bassDb / 40.0)
            val w0 = 2.0 * PI * shelfF / fs
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / BASS_SHELF_SLOPE - 1.0) + 2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
            val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
            val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
            val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
            val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
            val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            val w = 2.0 * PI * f / fs
            return biquadMagnitude(b0, b1, b2, a0, a1, a2, cos(w), sin(w), cos(2.0 * w), sin(2.0 * w))
        }

        private fun biquadMagnitude(
            b0: Double,
            b1: Double,
            b2: Double,
            a0: Double,
            a1: Double,
            a2: Double,
            cosW: Double,
            sinW: Double,
            cos2W: Double,
            sin2W: Double,
        ): Double {
            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = a0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)
            return sqrt((numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm))
        }

        /** Log-spaced frequency-response preview points over 20 Hz..20 kHz. */
        fun previewResponse(
            settings: EqualizerSettings,
            pointCount: Int = 64,
            minHz: Float = 20f,
            maxHz: Float = 20_000f,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): FloatArray {
            val count = pointCount.coerceAtLeast(2)
            val clean = settings.normalized()
            val trim = presetTrimDb(clean, sampleRate)
            return FloatArray(count) { index ->
                val t = index.toFloat() / (count - 1).toFloat()
                val frequency = minHz * (maxHz / minHz).pow(t)
                graphicMagnitudeDb(clean, frequency, sampleRate, trim)
            }
        }

        /**
         * Analytic magnitude response of the active mode, including shared
         * bass shelf and the preamps/headroom of the parametric mode. Uses the
         * same [BiquadCoefficients] as the audio path.
         */
        fun soundIntelligenceResponseDb(
            settings: SoundIntelligenceSettings,
            frequency: Float,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): Float {
            val clean = settings.normalized()
            val graphicDb = magnitudeResponseDb(clean.graphic, frequency, sampleRate)
            if (clean.activeMode == EqMode.GRAPHIC) return graphicDb
            val parametric = clean.parametric
            val headroom = computeAutoHeadroom(parametric, sampleRate)
            val filtersDb = parametricFiltersResponseDb(parametric.filters, frequency, sampleRate)
            val shelfDb = EqualizerSettings.bassBoostDbFor(clean.graphic.bassBoost)
            val shelfResponse = if (shelfDb > 0.001f) {
                val fs = sampleRate.coerceAtLeast(8_000).toDouble()
                val f = frequency.coerceIn(1f, (fs * NYQUIST_FRACTION).toFloat()).toDouble()
                20.0 * log10(bassShelfLinearMagnitude(shelfDb, f, fs).coerceAtLeast(1e-9))
            } else {
                0.0
            }
            return (filtersDb + shelfResponse + headroom.totalPreampDb).coerceIn(-48.0, 48.0).toFloat()
        }

        /** Log-spaced response preview of the active mode (20 Hz..20 kHz). */
        fun soundIntelligencePreviewResponse(
            settings: SoundIntelligenceSettings,
            pointCount: Int = 128,
            minHz: Float = 20f,
            maxHz: Float = 20_000f,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): FloatArray {
            val count = pointCount.coerceAtLeast(2)
            val clean = settings.normalized()
            if (clean.activeMode == EqMode.GRAPHIC) {
                val g = clean.graphic.normalized()
                val trim = presetTrimDb(g, sampleRate)
                return FloatArray(count) { index ->
                    val t = index.toFloat() / (count - 1).toFloat()
                    val frequency = minHz * (maxHz / minHz).pow(t)
                    graphicMagnitudeDb(g, frequency, sampleRate, trim)
                }
            }
            return FloatArray(count) { index ->
                val t = index.toFloat() / (count - 1).toFloat()
                val frequency = minHz * (maxHz / minHz).pow(t)
                soundIntelligenceResponseDb(clean, frequency, sampleRate)
            }
        }

        /** Log-spaced response preview of parametric filters + preamps/headroom. */
        fun parametricPreviewResponse(
            settings: ParametricSettings,
            pointCount: Int = 128,
            minHz: Float = 20f,
            maxHz: Float = 20_000f,
            sampleRate: Int = PREVIEW_SAMPLE_RATE,
        ): FloatArray {
            val count = pointCount.coerceAtLeast(2)
            val headroom = computeAutoHeadroom(settings, sampleRate)
            return FloatArray(count) { index ->
                val t = index.toFloat() / (count - 1).toFloat()
                val frequency = minHz * (maxHz / minHz).pow(t)
                (parametricFiltersResponseDb(settings.filters, frequency, sampleRate) +
                    headroom.totalPreampDb).coerceIn(-48.0, 48.0).toFloat()
            }
        }
    }
}
