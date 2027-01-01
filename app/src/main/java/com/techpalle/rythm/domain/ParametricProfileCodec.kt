package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/** Attribution and settings of an imported or exported parametric profile. */
@Serializable
data class ParametricProfile(
    val name: String,
    val source: String,
    val settings: ParametricSettings,
)

@Serializable
data class ExportedParametricProfile(
    val schemaVersion: Int = 1,
    val name: String,
    val source: String,
    val settings: ParametricSettings,
)

data class ProfileImportResult(
    val profile: ParametricProfile? = null,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
) {
    val succeeded: Boolean get() = profile != null && error == null
}

/**
 * Untrusted-file parser for AutoEq `ParametricEQ.txt` (Equalizer APO text)
 * and Rythm's own parametric JSON. No network, no filesystem access; the UI
 * supplies the text and enforces the byte/line caps alongside these limits.
 */
object ParametricProfileCodec {
    const val MAX_FILE_BYTES = 256 * 1024
    const val MAX_LINES = 512
    const val CURRENT_EXPORT_SCHEMA = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val preampRegex = Regex(
        """(?i)^\s*Preamp\s*:\s*([+-]?\d*\.?\d+)\s*dB\s*$""",
    )
    private val filterRegex = Regex(
        """(?i)^\s*Filter\s+(\d+)\s*:\s*(ON|OFF)\s+([A-Z]+)\s+Fc\s+([+-]?\d*\.?\d+)\s*Hz(?:\s+Gain\s+([+-]?\d*\.?\d+)\s*dB)?(?:\s+Q\s+([+-]?\d*\.?\d+))?\s*$""",
    )

    fun parse(text: String, sourceName: String): ProfileImportResult {
        if (text.isEmpty()) return ProfileImportResult(error = "Empty file")
        if (text.length > MAX_FILE_BYTES) return ProfileImportResult(error = "File too large")
        val lines = text.lineSequence().take(MAX_LINES + 1).toList()
        if (lines.size > MAX_LINES) return ProfileImportResult(error = "Too many lines")

        val trimmed = text.trim()
        return if (trimmed.startsWith("{")) parseJson(trimmed, sourceName) else parseAutoEq(lines, sourceName)
    }

    private fun parseAutoEq(lines: List<String>, sourceName: String): ProfileImportResult {
        val warnings = ArrayList<String>()
        var profilePreamp = 0f
        val filters = ArrayList<ParametricFilter>()
        val seenIndices = HashSet<Int>()
        var preampCount = 0

        for ((lineNumber, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            val lineNo = lineNumber + 1
            if (line.contains("NaN", ignoreCase = true) || line.contains("Inf", ignoreCase = true)) {
                return ProfileImportResult(error = "Line $lineNo: non-finite numeric value")
            }
            val preampMatch = preampRegex.matchEntire(line)
            if (preampMatch != null) {
                val value = preampMatch.groupValues[1].toFloatOrNull()
                    ?: return ProfileImportResult(error = "Line $lineNo: invalid Preamp value")
                if (!value.isFinite() || value < ParametricSettings.PROFILE_PREAMP_MIN_DB ||
                    value > ParametricSettings.PROFILE_PREAMP_MAX_DB
                ) {
                    return ProfileImportResult(
                        error = "Line $lineNo: Preamp must be ${ParametricSettings.PROFILE_PREAMP_MIN_DB.toInt()} to +${ParametricSettings.PROFILE_PREAMP_MAX_DB.toInt()} dB",
                    )
                }
                preampCount++
                profilePreamp = ParametricSettings.normalizePreamp(
                    value,
                    ParametricSettings.PROFILE_PREAMP_MIN_DB,
                    ParametricSettings.PROFILE_PREAMP_MAX_DB,
                )
                continue
            }
            val match = filterRegex.matchEntire(line)
                ?: return ProfileImportResult(
                    error = "Line $lineNo: invalid or unsupported filter syntax",
                )
            val index = match.groupValues[1].toIntOrNull()
                ?: return ProfileImportResult(error = "Line $lineNo: invalid filter number")
            val enabled = match.groupValues[2].equals("ON", ignoreCase = true)
            val type = mapType(match.groupValues[3])
                ?: return ProfileImportResult(
                    error = "Line $lineNo: unsupported filter type '${match.groupValues[3]}'",
                )
            if (!seenIndices.add(index)) {
                return ProfileImportResult(error = "Line $lineNo: duplicate filter $index")
            }
            if (filters.size >= ParametricSettings.MAX_FILTER_COUNT) {
                return ProfileImportResult(
                    error = "Line $lineNo: maximum of ${ParametricSettings.MAX_FILTER_COUNT} filters exceeded",
                )
            }
            val freq = match.groupValues[4].toFloatOrNull()
                ?: return ProfileImportResult(error = "Line $lineNo: missing frequency")
            val gain = match.groupValues[5].toFloatOrNull() ?: 0f
            val q = match.groupValues[6].toFloatOrNull()
                ?: if (type == ParametricFilterType.NOTCH) ParametricFilter.NOTCH_DEFAULT_Q else ParametricFilter.DEFAULT_Q
            if (!freq.isFinite() || freq < ParametricFilter.MIN_FREQUENCY_HZ ||
                freq > ParametricFilter.MAX_FREQUENCY_HZ
            ) {
                return ProfileImportResult(
                    error = "Line $lineNo: frequency ${freq} Hz must be 20 to 20,000 Hz",
                )
            }
            if (!gain.isFinite() || gain < ParametricFilter.MIN_GAIN_DB ||
                gain > ParametricFilter.MAX_GAIN_DB
            ) {
                return ProfileImportResult(
                    error = "Line $lineNo: gain ${gain} dB must be -12 to +12 dB",
                )
            }
            if (!q.isFinite() || q < ParametricFilter.MIN_Q || q > ParametricFilter.MAX_Q) {
                return ProfileImportResult(
                    error = "Line $lineNo: Q ${q} must be 0.1 to 10",
                )
            }
            val filter = ParametricFilter(enabled, type, freq, gain, q).normalized()
            filters += filter
        }

        if (preampCount > 1) warnings += "Multiple Preamp lines; last one wins"
        if (filters.isEmpty() && preampCount == 0) {
            return ProfileImportResult(
                warnings = warnings,
                error = "No Preamp or Filter lines found",
            )
        }
        val name = deriveName(sourceName)
        return ProfileImportResult(
            profile = ParametricProfile(
                name = name,
                source = sourceName.take(ParametricSettings.MAX_LABEL_CHARS),
                settings = ParametricSettings(
                    filters = filters.ifEmpty { ParametricSettings.defaultFilters() },
                    profilePreampDb = profilePreamp,
                    userPreampDb = 0f,
                    profileName = name,
                    profileSource = sourceName.take(ParametricSettings.MAX_LABEL_CHARS),
                ).normalized(),
            ),
            warnings = warnings,
        )
    }

    private fun parseJson(raw: String, sourceName: String): ProfileImportResult {
        if (raw.length > MAX_FILE_BYTES) return ProfileImportResult(error = "File too large")
        return runCatching {
            val decoded = json.decodeFromString(ExportedParametricProfile.serializer(), raw)
            if (decoded.schemaVersion > CURRENT_EXPORT_SCHEMA) {
                return ProfileImportResult(error = "Unsupported profile version ${decoded.schemaVersion}")
            }
            val warnings = ArrayList<String>()
            if (decoded.settings.filters.size > ParametricSettings.MAX_FILTER_COUNT) {
                return ProfileImportResult(
                    error = "Maximum of ${ParametricSettings.MAX_FILTER_COUNT} filters exceeded",
                )
            }
            for ((index, filter) in decoded.settings.filters.withIndex()) {
                if (!filter.enabled && filter.gainDb == 0f && filter.type != ParametricFilterType.NOTCH) continue
                val raw = filter
                if (!raw.frequencyHz.isFinite() || raw.frequencyHz < ParametricFilter.MIN_FREQUENCY_HZ ||
                    raw.frequencyHz > ParametricFilter.MAX_FREQUENCY_HZ
                ) {
                    return ProfileImportResult(error = "Filter ${index + 1}: frequency must be 20 to 20,000 Hz")
                }
                if (!raw.gainDb.isFinite() || raw.gainDb < ParametricFilter.MIN_GAIN_DB ||
                    raw.gainDb > ParametricFilter.MAX_GAIN_DB
                ) {
                    return ProfileImportResult(error = "Filter ${index + 1}: gain must be -12 to +12 dB")
                }
                if (!raw.q.isFinite() || raw.q < ParametricFilter.MIN_Q || raw.q > ParametricFilter.MAX_Q) {
                    return ProfileImportResult(error = "Filter ${index + 1}: Q must be 0.1 to 10")
                }
            }
            val name = decoded.name.ifBlank { deriveName(sourceName) }
            ProfileImportResult(
                profile = ParametricProfile(
                    name = name.take(ParametricSettings.MAX_LABEL_CHARS),
                    source = decoded.source.ifBlank { sourceName }.take(ParametricSettings.MAX_LABEL_CHARS),
                    settings = decoded.settings.copy(autoHeadroomEnabled = true).normalized().withProfileAttribution(
                        name = name,
                        source = decoded.source.ifBlank { sourceName },
                    ),
                ),
                warnings = warnings,
            )
        }.getOrElse { ProfileImportResult(error = "Invalid JSON profile: ${it.message ?: "parse error"}") }
    }

    fun exportJson(profile: ParametricProfile): String =
        json.encodeToString(
            ExportedParametricProfile.serializer(),
            ExportedParametricProfile(
                schemaVersion = CURRENT_EXPORT_SCHEMA,
                name = profile.name,
                source = profile.source,
                settings = profile.settings.normalized(),
            ),
        )

    private fun mapType(code: String): ParametricFilterType? = when (code.uppercase()) {
        "PK", "PEQ" -> ParametricFilterType.PEAKING
        "LSC", "LS" -> ParametricFilterType.LOW_SHELF
        "HSC", "HS" -> ParametricFilterType.HIGH_SHELF
        "NO", "NOTCH" -> ParametricFilterType.NOTCH
        else -> null
    }

    private fun deriveName(sourceName: String): String {
        val base = sourceName.substringAfterLast('/').substringAfterLast('\\')
            .removeSuffix(".txt").removeSuffix(".json").trim()
            .removeSuffix(" ParametricEQ").trim()
        return (base.ifBlank { "Imported profile" }).take(ParametricSettings.MAX_LABEL_CHARS)
    }
}
