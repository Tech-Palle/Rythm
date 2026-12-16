package com.techpalle.rythm

import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderLogicTest {

    private fun song(
        id: Long,
        folder: String,
        title: String = "Track $id",
    ) = Song(
        id = id,
        title = title,
        artist = "Artist",
        artistId = 1,
        album = "Album",
        albumId = 1,
        genre = "Rock",
        durationMs = 1_000L + id,
        track = id.toInt(),
        year = 2020,
        dateAdded = id,
        mimeType = "audio/mpeg",
        displayName = "$title.mp3",
        artworkUri = null,
        folder = folder,
    )

    @Test
    fun `groups songs by folder and uses last path segment as name`() {
        val folders = LibrarySort.FolderLogic.fromSongs(
            listOf(
                song(1, "/Music/Rock"),
                song(2, "/Music/Rock"),
                song(3, "/Music/Pop"),
                song(4, ""),
            ),
        )

        assertEquals(2, folders.size)
        assertEquals("/Music/Pop", folders[0].path)
        assertEquals("Pop", folders[0].name)
        assertEquals(1, folders[0].songCount)
        assertEquals("/Music/Rock", folders[1].path)
        assertEquals("Rock", folders[1].name)
        assertEquals(2, folders[1].songCount)
    }

    @Test
    fun `folder sorting respects direction and keeps a stable tiebreaker`() {
        val folders = LibrarySort.FolderLogic.fromSongs(
            listOf(
                song(1, "/Music/Zeta"),
                song(2, "/Music/Alpha"),
                song(3, "/Other/Alpha"),
            ),
        )

        assertEquals(
            listOf("Alpha", "Alpha", "Zeta"),
            LibrarySort.FolderLogic.sort(folders, SortChoice("name")).map { it.name },
        )
        assertEquals(
            listOf("Zeta", "Alpha", "Alpha"),
            LibrarySort.FolderLogic.sort(folders, SortChoice("name", ascending = false)).map { it.name },
        )
        // Equal names keep path order, so the two Alpha folders stay stable.
        assertEquals(2, LibrarySort.FolderLogic.sort(folders, SortChoice("name")).count { it.name == "Alpha" })
    }

    @Test
    fun `blank folders are ignored`() {
        val folders = LibrarySort.FolderLogic.fromSongs(listOf(song(1, "   "), song(2, "/Music")))

        assertTrue(folders.size == 1)
        assertEquals("/Music", folders.single().path)
    }
}