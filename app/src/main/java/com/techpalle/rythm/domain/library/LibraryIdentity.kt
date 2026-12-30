package com.techpalle.rythm.domain.library

import com.techpalle.rythm.domain.DurationRule
import com.techpalle.rythm.domain.LibraryFilterSettings
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.TimeZone

/**
 * Precomputed sort keys for the mirrored `song` table: lower-cased,
 * diacritics removed, leading "the/a/an" stripped, plus an A-Z/# letter.
 */
object TextSortKey {
    private val leadingArticle = Regex("^(the|a|an)\\s+")

    fun sortKey(raw: String): String {
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val stripped = buildString(decomposed.length) {
            var i = 0
            while (i < decomposed.length) {
                val ch = decomposed[i]
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) append(ch)
                i++
            }
        }
        val lower = stripped.lowercase(Locale.ROOT).trim().replace(Regex("\\s+"), " ")
        val withoutArticle = lower.replace(leadingArticle, "")
        return withoutArticle.ifEmpty { lower }
    }

    /**
     * Identity key for uniqueness (artists, genres): lower-cased, diacritics
     * removed, whitespace collapsed. Unlike [sortKey] it keeps leading
     * articles so "The Beatles" and "Beatles" stay distinct.
     */
    fun identityKey(raw: String): String {
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val stripped = buildString(decomposed.length) {
            for (ch in decomposed) {
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) append(ch)
            }
        }
        return stripped.lowercase(Locale.ROOT).trim().replace(Regex("\\s+"), " ")
    }

    /** First character of [raw] (case-folded) as A-Z, or `#` for digits/non-Latin/empty. */
    fun letter(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "#"
        val first = TextSortKey.sortKey(trimmed).firstOrNull() ?: return "#"
        return if (first in 'a'..'z') first.uppercaseChar().toString() else "#"
    }
}

/**
 * Stable identity hash: normalised relative path + file name + size + duration.
 * Survives MediaStore id changes and rescans; breaks on move/rename so the
 * sync job falls back to a single-candidate match.
 */
object StableKey {
    fun of(
        relativePath: String,
        displayName: String,
        sizeBytes: Long,
        durationMs: Long,
    ): String {
        val path = relativePath.trim().trim('/').lowercase(Locale.ROOT)
        val name = displayName.trim().lowercase(Locale.ROOT)
        val input = "$path/$name|$sizeBytes|$durationMs"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Heuristic detection for call recordings. MediaStore has no dedicated flag,
 * so folder names and file-name prefixes commonly written by dialers and
 * recorders are matched.
 */
object CallRecordingDetector {
    private val folderTokens = listOf(
        "callrecord",
        "call_record",
        "call record",
        "call-recording",
        "callrecording",
        "callrecorder",
        "recordings/call",
        "recordings\\call",
        "recordings call",
        "recorder/call",
    )

    /**
     * File-name prefixes written by dialers/recorders: `Call_John_2024`,
     * `call-2024-01-01`, `CallRecorder_...`, `Call recording 3`. Plain song
     * titles such as "Call Me Maybe" or "Call on Me" (space after "call") do
     * not match; folder names catch files stored in a call-recordings folder.
     */
    private val namePattern = Regex(
        "^(call[_-]|call\\s?record(ing|er)?\\b|callrecording|callrecorder)",
        RegexOption.IGNORE_CASE,
    )

    fun isCallRecording(relativePath: String, displayName: String): Boolean {
        val folder = relativePath.replace('\\', '/').lowercase(Locale.ROOT)
        if (folderTokens.any { folder.contains(it) }) return true
        val name = displayName.trim()
        return namePattern.containsMatchIn(name)
    }
}

/**
 * ONE place that decides `song.is_visible`:
 * available AND not hidden AND folder not excluded AND allowed by the
 * short-clips threshold AND allowed by "Skip call recordings".
 */
object VisibleRule {
    fun isVisible(
        isAvailable: Boolean,
        isHidden: Boolean,
        folderExcluded: Boolean,
        durationMs: Long,
        relativePath: String,
        displayName: String,
        settings: LibraryFilterSettings,
    ): Boolean {
        if (!isAvailable || isHidden || folderExcluded) return false
        if (!DurationRule.isIncluded(durationMs, settings.ignoreShortClipsSeconds)) return false
        if (settings.skipCallRecordings &&
            CallRecordingDetector.isCallRecording(relativePath, displayName)
        ) {
            return false
        }
        return true
    }
}

/** Play threshold from the stats spec: smaller of 30 s or 50% of the track. */
object PlayThreshold {
    const val MIN_LISTEN_MS = 30_000L

    fun thresholdMs(durationMs: Long): Long {
        if (durationMs <= 0L) return MIN_LISTEN_MS
        return minOf(MIN_LISTEN_MS, durationMs / 2L)
    }
}

/** Local-time `yyyymmdd` day integer and hour (0-23) stored with play events. */
object DayClock {
    fun day(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        val cal = java.util.Calendar.getInstance(zone).apply { timeInMillis = epochMs }
        return cal.get(java.util.Calendar.YEAR) * 10000 +
            (cal.get(java.util.Calendar.MONTH) + 1) * 100 +
            cal.get(java.util.Calendar.DAY_OF_MONTH)
    }

    fun hour(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        val cal = java.util.Calendar.getInstance(zone).apply { timeInMillis = epochMs }
        return cal.get(java.util.Calendar.HOUR_OF_DAY)
    }
}

/** Splits MediaStore's `GENRE` field ("Rock;Indie") into individual genres. */
object GenreSplitter {
    fun split(raw: String): List<String> =
        raw.split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
