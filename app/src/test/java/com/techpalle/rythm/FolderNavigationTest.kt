package com.techpalle.rythm

import com.techpalle.rythm.ui.library.FolderNavigation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderNavigationTest {
    @Test
    fun `breadcrumbs walk from storage root to leaf`() {
        assertEquals(
            listOf(
                FolderNavigation.Crumb("Internal storage", ""),
                FolderNavigation.Crumb("Music", "Music"),
                FolderNavigation.Crumb("Albums", "Music/Albums"),
            ),
            FolderNavigation.breadcrumbs("Music/Albums"),
        )
    }

    @Test
    fun `parent and display name handle root and trailing slashes`() {
        assertNull(FolderNavigation.parent("Music"))
        assertEquals("Music", FolderNavigation.parent("Music/Albums"))
        assertEquals("Albums", FolderNavigation.displayName("Music/Albums/"))
        assertEquals("Unknown folder", FolderNavigation.displayName(""))
    }

    @Test
    fun `hidden and nomedia folders are skipped`() {
        assertTrue(FolderNavigation.isHidden("Music/.nomedia"))
        assertTrue(FolderNavigation.isHidden(".hidden"))
        assertFalse(FolderNavigation.isHidden("Music/Rock"))
    }

    @Test
    fun `children returns only immediate descendants`() {
        val all = listOf("Music", "Music/Rock", "Music/Rock/Sub", "Music/Jazz", "Podcasts")
        assertEquals(listOf("Music/Jazz", "Music/Rock"), FolderNavigation.children("Music", all))
        assertEquals(listOf("Music/Rock/Sub"), FolderNavigation.children("Music/Rock", all))
        assertEquals(listOf("Music", "Podcasts"), FolderNavigation.children("", all))
    }

    @Test
    fun `container only folder has no songs but descendant folders do`() {
        val counts = mapOf("Music/Rock" to 3, "Music/Jazz" to 2)
        assertTrue(FolderNavigation.isContainerOnly("Music", counts))
        assertFalse(FolderNavigation.isContainerOnly("Music/Rock", counts))
    }
}
