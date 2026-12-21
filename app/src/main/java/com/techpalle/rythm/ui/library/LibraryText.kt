package com.techpalle.rythm.ui.library

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/**
 * Pure text/grouping rules shared by every Library category.
 *
 * Tag values coming from MediaStore are messy: different case, whitespace,
 * diacritics, "Various Artists"/blank album artists, multi-value tags and
 * names that start with numbers. Keeping the rules here (and unit tested)
 * means list grouping and sorting stay deterministic and locale-aware
 * without any Compose or Media3 dependency.
 */
object LibraryText {

    /** Trim, collapse whitespace, strip diacritics and lower-case for grouping. */
    fun normalize(raw: String?, locale: Locale = Locale.getDefault()): String {
        if (raw.isNullOrBlank()) return ""
        val collapsed = raw.trim().replace(WHITESPACE, " ")
        val decomposed = Normalizer.normalize(collapsed, Normalizer.Form.NFD)
        return decomposed.replace(DIACRITIC, "").lowercase(locale)
    }

    /** Display fallback for missing tags: never show a blank row title. */
    fun display(raw: String?, fallback: String): String =
        raw?.trim()?.takeIf { it.isNotEmpty() } ?: fallback

    /** Split a multi-value tag (artists/genres) into individual display values. */
    fun splitMultiValue(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(MULTI_VALUE)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalize(it) }
    }

    /**
     * Stable album identity: album title + album artist, so two "Greatest Hits"
     * albums by different artists stay separate. Compilations (and tags with
     * no album artist) key on album name alone.
     */
    fun albumKey(
        album: String?,
        albumArtist: String?,
        artist: String?,
        locale: Locale = Locale.getDefault(),
    ): String {
        val title = normalize(album, locale)
        val by = normalize(albumArtist ?: artist, locale)
        val compilation = by == normalize(COMPILATION, locale) || by == normalize("VA", locale)
        return if (title.isEmpty()) by else if (compilation || by.isEmpty()) title else "$title\u0000$by"
    }

    fun artistKey(artist: String?, locale: Locale = Locale.getDefault()): String = normalize(artist, locale)

    fun genreKey(genre: String?, locale: Locale = Locale.getDefault()): String = normalize(genre, locale)

    /** Locale-aware "natural" order: Track 2 before Track 10, digits before letters. */
    fun naturalComparator(locale: Locale = Locale.getDefault()): Comparator<String> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        return Comparator { a, b ->
            val ta = tokenize(a)
            val tb = tokenize(b)
            var i = 0
            var result = 0
            while (i < ta.size && i < tb.size && result == 0) {
                val x = ta[i]
                val y = tb[i]
                result = when {
                    x.numeric && y.numeric -> compareNumeric(x.text, y.text)
                    x.numeric -> -1
                    y.numeric -> 1
                    else -> collator.compare(x.text, y.text)
                }
                i++
            }
            if (result != 0) result else ta.size.compareTo(tb.size)
        }
    }

    /** Comparable wrapper so existing `compareBy { it.title.natural(locale) }` calls work. */
    class Natural private constructor(
        val text: String,
        private val comparator: Comparator<String>,
    ) : Comparable<Natural> {
        override fun compareTo(other: Natural): Int = comparator.compare(text, other.text)

        companion object {
            fun of(text: String, locale: Locale = Locale.getDefault()): Natural =
                Natural(text, naturalComparator(locale))
        }
    }

    private data class Token(val text: String, val numeric: Boolean)

    private fun tokenize(value: String): List<Token> =
        TOKEN_PATTERN.findAll(value).map { match ->
            Token(match.value, match.value.firstIsDigit())
        }.toList()

    private fun String.firstIsDigit(): Boolean = firstOrNull()?.let { it in '0'..'9' } ?: false

    private fun compareNumeric(a: String, b: String): Int {
        val left = a.trimStart('0').ifEmpty { "0" }
        val right = b.trimStart('0').ifEmpty { "0" }
        val byLength = left.length.compareTo(right.length)
        return if (byLength != 0) byLength else left.compareTo(right)
    }

    private val WHITESPACE = Regex("\\s+")
    private val DIACRITIC = Regex("\\p{M}")
    private val TOKEN_PATTERN = Regex("\\d+|\\D+")
    private val MULTI_VALUE = Regex(";|/|\\s+feat\\.?\\s+|\\s+&\\s+", RegexOption.IGNORE_CASE)
    private const val COMPILATION = "Various Artists"
}
