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
            if (line.contains("NaN", ignoreCase = true) || line.contains("Inf", ignoreCase = true)) {
                warnings += "Line ${lineNumber + 1}: rejected non-finite numeric value"
                continue
            }
            val preampMatch = preampRegex.matchEntire(line)
            if (preampMatch != null) {
                val value = preampMatch.groupValues[1].toFloatOrNull()
                if (value == null) {
                    warnings += "Line ${lineNumber + 1}: invalid Preamp value"
                    continue
                }
                preampCount++
                val clamped = ParametricSettings.normalizePreamp(
                    value,
                    ParametricSettings.PROFILE_PREAMP_MIN_DB,
                    ParametricSettings.PROFILE_PREAMP_MAX_DB,
                )
                if (abs(clamped - value) > 0.001f) {
                    warnings += "Line ${lineNumber + 1}: Preamp clamped to $clamped dB"
                }
                profilePreamp = clamped
                continue
            }
            val match = filterRegex.matchEntire(line)
            if (match == null) {
                warnings += "Line ${lineNumber + 1}: unrecognized line ignored"
                continue
            }
            val index = match.groupValues[1].toIntOrNull() ?: continue
            val enabled = match.groupValues[2].equals("ON", ignoreCase = true)
            val type = mapType(match.groupValues[3])
            if (type == null) {
                warnings += "Line ${lineNumber + 1}: unknown filter type '${match.groupValues[3]}' ignored"
                continue
            }
            if (!seenIndices.add(index)) {
                warnings += "Line ${lineNumber + 1}: duplicate filter $index ignored"
                continue
            }
            if (filters.size >= ParametricSettings.MAX_FILTER_COUNT) {
                warnings += "Line ${lineNumber + 1}: filter limit ${ParametricSettings.MAX_FILTER_COUNT} reached"
                continue
            }
            val freq = match.groupValues[4].toFloatOrNull()
            val gain = match.groupValues[5].toFloatOrNull() ?: 0f
            val q = match.groupValues[6].toFloatOrNull()
                ?: if (type == ParametricFilterType.NOTCH) ParametricFilter.NOTCH_DEFAULT_Q else ParametricFilter.DEFAULT_Q
            if (freq == null) {
                warnings += "Line ${lineNumber + 1}: missing frequency"
                continue
            }
            val raw = ParametricFilter(enabled, type, freq, gain, q)
            val clean = raw.normalized()
            if (abs(clean.frequencyHz - freq) > 0.01f ||
                abs(clean.gainDb - gain) > 0.01f ||
                abs(clean.q - q) > 0.01f
            ) {
                warnings += "Line ${lineNumber + 1}: filter $index clamped to safe range"
            }
            filters += clean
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
                warnings += "Extra filters beyond ${ParametricSettings.MAX_FILTER_COUNT} were dropped"
            }
            val name = decoded.name.ifBlank { deriveName(sourceName) }
            ProfileImportResult(
                profile = ParametricProfile(
                    name = name.take(ParametricSettings.MAX_LABEL_CHARS),
                    source = decoded.source.ifBlank { sourceName }.take(ParametricSettings.MAX_LABEL_CHARS),
                    settings = decoded.settings.normalized().withProfileAttribution(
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
