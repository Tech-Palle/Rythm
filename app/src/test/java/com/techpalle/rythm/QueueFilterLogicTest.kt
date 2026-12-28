package com.techpalle.rythm

import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.QueueFilterLogic
import com.techpalle.rythm.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueFilterLogicTest {

    private fun song(id: Long, durationMs: Long = 180_000L) = Song(
        id = id,
        title = "Song $id",
        artist = "Artist",
        artistId = 1,
        album = "Album",
        albumId = 1,
        genre = "Genre",
        durationMs = durationMs,
        track = 0,
        year = 2024,
        dateAdded = id,
        mimeType = "audio/mpeg",
        displayName = "Song $id.mp3",
        artworkUri = null,
        folder = "Music",
    )

    @Test
    fun `indices to remove skips the currently playing excluded entry`() {
        val included = listOf(false, true, false, true)
        assertEquals(listOf(2), QueueFilterLogic.indicesToRemove(included, currentIndex = 0))
        assertEquals(listOf(0, 2), QueueFilterLogic.indicesToRemove(included, currentIndex = 1))
        assertEquals(listOf(0, 2), QueueFilterLogic.indicesToRemove(included, currentIndex = -1))
    }

    @Test
    fun `filter queue songs keeps current excluded song and drops other excluded songs`() {
        val songs = listOf(
            song(1, durationMs = 10_000L),
            song(2, durationMs = 15_000L),
            song(3, durationMs = 180_000L),
        )
        val settings = LibraryFilterSettings(ignoreShortClipsSeconds = 30)
        assertEquals(listOf(1L, 3L), QueueFilterLogic.filterQueueSongs(songs, settings, currentSongId = 1L).map { it.id })
        assertEquals(listOf(2L, 3L), QueueFilterLogic.filterQueueSongs(songs, settings, currentSongId = 2L).map { it.id })

        val off = LibraryFilterSettings(ignoreShortClipsSeconds = 0)
        assertEquals(listOf(1L, 2L, 3L), QueueFilterLogic.filterQueueSongs(songs, off, currentSongId = 3L).map { it.id })
    }

    @Test
    fun `duplicate excluded current keeps a single entry in original queue`() {
        val shortClip = song(1, durationMs = 10_000L)
        val songs = listOf(shortClip, shortClip, song(2))
        val settings = LibraryFilterSettings(ignoreShortClipsSeconds = 30)
        val retained = QueueFilterLogic.filterQueueSongs(songs, settings, currentSongId = 1L)
        assertEquals(listOf(1L, 2L), retained.map { it.id })
    }
}
