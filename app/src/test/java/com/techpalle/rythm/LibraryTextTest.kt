package com.techpalle.rythm

import com.techpalle.rythm.ui.library.LibraryText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LibraryTextTest {
    @Test
    fun `normalize trims collapses whitespace and strips diacritics`() {
        assertEquals("cafe de paris", LibraryText.normalize("  Café  de\tParis ", Locale.ROOT))
        assertEquals("", LibraryText.normalize("   ", Locale.ROOT))
        assertEquals("", LibraryText.normalize(null, Locale.ROOT))
    }

    @Test
    fun `display falls back for blank tags`() {
        assertEquals("Unknown artist", LibraryText.display(null, "Unknown artist"))
        assertEquals("Unknown album", LibraryText.display("  ", "Unknown album"))
        assertEquals("ABBA", LibraryText.display(" ABBA ", "Unknown artist"))
    }

    @Test
    fun `album key separates same name by different artists but merges compilations`() {
        val a = LibraryText.albumKey("Greatest Hits", "Queen", "Queen", Locale.ROOT)
        val b = LibraryText.albumKey("Greatest Hits", "Bowie", "Bowie", Locale.ROOT)
        val va1 = LibraryText.albumKey("Greatest Hits", "Various Artists", "A", Locale.ROOT)
        val va2 = LibraryText.albumKey("Greatest Hits", "Various Artists", "B", Locale.ROOT)
        assertTrue(a != b)
        assertEquals(va1, va2)
        assertEquals(LibraryText.normalize("Greatest Hits", Locale.ROOT), va1)
    }

    @Test
    fun `natural order puts track 2 before track 10`() {
        val sorted = listOf("Track 10", "Track 2", "Track 1", "Track 21").sortedWith(
            LibraryText.naturalComparator(Locale.ROOT),
        )
        assertEquals(listOf("Track 1", "Track 2", "Track 10", "Track 21"), sorted)
    }

    @Test
    fun `digits group before letters and empty values are stable`() {
        val sorted = listOf("zebra", "2", "10", "Alpha", "1").sortedWith(
            LibraryText.naturalComparator(Locale.ROOT),
        )
        assertEquals(listOf("1", "2", "10", "Alpha", "zebra"), sorted)
    }

    @Test
    fun `multi value tags split into distinct values`() {
        assertEquals(
            listOf("Miles Davis", "John Coltrane"),
            LibraryText.splitMultiValue("Miles Davis; John Coltrane"),
        )
        assertEquals(listOf("Rock", "Jazz"), LibraryText.splitMultiValue("Rock / Jazz"))
    }

    @Test
    fun `comparable wrapper delegates to natural order`() {
        val values = listOf("Disc 10", "Disc 2").sortedBy { LibraryText.Natural.of(it, Locale.ROOT) }
        assertEquals(listOf("Disc 2", "Disc 10"), values.map { it })
    }
}
