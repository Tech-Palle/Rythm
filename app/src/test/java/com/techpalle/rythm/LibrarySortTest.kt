package com.techpalle.rythm

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.LibraryTab
import com.techpalle.rythm.ui.library.SortChoice
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LibrarySortTest {

    private fun song(
        id: Long,
        title: String = "t$id",
        artist: String = "a$id",
        album: String = "al$id",
        albumId: Long = id,
        durationMs: Long = id * 1000,
        year: Int = 2000,
        dateAdded: Long = id,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = id,
        album = album,
        albumId = albumId,
        genre = "g",
        durationMs = durationMs,
        track = 0,
        year = year,
        dateAdded = dateAdded,
        mimeType = "audio/mpeg",
        displayName = "$title.mp3",
        artworkUri = null,
    )

    @Test
    fun `songs by title is case insensitive and honours direction`() {
        val songs = listOf(song(1, title = "banana"), song(2, title = "Apple"), song(3, title = "cherry"))
        assertEquals(
            listOf(2L, 1L, 3L),
            LibrarySort.sortSongs(songs, SortChoice("title", true), Locale.ROOT).map { it.id },
        )
        assertEquals(
            listOf(3L, 1L, 2L),
            LibrarySort.sortSongs(songs, SortChoice("title", false), Locale.ROOT).map { it.id },
        )
    }

    @Test
    fun `songs by artist falls back to title on ties`() {
        val songs = listOf(
            song(1, title = "zebra", artist = "Same"),
            song(2, title = "apple", artist = "same"),
            song(3, title = "mid", artist = "Another"),
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            LibrarySort.sortSongs(songs, SortChoice("artist", true), Locale.ROOT).map { it.id },
        )
    }

    @Test
    fun `songs by duration and date added are numeric`() {
        val songs = listOf(
            song(1, durationMs = 3000, dateAdded = 30),
            song(2, durationMs = 1000, dateAdded = 10),
            song(3, durationMs = 2000, dateAdded = 20),
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            LibrarySort.sortSongs(songs, SortChoice("duration", true), Locale.ROOT).map { it.id },
        )
        assertEquals(
            listOf(1L, 3L, 2L),
            LibrarySort.sortSongs(songs, SortChoice("date_added", false), Locale.ROOT).map { it.id },
        )
    }

    @Test
    fun `albums by year derives the year from their songs`() {
        val albums = listOf(
            Album(id = 1, title = "New", artist = "x", songCount = 1, artworkUri = null),
            Album(id = 2, title = "Old", artist = "x", songCount = 1, artworkUri = null),
            Album(id = 3, title = "Unknown", artist = "x", songCount = 1, artworkUri = null),
        )
        val songs = listOf(
            song(10, albumId = 1, year = 2024),
            song(11, albumId = 1, year = 2020),
            song(12, albumId = 2, year = 1999),
            song(13, albumId = 3, year = 0),
        )
        // Album 1 uses its latest track year (2024); unknown year is 0.
        assertEquals(
            listOf(3L, 2L, 1L),
            LibrarySort.sortAlbums(albums, songs, SortChoice("year", true), Locale.ROOT).map { it.id },
        )
    }

    @Test
    fun `artists and genres sort by name and counts`() {
        val artists = listOf(
            Artist(id = 1, name = "beta", albumCount = 2, songCount = 9),
            Artist(id = 2, name = "Alpha", albumCount = 5, songCount = 3),
        )
        assertEquals(
            listOf(2L, 1L),
            LibrarySort.sortArtists(artists, SortChoice("name", true), Locale.ROOT).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L),
            LibrarySort.sortArtists(artists, SortChoice("song_count", true), Locale.ROOT).map { it.id },
        )

        val genres = listOf(
            Genre(id = 1, name = "Rock", songCount = 4),
            Genre(id = 2, name = "jazz", songCount = 8),
        )
        assertEquals(
            listOf(2L, 1L),
            LibrarySort.sortGenres(genres, SortChoice("song_count", false), Locale.ROOT).map { it.id },
        )
    }

    @Test
    fun `defaults are title or name ascending per tab`() {
        assertEquals(SortChoice("title", true), SortChoice.defaultFor(LibraryTab.SONGS))
        assertEquals(SortChoice("title", true), SortChoice.defaultFor(LibraryTab.ALBUMS))
        assertEquals(SortChoice("name", true), SortChoice.defaultFor(LibraryTab.ARTISTS))
        assertEquals(SortChoice("name", true), SortChoice.defaultFor(LibraryTab.GENRES))
    }
}
