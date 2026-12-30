package com.techpalle.rythm.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * RBJ Audio EQ Cookbook biquad coefficients, normalized so a0 = 1.
 * Shared by the real-time DSP and by the frequency-response graph and
 * automatic headroom calculation, so the preview uses the exact DSP math.
 */
data class BiquadCoefficients(
    val b0: Float = 1f,
    val b1: Float = 0f,
    val b2: Float = 0f,
    val a1: Float = 0f,
    val a2: Float = 0f,
) {
    val isStable: Boolean
        get() = b0.isFinite() && b1.isFinite() && b2.isFinite() && a1.isFinite() && a2.isFinite() &&
            kotlin.math.abs(a2) < 1f

    companion object {
        val IDENTITY = BiquadCoefficients()

        fun forFilter(
            filter: ParametricFilter,
            sampleRate: Int,
        ): BiquadCoefficients {
            val clean = filter.normalized()
            val fs = sampleRate.coerceAtLeast(8_000).toDouble()
            val f = ParametricFilter.effectiveFrequency(clean.frequencyHz, sampleRate).toDouble()
            val q = clean.q.toDouble().coerceIn(ParametricFilter.MIN_Q.toDouble(), ParametricFilter.MAX_Q.toDouble())
            val gainDb = if (clean.type == ParametricFilterType.NOTCH) {
                0.0
            } else {
                clean.gainDb.toDouble().coerceIn(
                    ParametricFilter.MIN_GAIN_DB.toDouble(),
                    ParametricFilter.MAX_GAIN_DB.toDouble(),
                )
            }
            val w0 = 2.0 * PI * f / fs
            if (w0 <= 0.0 || w0 >= PI) return IDENTITY
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val a = 10.0.pow(gainDb / 40.0)
            val alpha = sinW0 / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val (b0, b1, b2, a0, a1, a2) = when (clean.type) {
                ParametricFilterType.PEAKING -> {
                    val b0 = 1.0 + alpha * a
                    val b1 = -2.0 * cosW0
                    val b2 = 1.0 - alpha * a
                    val a0 = 1.0 + alpha / a
                    val a1 = -2.0 * cosW0
                    val a2 = 1.0 - alpha / a
                    Quint(b0, b1, b2, a0, a1, a2)
                }
                ParametricFilterType.LOW_SHELF -> {
                    // RBJ low shelf with slope S = 1.
                    val shelfAlpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * 1.0 + 2.0)
                    val t = 2.0 * sqrt(a) * shelfAlpha
                    Quint(
                        a * ((a + 1.0) - (a - 1.0) * cosW0 + t),
                        2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0),
                        a * ((a + 1.0) - (a - 1.0) * cosW0 - t),
                        (a + 1.0) + (a - 1.0) * cosW0 + t,
                        -2.0 * ((a - 1.0) + (a + 1.0) * cosW0),
                        (a + 1.0) + (a - 1.0) * cosW0 - t,
                    )
                }
                ParametricFilterType.HIGH_SHELF -> {
                    val shelfAlpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * 1.0 + 2.0)
                    val t = 2.0 * sqrt(a) * shelfAlpha
                    Quint(
                        a * ((a + 1.0) + (a - 1.0) * cosW0 + t),
                        -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0),
                        a * ((a + 1.0) + (a - 1.0) * cosW0 - t),
                        (a + 1.0) - (a - 1.0) * cosW0 + t,
                        2.0 * ((a - 1.0) - (a + 1.0) * cosW0),
                        (a + 1.0) - (a - 1.0) * cosW0 - t,
                    )
                }
                ParametricFilterType.NOTCH -> Quint(
                    1.0,
                    -2.0 * cosW0,
                    1.0,
                    1.0 + alpha,
                    -2.0 * cosW0,
                    1.0 - alpha,
                )
            }
            if (a0 <= 1e-9 || !a0.isFinite()) return IDENTITY
            val coeff = BiquadCoefficients(
                b0 = (b0 / a0).toFloat(),
                b1 = (b1 / a0).toFloat(),
                b2 = (b2 / a0).toFloat(),
                a1 = (a1 / a0).toFloat(),
                a2 = (a2 / a0).toFloat(),
            )
            return if (coeff.isStable) coeff else IDENTITY
        }

        /** Magnitude response in dB of one normalized biquad at [frequency] Hz. */
        fun magnitudeDb(coeff: BiquadCoefficients, frequency: Float, sampleRate: Int): Double {
            val fs = sampleRate.coerceAtLeast(8_000).toDouble()
            val f = frequency.coerceIn(1f, (fs * 0.5).toFloat()).toDouble()
            val w = 2.0 * PI * f / fs
            val cosW = cos(w)
            val sinW = sin(w)
            // Double-angle identities avoid two extra trig calls per point.
            val cos2W = 2.0 * cosW * cosW - 1.0
            val sin2W = 2.0 * sinW * cosW
            val numRe = coeff.b0 + coeff.b1 * cosW + coeff.b2 * cos2W
            val numIm = -(coeff.b1 * sinW + coeff.b2 * sin2W)
            val denRe = 1.0 + coeff.a1 * cosW + coeff.a2 * cos2W
            val denIm = -(coeff.a1 * sinW + coeff.a2 * sin2W)
            val mag = sqrt((numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm))
            return 20.0 * log10(mag.coerceAtLeast(1e-9))
        }
    }

    private data class Quint(val b0: Double, val b1: Double, val b2: Double, val a0: Double, val a1: Double, val a2: Double)
}

/** Combined magnitude response of all enabled parametric filters (dB, preamps excluded). */
fun parametricFiltersResponseDb(
    filters: List<ParametricFilter>,
    frequency: Float,
    sampleRate: Int,
): Double {
    var total = 0.0
    for (filter in filters) {
        if (!filter.enabled) continue
        if (filter.type == ParametricFilterType.NOTCH) {
            // Notch gain must be evaluated from its coefficients, not its gain field.
            total += BiquadCoefficients.magnitudeDb(BiquadCoefficients.forFilter(filter, sampleRate), frequency, sampleRate)
        } else if (kotlin.math.abs(filter.gainDb) < 0.001f && filter.type == ParametricFilterType.PEAKING) {
            continue
        } else {
            total += BiquadCoefficients.magnitudeDb(BiquadCoefficients.forFilter(filter, sampleRate), frequency, sampleRate)
        }
    }
    return total
}

/**
 * Dense logarithmic-grid peak of the combined filter response, including
 * shelves and overlapping neighbours. 2048 points from 20 Hz to the Nyquist
 * clamp, evaluated from the same coefficients as the DSP.
 */
fun parametricResponsePeakDb(settings: ParametricSettings, sampleRate: Int): Float {
    val clean = settings.normalized()
    val fs = sampleRate.coerceAtLeast(8_000)
    val maxHz = minOf(ParametricFilter.MAX_FREQUENCY_HZ, fs * ParametricFilter.NYQUIST_FRACTION)
    if (maxHz <= ParametricFilter.MIN_FREQUENCY_HZ) return 0f
    // Coefficients do not depend on the evaluation frequency: build them once
    // instead of on every grid point.
    val active = ArrayList<BiquadCoefficients>(clean.filters.size)
    for (filter in clean.filters) {
        if (!filter.enabled) continue
        if (filter.type == ParametricFilterType.PEAKING && kotlin.math.abs(filter.gainDb) < 0.001f) continue
        active += BiquadCoefficients.forFilter(filter, sampleRate)
    }
    if (active.isEmpty()) return 0f
    val ratio = maxHz.toDouble() / ParametricFilter.MIN_FREQUENCY_HZ.toDouble()
    var peak = Double.NEGATIVE_INFINITY
    for (i in 0 until ParametricSettings.HEADROOM_GRID_POINTS) {
        val t = i.toDouble() / (ParametricSettings.HEADROOM_GRID_POINTS - 1).toDouble()
        val hz = (ParametricFilter.MIN_FREQUENCY_HZ.toDouble() * ratio.pow(t)).toFloat()
        var db = 0.0
        for (coeff in active) {
            db += BiquadCoefficients.magnitudeDb(coeff, hz, fs)
        }
        if (db.isFinite() && db > peak) peak = db
    }
    return if (peak.isFinite()) peak.coerceIn(-48.0, 48.0).toFloat() else 0f
}

/**
 * Automatic safety headroom. When enabled, only adds the attenuation still
 * required after the imported profile preamp and the user's manual preamp, so
 * an AutoEq profile's own preamp is never applied twice. When disabled (the
 * default), automatic attenuation is zero and the user's preamp is applied as
 * set; the clip warning still reports risk on loud material.
 */
fun computeAutoHeadroom(
    settings: ParametricSettings,
    sampleRate: Int,
    peakResponseDb: Float = parametricResponsePeakDb(settings, sampleRate),
): AutoHeadroom {
    val clean = settings.normalized()
    val profile = clean.profilePreampDb
    val user = clean.userPreampDb
    val beforeAuto = peakResponseDb + profile + user
    val auto = if (clean.autoHeadroomEnabled && beforeAuto > 0f) {
        (-beforeAuto).coerceAtLeast(ParametricSettings.HEADROOM_MIN_DB)
    } else {
        0f
    }
    val total = profile + user + auto
    val combined = peakResponseDb + total
    val headroomAtLimit = clean.autoHeadroomEnabled &&
        beforeAuto >= -ParametricSettings.HEADROOM_MIN_DB - 0.01f
    return AutoHeadroom(
        peakResponseDb = peakResponseDb,
        profilePreampDb = profile,
        userPreampDb = user,
        autoHeadroomDb = auto,
        totalPreampDb = total,
        combinedPeakDb = combined,
        clipWarning = headroomAtLimit || combined > ParametricSettings.CLIP_WARNING_THRESHOLD_DB,
    )
}
