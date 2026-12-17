package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistArtworkLogicTest {
    @Test
    fun emptyPlaylistHasNoCollage() {
        val result = playlistCollageUris(emptyList()) { song(100, "global.jpg") }

        assertEquals(emptyList<String?>(), result)
    }

    @Test
    fun collageUsesOnlyThePlaylistsOwnSongIds() {
        val items = listOf(
            item(itemId = 1, songId = 10, available = true),
            item(itemId = 2, songId = 11, available = false),
            item(itemId = 3, songId = 12, available = true),
            item(itemId = 4, songId = 13, available = true),
            item(itemId = 5, songId = 14, available = true),
            item(itemId = 6, songId = 15, available = true),
        )
        val library = mapOf(
            10L to song(10, "own-10.jpg"),
            11L to song(11, "unavailable.jpg"),
            12L to song(12, "own-12.jpg"),
            13L to song(13, null),
            14L to song(14, "own-14.jpg"),
            15L to song(15, "own-15.jpg"),
            100L to song(100, "global.jpg"),
        )

        assertEquals(
            listOf("own-10.jpg", "own-12.jpg", null, "own-14.jpg"),
            playlistCollageUris(items) { id -> library[id] },
        )
    }

    @Test
    fun removingTheLastSongClearsTheCollage() {
        val oneItem = listOf(item(itemId = 1, songId = 10, available = true))

        assertEquals(
            listOf("own-10.jpg"),
            playlistCollageUris(oneItem) { song(10, "own-10.jpg") },
        )
        assertEquals(
            emptyList<String?>(),
            playlistCollageUris(emptyList()) { song(10, "own-10.jpg") },
        )
    }

    private fun item(itemId: Long, songId: Long, available: Boolean) = PlaylistSong(
        itemId = itemId,
        songId = songId,
        position = itemId.toInt(),
        title = "Song $songId",
        artist = "Artist",
        durationMs = 1_000L,
        displayName = "song-$songId.mp3",
        available = available,
    )

    private fun song(id: Long, artworkUri: String?) = Song(
        id = id,
        title = "Song $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 1L,
        genre = "Genre",
        durationMs = 1_000L,
        track = 1,
        year = 2026,
        dateAdded = 1L,
        mimeType = "audio/mpeg",
        displayName = "song-$id.mp3",
        artworkUri = artworkUri,
    )
}
