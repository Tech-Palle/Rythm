package com.techpalle.rythm

import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricProfile
import com.techpalle.rythm.domain.ParametricProfileCodec
import com.techpalle.rythm.domain.ParametricSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParametricProfileCodecTest {

    private val autoEq = """
        Preamp: -6.2 dB
        Filter 1: ON LSC Fc 105 Hz Gain -3.2 dB Q 0.70
        Filter 2: ON PK Fc 2448 Hz Gain 6.9 dB Q 2.46
        Filter 3: OFF PK Fc 173 Hz Gain -5.6 dB Q 0.96
        Filter 4: ON HSC Fc 8000 Hz Gain 2.1 dB Q 0.71
        Filter 5: ON NO Fc 1200 Hz Q 8
    """.trimIndent()

    @Test
    fun `valid AutoEq profile parses preamp filters enabled flags and attribution`() {
        val result = ParametricProfileCodec.parse(autoEq, "Headphone ParametricEQ.txt")
        assertTrue(result.succeeded)
        assertNull(result.error)
        val profile = result.profile!!
        assertEquals(-6.2f, profile.settings.profilePreampDb, 0.01f)
        assertEquals("Headphone", profile.name)
        assertEquals("Headphone ParametricEQ.txt", profile.profileSource())
        assertEquals(5, profile.settings.filters.size)
        assertEquals(ParametricFilterType.LOW_SHELF, profile.settings.filters[0].type)
        assertEquals(105f, profile.settings.filters[0].frequencyHz, 0.01f)
        assertEquals(-3.2f, profile.settings.filters[0].gainDb, 0.01f)
        assertEquals(0.70f, profile.settings.filters[0].q, 0.01f)
        assertTrue(profile.settings.filters[0].enabled)
        assertFalse(profile.settings.filters[2].enabled)
        assertEquals(ParametricFilterType.HIGH_SHELF, profile.settings.filters[3].type)
        assertEquals(ParametricFilterType.NOTCH, profile.settings.filters[4].type)
        assertEquals(8f, profile.settings.filters[4].q, 0.01f)
        // Safety headroom is always on in imported profiles.
        assertTrue(profile.settings.autoHeadroomEnabled)
    }

    @Test
    fun `malformed unknown types NaN huge files and line counts are handled`() {
        // Unsupported filter types, out-of-range values and too many filters
        // are rejected with a clear error and no profile.
        val unknown = ParametricProfileCodec.parse(
            "Preamp: -2 dB\nFilter 1: ON AP Fc 1000 Hz Q 1.0\nFilter 2: ON PK Fc 500 Hz Gain 1 dB Q 1.0",
            "weird.txt",
        )
        assertFalse(unknown.succeeded)
        assertNull(unknown.profile)
        assertNotNull(unknown.error)

        val invalidType = ParametricProfileCodec.parse(
            "Preamp: -2 dB\nFilter 1: ON AP Fc 1000 Hz Q 1.0",
            "type.txt",
        )
        assertFalse(invalidType.succeeded)
        assertNull(invalidType.profile)

        val nan = ParametricProfileCodec.parse(
            "Preamp: NaN dB\nFilter 1: ON PK Fc NaN Hz Gain 3 dB Q 1.0",
            "nan.txt",
        )
        // Non-finite lines are rejected rather than clamped into bogus values.
        assertFalse(nan.succeeded)
        assertNotNull(nan.error)

        val outOfRange = ParametricProfileCodec.parse(
            "Preamp: -99 dB\nFilter 1: ON PK Fc 90000 Hz Gain 40 dB Q 99",
            "extreme.txt",
        )
        assertFalse(outOfRange.succeeded)
        assertNull(outOfRange.profile)
        assertNotNull(outOfRange.error)
        assertFalse(
            ParametricProfileCodec.parse(
                "Filter 1: ON PK Fc 1000 Hz Gain 40 dB Q 1.0",
                "gain.txt",
            ).succeeded,
        )
        assertFalse(
            ParametricProfileCodec.parse(
                "Filter 1: ON PK Fc 10 Hz Gain 1 dB Q 1.0",
                "freq.txt",
            ).succeeded,
        )
        assertFalse(
            ParametricProfileCodec.parse(
                "Filter 1: ON PK Fc 1000 Hz Gain 1 dB Q 40",
                "q.txt",
            ).succeeded,
        )
        assertFalse(
            ParametricProfileCodec.parse(
                "Preamp: -30 dB\nFilter 1: ON PK Fc 1000 Hz Gain 1 dB Q 1.0",
                "preamp.txt",
            ).succeeded,
        )
        // Duplicate indices are rejected.
        assertFalse(
            ParametricProfileCodec.parse(
                "Filter 1: ON PK Fc 1000 Hz Gain 1 dB Q 1.0\nFilter 1: ON PK Fc 2000 Hz Gain 2 dB Q 1.0",
                "dup.txt",
            ).succeeded,
        )

        val huge = ParametricProfileCodec.parse("Preamp: -1 dB\n" + "x".repeat(ParametricProfileCodec.MAX_FILE_BYTES), "huge.txt")
        assertFalse(huge.succeeded)
        assertNotNull(huge.error)

        val manyLines = buildString {
            append("Preamp: -1 dB\n")
            repeat(ParametricProfileCodec.MAX_LINES + 2) { append("# comment\n") }
        }
        assertFalse(ParametricProfileCodec.parse(manyLines, "many.txt").succeeded)

        assertFalse(ParametricProfileCodec.parse("", "empty.txt").succeeded)
        assertFalse(ParametricProfileCodec.parse("gibberish here", "bad.txt").succeeded)

        val tooManyFilters = buildString {
            append("Preamp: -1 dB\n")
            repeat(20) { append("Filter ${it + 1}: ON PK Fc 1000 Hz Gain 1 dB Q 1.0\n") }
        }
        val capped = ParametricProfileCodec.parse(tooManyFilters, "many-filters.txt")
        assertFalse(capped.succeeded)
        assertNull(capped.profile)
        assertNotNull(capped.error)
        // Exactly the maximum of 10 filters succeeds.
        val ten = buildString {
            append("Preamp: -1 dB\n")
            repeat(ParametricSettings.MAX_FILTER_COUNT) {
                append("Filter ${it + 1}: ON PK Fc 1000 Hz Gain 1 dB Q 1.0\n")
            }
        }
        val tenResult = ParametricProfileCodec.parse(ten, "ten.txt")
        assertTrue(tenResult.succeeded)
        assertEquals(10, tenResult.profile!!.settings.filters.size)
    }

    @Test
    fun `json export and import round trip with attribution`() {
        val profile = ParametricProfile(
            name = "My buds",
            source = "My buds ParametricEQ.txt",
            settings = ParametricSettings(
                filters = listOf(
                    com.techpalle.rythm.domain.ParametricFilter(
                        true,
                        ParametricFilterType.LOW_SHELF,
                        120f,
                        4f,
                        0.71f,
                        "Bass",
                    ),
                ),
                profilePreampDb = -4.5f,
                userPreampDb = 1f,
                profileName = "My buds",
                profileSource = "My buds ParametricEQ.txt",
            ),
        )
        val json = ParametricProfileCodec.exportJson(profile)
        val result = ParametricProfileCodec.parse(json, "export.json")
        // JSON with invalid ranges or unknown types is rejected.
        assertFalse(
            ParametricProfileCodec.parse(
                """{"schemaVersion":1,"name":"Bad","settings":{"filters":[{"type":"UNKNOWN","frequencyHz":1000,"gainDb":1,"q":1}]}}""",
                "bad-type.json",
            ).succeeded,
        )
        assertFalse(
            ParametricProfileCodec.parse(
                """{"schemaVersion":1,"name":"Bad","settings":{"filters":[{"type":"PEAKING","frequencyHz":1000,"gainDb":99,"q":1}]}}""",
                "bad-gain.json",
            ).succeeded,
        )
        assertTrue(result.succeeded)
        assertEquals("My buds", result.profile!!.name)
        assertEquals("My buds ParametricEQ.txt", result.profile!!.settings.profileSource)
        assertEquals(-4.5f, result.profile!!.settings.profilePreampDb, 0.01f)
        assertEquals(1f, result.profile!!.settings.userPreampDb, 0.01f)
        assertEquals("Bass", result.profile!!.settings.filters[0].label)
        assertFalse(ParametricProfileCodec.parse("""{"schemaVersion":99}""", "future.json").succeeded)
        assertFalse(ParametricProfileCodec.parse("""{"schemaVersion":1,"name":123}""", "bad.json").succeeded)
    }

    private fun ParametricProfile.profileSource(): String? = settings.profileSource
}
