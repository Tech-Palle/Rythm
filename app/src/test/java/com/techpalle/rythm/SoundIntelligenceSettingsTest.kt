package com.techpalle.rythm

import com.techpalle.rythm.domain.BiquadCoefficients
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceCodec
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.domain.parametricResponsePeakDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

class SoundIntelligenceSettingsTest {

    @Test
    fun `migration from v1 legacy equalizer JSON preserves graphic settings`() {
        val legacy = EqualizerSettings(
            enabled = false,
            bands = List(10) { 3.5f },
            preset = EqPreset.CUSTOM,
            bassBoost = 70f,
            soundstageWidth = 80f,
            preampDb = -2f,
            limiterEnabled = false,
        )
        val raw = kotlinx.serialization.json.Json.encodeToString(
            EqualizerSettings.serializer(),
            legacy,
        )
        val migrated = SoundIntelligenceCodec.migrateLegacyGraphic(raw)
        assertEquals(3, migrated.schemaVersion)
        // Old 20 % neutral width maps to 0 (no effect); 80 % keeps the extra
        // amount proportionally above the old neutral point (60/80 * 100 = 75).
        assertEquals(legacy.copy(soundstageWidth = 75f), migrated.graphic)
        assertEquals(EqMode.GRAPHIC, migrated.activeMode)
        assertEquals(ParametricSettings.defaultFilters(), migrated.parametric.filters)
        assertEquals(0f, migrated.parametric.profilePreampDb, 0.001f)
        assertFalse(migrated.enabled)
    }

    @Test
    fun `v2 settings round trip keeps both modes and attribution`() {
        val settings = SoundIntelligenceSettings(
            activeMode = EqMode.PARAMETRIC,
            enabled = true,
            abBypass = true,
            graphic = EqualizerSettings().selectPreset(EqPreset.WARM_STUDIO),
            parametric = ParametricSettings(
                filters = listOf(
                    ParametricFilter(true, ParametricFilterType.HIGH_SHELF, 8000f, 3.5f, 0.71f, "Air"),
                ),
                profilePreampDb = -5.5f,
                userPreampDb = 1.5f,
                profileName = "Headphone X",
                profileSource = "Headphone X ParametricEQ.txt",
            ),
        )
        val decoded = SoundIntelligenceCodec.decode(SoundIntelligenceCodec.encode(settings))
        assertEquals(EqMode.PARAMETRIC, decoded.activeMode)
        assertTrue(decoded.abBypass)
        assertEquals(EqPreset.WARM_STUDIO, decoded.graphic.preset)
        assertEquals(1, decoded.parametric.filters.size)
        assertEquals("Air", decoded.parametric.filters[0].label)
        assertEquals(-5.5f, decoded.parametric.profilePreampDb, 0.001f)
        assertEquals(1.5f, decoded.parametric.userPreampDb, 0.001f)
        assertEquals("Headphone X", decoded.parametric.profileName)
        assertEquals("Headphone X ParametricEQ.txt", decoded.parametric.profileSource)
    }

    @Test
    fun `corrupt missing or future schema data falls back safely`() {
        assertEquals(SoundIntelligenceSettings.DEFAULT, SoundIntelligenceCodec.decode(null))
        assertEquals(SoundIntelligenceSettings.DEFAULT, SoundIntelligenceCodec.decode(""))
        assertEquals(SoundIntelligenceSettings.DEFAULT, SoundIntelligenceCodec.decode("{not json"))
        assertEquals(SoundIntelligenceSettings.DEFAULT, SoundIntelligenceCodec.decode("[]"))
        assertEquals(
            SoundIntelligenceSettings.DEFAULT,
            SoundIntelligenceCodec.decode("""{"schemaVersion":99,"enabled":false}"""),
        )
        assertEquals(
            SoundIntelligenceSettings.DEFAULT.graphic,
            SoundIntelligenceCodec.decode("""{"enabled":"banana","bands":[null,NaN]}""").graphic,
        )
    }

    @Test
    fun `switching modes never destroys the other mode settings`() {
        val graphic = EqualizerSettings().selectPreset(EqPreset.WARM_STUDIO)
        val parametric = ParametricSettings(
            filters = listOf(ParametricFilter(gainDb = -4f, frequencyHz = 120f)),
            profilePreampDb = -3f,
        )
        val state = SoundIntelligenceSettings(
            graphic = graphic,
            parametric = parametric,
        ).withMode(EqMode.PARAMETRIC)
        assertEquals(EqMode.PARAMETRIC, state.activeMode)
        assertEquals(graphic, state.graphic)
        assertEquals(parametric, state.parametric)
        val back = state.withMode(EqMode.GRAPHIC)
        assertEquals(EqPreset.WARM_STUDIO, back.graphic.preset)
        assertEquals(-3f, back.parametric.profilePreampDb, 0.001f)
    }

    @Test
    fun `filters clamp frequency gain and Q and cap at ten`() {
        val bad = ParametricFilter(
            enabled = true,
            type = ParametricFilterType.PEAKING,
            frequencyHz = Float.NaN,
            gainDb = 99f,
            q = Float.POSITIVE_INFINITY,
        ).normalized()
        assertEquals(1000f, bad.frequencyHz, 0.001f)
        assertEquals(12f, bad.gainDb, 0.001f)
        assertEquals(ParametricFilter.DEFAULT_Q, bad.q, 0.001f)
        assertEquals(20f, ParametricFilter.normalizeFrequency(1f), 0.001f)
        assertEquals(20_000f, ParametricFilter.normalizeFrequency(50_000f), 0.001f)
        assertEquals(0.1f, ParametricFilter.normalizeQ(-2f), 0.001f)
        // Q range is 0.1..30 so AutoEq notch Q=30 survives import unchanged (F-09).
        assertEquals(30f, ParametricFilter.normalizeQ(30f), 0.001f)
        assertEquals(30f, ParametricFilter.normalizeQ(99f), 0.001f)
        assertEquals(30f, ParametricFilter.NOTCH_DEFAULT_Q, 0.001f)
        val notch = ParametricFilter(true, ParametricFilterType.NOTCH, 1000f, 0f, 30f).normalized()
        assertEquals(30f, notch.q, 0.001f)
        assertEquals(30f, ParametricSettings(filters = listOf(notch)).normalized().filters[0].q, 0.001f)
        assertEquals(-12f, ParametricFilter.normalizeGain(-99f), 0.001f)
        assertEquals(12f, ParametricFilter.normalizeGain(99f), 0.001f)

        var many = ParametricSettings(filters = emptyList())
        repeat(25) { many = many.addFilter() }
        assertEquals(10, many.filters.size)
        assertEquals(19_845f, ParametricFilter.effectiveFrequency(20_000f, 44_100), 1f)
        assertEquals(20_000f, ParametricFilter.effectiveFrequency(20_000f, 96_000), 1f)
    }

    @Test
    fun `headroom uses dense grid peak and is not double-applied to profile preamp`() {
        val settings = ParametricSettings(
            filters = listOf(
                ParametricFilter(true, ParametricFilterType.PEAKING, 1000f, 10f, 3f),
                ParametricFilter(true, ParametricFilterType.LOW_SHELF, 100f, 8f, 0.71f),
                ParametricFilter(true, ParametricFilterType.HIGH_SHELF, 8000f, 8f, 0.71f),
            ),
            profilePreampDb = -6f,
            userPreampDb = 0f,
            autoHeadroomEnabled = true,
        )
        val peak = parametricResponsePeakDb(settings, 48_000)
        assertTrue("dense grid peak should exceed single filter gain", peak > 10f)
        val headroom = computeAutoHeadroom(settings, 48_000)
        assertEquals(-6f, headroom.profilePreampDb, 0.001f)
        assertEquals(0f, headroom.userPreampDb, 0.001f)
        // Automatic headroom covers only the remaining overshoot after -6 dB.
        assertEquals(-(peak - 6f), headroom.autoHeadroomDb, 0.05f)
        assertEquals(-6f + headroom.autoHeadroomDb, headroom.totalPreampDb, 0.05f)
        assertTrue(headroom.combinedPeakDb <= 0.05f)
        // Changing the profile preamp by -1 dB must change auto headroom by +1 dB.
        val morePreamp = computeAutoHeadroom(settings.copy(profilePreampDb = -7f), 48_000)
        assertEquals(headroom.autoHeadroomDb + 1f, morePreamp.autoHeadroomDb, 0.05f)
        // An extra 1 dB of profile preamp does NOT change the total preamp:
        // automatic headroom gives exactly that 1 dB back.
        assertEquals(headroom.totalPreampDb, morePreamp.totalPreampDb, 0.05f)
        assertFalse(headroom.clipWarning)
    }

    @Test
    fun `user preamp and profile preamp stay separate and clip warning triggers`() {
        val settings = ParametricSettings(
            filters = ParametricSettings.defaultFilters(),
            profilePreampDb = -4f,
            userPreampDb = 3f,
        )
        val headroom = computeAutoHeadroom(settings, 48_000)
        assertEquals(-4f, headroom.profilePreampDb, 0.001f)
        assertEquals(3f, headroom.userPreampDb, 0.001f)
        assertEquals(0f, headroom.autoHeadroomDb, 0.05f)
        assertEquals(-1f, headroom.totalPreampDb, 0.05f)
        assertFalse(headroom.clipWarning)

        // Safety headroom is always on and lowers excessive preamp to 0 dBFS.
        assertTrue(ParametricSettings().autoHeadroomEnabled)
        assertTrue(ParametricSettings(autoHeadroomEnabled = false).normalized().autoHeadroomEnabled)
        val hot = settings.copy(profilePreampDb = 12f, userPreampDb = 12f)
        val hotHeadroom = computeAutoHeadroom(hot, 48_000)
        assertEquals(-24f, hotHeadroom.autoHeadroomDb, 0.05f)
        assertEquals(0f, hotHeadroom.totalPreampDb, 0.05f)
        // At the safety floor the warning reports that headroom is exhausted.
        assertTrue(hotHeadroom.clipWarning)

        // User preamp accepts the full -24..+12 dB range.
        val positive = ParametricSettings(userPreampDb = 12f).normalized()
        assertEquals(12f, positive.userPreampDb, 0.001f)
        val positiveHeadroom = computeAutoHeadroom(positive, 48_000)
        assertEquals(-12f, positiveHeadroom.autoHeadroomDb, 0.05f)
        assertEquals(0f, positiveHeadroom.totalPreampDb, 0.05f)
        assertEquals(-24f, ParametricSettings(userPreampDb = -99f).normalized().userPreampDb, 0.001f)
    }

    @Test
    fun `biquad coefficients match RBJ cookbook formulas for every type`() {
        fun rbjExpected(type: ParametricFilterType, f: Float, gainDb: Float, q: Float, fs: Int): BiquadCoefficients {
            val w0 = 2.0 * kotlin.math.PI * f / fs
            val c = kotlin.math.cos(w0)
            val s = kotlin.math.sin(w0)
            val a = 10.0.pow(gainDb.toDouble() / 40.0)
            val alpha = s / (2.0 * q)
            val q6 = when (type) {
                ParametricFilterType.PEAKING -> doubleArrayOf(
                    1 + alpha * a, -2 * c, 1 - alpha * a,
                    1 + alpha / a, -2 * c, 1 - alpha / a,
                )
                ParametricFilterType.LOW_SHELF -> {
                    val al = s / 2.0 * kotlin.math.sqrt((a + 1 / a) + 2.0)
                    val t = 2 * kotlin.math.sqrt(a) * al
                    doubleArrayOf(
                        a * ((a + 1) - (a - 1) * c + t), 2 * a * ((a - 1) - (a + 1) * c),
                        a * ((a + 1) - (a - 1) * c - t),
                        (a + 1) + (a - 1) * c + t, -2 * ((a - 1) + (a + 1) * c),
                        (a + 1) + (a - 1) * c - t,
                    )
                }
                ParametricFilterType.HIGH_SHELF -> {
                    val al = s / 2.0 * kotlin.math.sqrt((a + 1 / a) + 2.0)
                    val t = 2 * kotlin.math.sqrt(a) * al
                    doubleArrayOf(
                        a * ((a + 1) + (a - 1) * c + t), -2 * a * ((a - 1) + (a + 1) * c),
                        a * ((a + 1) + (a - 1) * c - t),
                        (a + 1) - (a - 1) * c + t, 2 * ((a - 1) - (a + 1) * c),
                        (a + 1) - (a - 1) * c - t,
                    )
                }
                ParametricFilterType.NOTCH -> doubleArrayOf(1.0, -2 * c, 1.0, 1 + alpha, -2 * c, 1 - alpha)
            }
            return BiquadCoefficients(
                (q6[0] / q6[3]).toFloat(), (q6[1] / q6[3]).toFloat(), (q6[2] / q6[3]).toFloat(),
                (q6[4] / q6[3]).toFloat(), (q6[5] / q6[3]).toFloat(),
            )
        }

        for (fs in listOf(44_100, 48_000, 96_000)) {
            for (type in ParametricFilterType.entries) {
                val filter = ParametricFilter(true, type, 1000f, 6f, 1.2f)
                val actual = BiquadCoefficients.forFilter(filter, fs)
                val expected = rbjExpected(type, 1000f, 6f, 1.2f, fs)
                assertEquals("$type b0 @$fs", expected.b0, actual.b0, 1e-5f)
                assertEquals("$type b1 @$fs", expected.b1, actual.b1, 1e-5f)
                assertEquals("$type b2 @$fs", expected.b2, actual.b2, 1e-5f)
                assertEquals("$type a1 @$fs", expected.a1, actual.a1, 1e-5f)
                assertEquals("$type a2 @$fs", expected.a2, actual.a2, 1e-5f)
                assertTrue(actual.isStable)
            }
        }
        // Notch gain field does not affect coefficients.
        val notchA = BiquadCoefficients.forFilter(ParametricFilter(type = ParametricFilterType.NOTCH, gainDb = 15f), 48_000)
        val notchB = BiquadCoefficients.forFilter(ParametricFilter(type = ParametricFilterType.NOTCH, gainDb = -15f), 48_000)
        assertEquals(0f, abs(notchA.b0 - notchB.b0), 1e-7f)
        assertNotNull(BiquadCoefficients.IDENTITY)
    }

    @Test
    fun `always-on limiter defaults off and keeps the bypass contract`() {
        val defaults = SoundIntelligenceSettings.DEFAULT
        assertFalse(defaults.alwaysOnLimiter)
        // Master off + always-on off: raw bypass, limiter does not run.
        val off = SoundIntelligenceSettings(
            enabled = false,
            graphic = EqualizerSettings(limiterEnabled = true),
        )
        assertTrue(off.isBypassTarget())
        assertFalse(off.effectiveLimiterEnabled())
        // Master off + always-on on: limiter runs on the dry signal.
        val safe = off.copy(alwaysOnLimiter = true)
        assertTrue(safe.effectiveLimiterEnabled())
        assertFalse(safe.isBypassTarget())
        // Limiter switch off always disables the limiter.
        val switchOff = safe.withGraphic { it.withLimiterEnabled(false) }
        assertFalse(switchOff.effectiveLimiterEnabled())
        assertTrue(switchOff.isBypassTarget())
        // Master on: limiter follows the normal limiter switch.
        val on = off.withEnabled(true)
        assertTrue(on.effectiveLimiterEnabled())
        assertFalse(on.isBypassTarget())
    }

    @Test
    fun `always-on limiter persists and old json without the key defaults off`() {
        val saved = SoundIntelligenceSettings(enabled = false, alwaysOnLimiter = true)
        val decoded = SoundIntelligenceCodec.decode(SoundIntelligenceCodec.encode(saved))
        assertTrue(decoded.alwaysOnLimiter)
        val legacy = SoundIntelligenceCodec.decode(
            """{"schemaVersion":3,"enabled":true,"activeMode":"GRAPHIC"}""",
        )
        assertFalse(legacy.alwaysOnLimiter)
    }
}
