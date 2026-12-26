package com.techpalle.rythm

import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.playlists.PlaylistDetailLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistDetailLogicTest {

    @Test
    fun headerBackground_isTransparentAtRest_andSolidOnceHeroLeaves() {
        assertEquals(0f, PlaylistDetailLogic.headerBackgroundFraction(0, 0, 240f), 0.0001f)
        assertEquals(0.5f, PlaylistDetailLogic.headerBackgroundFraction(0, 120, 240f), 0.0001f)
        assertEquals(1f, PlaylistDetailLogic.headerBackgroundFraction(0, 999, 240f), 0.0001f)
        assertEquals(1f, PlaylistDetailLogic.headerBackgroundFraction(1, 0, 240f), 0.0001f)
        assertEquals(1f, PlaylistDetailLogic.headerBackgroundFraction(0, 0, 0f), 0.0001f)
    }

    @Test
    fun filterPlaylistSongs_matchesTitleArtistAlbum_andFallsBackToSnapshot() {
        val items = listOf(
            song(itemId = 1, songId = 10, title = "Saffron Sky", artist = "Asha"),
            song(itemId = 2, songId = 20, title = "Midnight", artist = "Ravi"),
            song(itemId = 3, songId = 30, title = "Snapshot Track", artist = "Offline"),
            song(itemId = 4, songId = 40, title = "Ocean", artist = "Meera"),
        )
        val library = mapOf(
            10L to track(10, "Saffron Sky", "Asha", "Dawn"),
            20L to track(20, "Midnight", "Ravi", "Nocturne"),
            40L to track(40, "Ocean", "Meera", "Monsoon"),
        )
        val lookup: (Long) -> Song? = library::get

        assertEquals(items, PlaylistDetailLogic.filterPlaylistSongs(items, "   ", lookup))
        assertEquals(listOf(10L), PlaylistDetailLogic.filterPlaylistSongs(items, "saffron", lookup).map { it.songId })
        assertEquals(listOf(20L), PlaylistDetailLogic.filterPlaylistSongs(items, "NOCTURNE", lookup).map { it.songId })
        assertEquals(listOf(40L), PlaylistDetailLogic.filterPlaylistSongs(items, "meera", lookup).map { it.songId })
        // Unavailable song: metadata comes from the PlaylistSong snapshot fields.
        assertEquals(listOf(30L), PlaylistDetailLogic.filterPlaylistSongs(items, "offline", lookup).map { it.songId })
        assertEquals(emptyList<Long>(), PlaylistDetailLogic.filterPlaylistSongs(items, "zzz", lookup).map { it.songId })
    }

    @Test
    fun songsNotInPlaylist_excludesExistingIds_andSearchMatchesSongMetadata() {
        val library = listOf(
            track(1, "Saffron Sky", "Asha", "Dawn"),
            track(2, "Midnight", "Ravi", "Nocturne"),
            track(3, "Ocean", "Meera", "Monsoon"),
        )
        val available = PlaylistDetailLogic.songsNotInPlaylist(library, listOf(2L, 99L))
        assertEquals(listOf(1L, 3L), available.map { it.id })

        assertEquals(available, PlaylistDetailLogic.filterLibrarySongs(available, "  "))
        assertEquals(listOf(1L), PlaylistDetailLogic.filterLibrarySongs(available, "asha").map { it.id })
        assertEquals(listOf(3L), PlaylistDetailLogic.filterLibrarySongs(available, "MONSOON").map { it.id })
        assertEquals(emptyList<Long>(), PlaylistDetailLogic.filterLibrarySongs(available, "ravi").map { it.id })
    }

    private fun song(itemId: Long, songId: Long, title: String, artist: String) = PlaylistSong(
        itemId = itemId,
        songId = songId,
        position = itemId.toInt(),
        title = title,
        artist = artist,
        durationMs = 180_000,
        displayName = "$title.mp3",
        available = true,
    )

    private fun track(id: Long, title: String, artist: String, album: String) = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = 1,
        album = album,
        albumId = 1,
        genre = "",
        durationMs = 180_000,
        track = 1,
        year = 2026,
        dateAdded = 0,
        mimeType = "audio/mpeg",
        displayName = "$title.mp3",
        artworkUri = null,
    )
}
