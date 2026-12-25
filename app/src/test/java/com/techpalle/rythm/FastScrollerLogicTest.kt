package com.techpalle.rythm

import com.techpalle.rythm.ui.components.FastScrollerLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FastScrollerLogicTest {

    @Test
    fun letters_are_A_to_Z_then_hash() {
        assertEquals(27, FastScrollerLogic.LETTERS.size)
        assertEquals('A', FastScrollerLogic.LETTERS.first())
        assertEquals('Z', FastScrollerLogic.LETTERS[25])
        assertEquals('#', FastScrollerLogic.LETTERS.last())
    }

    @Test
    fun letter_classification_uses_first_character_for_alphabetical_order() {
        assertEquals('A', FastScrollerLogic.letterOf("Afterglow"))
        assertEquals('#', FastScrollerLogic.letterOf("  01 - Midnight Drive"))
        assertEquals('#', FastScrollerLogic.letterOf("1999"))
        assertEquals('#', FastScrollerLogic.letterOf("..."))
        assertEquals('#', FastScrollerLogic.letterOf(""))
        assertEquals('#', FastScrollerLogic.letterOf("#tag"))
        assertEquals('#', FastScrollerLogic.letterOf("Ärger"))
    }

    @Test
    fun index_map_points_to_first_letter_in_ascending_and_last_in_descending() {
        val items = listOf("Alpha", "Afterglow", "Beta", "01 - Midnight Drive", "#tag")
        val asc = FastScrollerLogic.indexByLetter(items, { it })
        assertEquals(0, asc['A'])
        assertEquals(2, asc['B'])
        assertEquals(3, asc['#'])
        val desc = FastScrollerLogic.indexByLetter(items, { it }, descending = true)
        assertEquals(1, desc['A'])
        assertEquals(4, desc['#'])
    }

    @Test
    fun scroller_shows_only_for_long_name_sorted_portrait_lists() {
        assertTrue(FastScrollerLogic.shouldShow(20, "title"))
        assertTrue(FastScrollerLogic.shouldShow(50, "name"))
        assertFalse(FastScrollerLogic.shouldShow(19, "title"))
        assertFalse(FastScrollerLogic.shouldShow(100, "date_added"))
        assertFalse(FastScrollerLogic.shouldShow(100, "title", isLandscape = true))
    }
}
