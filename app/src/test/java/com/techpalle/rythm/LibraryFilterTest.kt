package com.techpalle.rythm

import com.techpalle.rythm.domain.DurationRule
import com.techpalle.rythm.domain.LibraryFilter
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {

    private fun song(
        id: Long,
        durationMs: Long,
        title: String = "Song $id",
        albumId: Long = id,
        album: String = "Album $id",
        artistId: Long = id,
        artist: String = "Artist $id",
        genre: String = "Genre $id",
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        genre = genre,
        durationMs = durationMs,
        track = 0,
        year = 2024,
        dateAdded = id,
        mimeType = "audio/mpeg",
        displayName = "$title.mp3",
        artworkUri = null,
        folder = "Music",
    )

    @Test
    fun `duration rule excludes strictly shorter and keeps exact boundary`() {
        assertFalse(DurationRule.isIncluded(29_999L, 30))
        assertTrue(DurationRule.isIncluded(30_000L, 30))
        assertTrue(DurationRule.isIncluded(30_001L, 30))
    }

    @Test
    fun `duration zero disables the rule for every clip length`() {
        assertTrue(DurationRule.isIncluded(0L, 0))
        assertTrue(DurationRule.isIncluded(1_000L, 0))
        assertTrue(DurationRule.isIncluded(29_999L, 0))
    }

    @Test
    fun `settings normalize to 0 to 120 in five second steps`() {
        assertEquals(30, LibraryFilterSettings.DEFAULT_IGNORE_SHORT_CLIPS_SECONDS)
        assertEquals(0, LibraryFilterSettings.normalizeSeconds(-10))
        assertEquals(0, LibraryFilterSettings.normalizeSeconds(2))
        assertEquals(5, LibraryFilterSettings.normalizeSeconds(3))
        assertEquals(30, LibraryFilterSettings.normalizeSeconds(32))
        assertEquals(35, LibraryFilterSettings.normalizeSeconds(33))
        assertEquals(120, LibraryFilterSettings.normalizeSeconds(120))
        assertEquals(120, LibraryFilterSettings.normalizeSeconds(999))
        assertEquals(30, LibraryFilterSettings(ignoreShortClipsSeconds = 31).normalized().ignoreShortClipsSeconds)
    }

    @Test
    fun `default threshold excludes short clips but keeps exact boundary and songs`() {
        val songs = listOf(
            song(1, 20_000L, title = "Short clip"),
            song(2, 30_000L, title = "Exact boundary"),
            song(3, 180_000L, title = "Normal song"),
        )
        val visible = LibraryFilter.filter(songs, LibraryFilterSettings()).map { it.id }
        assertEquals(listOf(2L, 3L), visible)
    }

    @Test
    fun `filtering off and lowering the threshold restores hidden songs`() {
        val songs = listOf(
            song(1, 20_000L),
            song(2, 40_000L),
            song(3, 180_000L),
        )
        val off = LibraryFilter.filter(songs, LibraryFilterSettings(ignoreShortClipsSeconds = 0))
        assertEquals(listOf(1L, 2L, 3L), off.map { it.id })

        val lowered = LibraryFilter.filter(songs, LibraryFilterSettings(ignoreShortClipsSeconds = 20))
        assertEquals(listOf(1L, 2L, 3L), lowered.map { it.id })
    }

    @Test
    fun `filtered library hides emptied albums artists genres and updates counts`() {
        val songs = listOf(
            song(1, 15_000L, albumId = 10, album = "Short Only Album", artistId = 10, artist = "Short Only Artist", genre = "Short Genre"),
            song(2, 180_000L, albumId = 20, album = "Shared Album", artistId = 20, artist = "Shared Artist", genre = "Shared Genre"),
            song(3, 200_000L, albumId = 20, album = "Shared Album", artistId = 20, artist = "Shared Artist", genre = "Shared Genre"),
            song(4, 10_000L, albumId = 20, album = "Shared Album", artistId = 20, artist = "Shared Artist", genre = "Shared Genre"),
        )
        val library = LibraryFilter.buildLibrary(songs, LibraryFilterSettings())
        assertEquals(listOf(2L, 3L), library.songs.map { it.id })
        assertEquals(setOf(2L, 3L), library.visibleIds)
        assertEquals(listOf(20L), library.albums.map { it.id })
        assertEquals(2, library.albums.single().songCount)
        assertEquals(listOf(20L), library.artists.map { it.id })
        assertEquals(2, library.artists.single().songCount)
        assertEquals(1, library.artists.single().albumCount)
        assertEquals(listOf("Shared Genre"), library.genres.map { it.name })
        assertEquals(2, library.genres.single().songCount)
        assertEquals(listOf(2L, 3L), library.songsForAlbum(20).map { it.id })
        assertEquals(listOf(2L, 3L), library.songsForArtist(20).map { it.id })
        assertEquals(listOf(2L, 3L), library.albumsForArtist(20).let { albums -> library.songsForAlbum(albums.single().id).map { it.id } })
    }
}
