package com.techpalle.rythm.ui.components

/**
 * Pure A-Z / # fast-scroller index mapping. No Compose or Android types so the
 * letter classification and jump targets are unit-testable.
 */
object FastScrollerLogic {
    val LETTERS: List<Char> = ('A'..'Z').toList() + listOf('#')

    /** First character's A-Z bucket; anything else (numbers, symbols, blank) is '#'. */
    fun letterOf(name: String): Char {
        val c = name.trimStart().firstOrNull()?.uppercaseChar() ?: return '#'
        return if (c in 'A'..'Z') c else '#'
    }

    /** Minimum item count before the rail appears (short lists don't need it). */
    const val MIN_ITEMS_FOR_SCROLLER = 20

    fun shouldShow(itemCount: Int, sortKey: String, isLandscape: Boolean = false): Boolean =
        !isLandscape && itemCount >= MIN_ITEMS_FOR_SCROLLER && sortKey in NAME_SORT_KEYS

    private val NAME_SORT_KEYS = setOf("title", "name")

    /**
     * First list index for each letter. For descending name order, the LAST index
     * of each letter is the start of that letter's block.
     */
    fun <T> indexByLetter(
        items: List<T>,
        labelOf: (T) -> String,
        descending: Boolean = false,
    ): Map<Char, Int> {
        val result = HashMap<Char, Int>(LETTERS.size)
        if (items.isEmpty()) return result
        for (i in items.indices) {
            val letter = letterOf(labelOf(items[i]))
            if (descending) {
                result[letter] = i
            } else if (!result.containsKey(letter)) {
                result[letter] = i
            }
        }
        return result
    }
}
