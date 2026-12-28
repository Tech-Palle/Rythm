package com.techpalle.rythm

import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.ui.playlists.PlaylistFilterLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistFilterLogicTest {

    private fun item(id: Long, songId: Long, available: Boolean = true, durationMs: Long = 180_000L) =
        PlaylistSong(
            itemId = id,
            songId = songId,
            position = id.toInt(),
            title = "Track $songId",
            artist = "Artist",
            durationMs = durationMs,
            displayName = "track_$songId.mp3",
            available = available,
        )

    @Test
    fun `visible songs hide filtered available items but keep missing snapshots`() {
        val raw = listOf(
            item(1, 10, available = true),
            item(2, 20, available = true),
            item(3, 30, available = false),
        )
        val visible = PlaylistFilterLogic.visibleSongs(raw, visibleSongIds = setOf(10L))
        assertEquals(listOf(1L, 3L), visible.map { it.itemId })
    }

    @Test
    fun `summary counts visible items and sums only available durations`() {
        val raw = listOf(
            item(1, 10, available = true, durationMs = 60_000L),
            item(2, 20, available = true, durationMs = 120_000L),
            item(3, 30, available = false, durationMs = 90_000L),
        )
        val summary = PlaylistFilterLogic.summary(raw, visibleSongIds = setOf(10L))
        assertEquals(2, summary.songCount)
        assertEquals(60_000L, summary.totalDurationMs)

        val playlist = Playlist(id = 1, name = "P", createdAt = 0, updatedAt = 0, songCount = 3, totalDurationMs = 270_000L)
        val updated = PlaylistFilterLogic.withSummary(playlist, raw, setOf(10L))
        assertEquals(2, updated.songCount)
        assertEquals(60_000L, updated.totalDurationMs)
        assertEquals("P", updated.name)
    }

    @Test
    fun `moving visible item keeps hidden rows in place and reorders display`() {
        val raw = listOf(
            item(1, 10),
            item(2, 20), // hidden
            item(3, 30),
            item(4, 40),
        )
        val visibleIds = setOf(10L, 30L, 40L)
        // Display is [1, 3, 4]. Move 3 (display index 1) down to display index 2.
        val movedDown = PlaylistFilterLogic.moveDisplayed(raw, visibleIds, from = 1, to = 2)
        assertEquals(listOf(1L, 2L, 4L, 3L), movedDown.map { it.itemId })
        assertEquals(listOf(10L, 40L, 30L), PlaylistFilterLogic.visibleSongs(movedDown, visibleIds).map { it.songId })

        // Move 4 (now display index 1) up to display index 0.
        val movedUp = PlaylistFilterLogic.moveDisplayed(movedDown, visibleIds, from = 1, to = 0)
        assertEquals(listOf(4L, 1L, 2L, 3L), movedUp.map { it.itemId })
        assertEquals(listOf(40L, 10L, 30L), PlaylistFilterLogic.visibleSongs(movedUp, visibleIds).map { it.songId })
    }

    @Test
    fun `hidden entries are not lost and invalid moves are no-ops`() {
        val raw = listOf(item(1, 10), item(2, 20), item(3, 30))
        val visibleIds = setOf(10L, 30L)
        assertEquals(3, PlaylistFilterLogic.visibleSongs(raw, visibleIds).size + 1)
        assertTrue(PlaylistFilterLogic.visibleSongs(raw, visibleIds).none { it.itemId == 2L })
        assertTrue(PlaylistFilterLogic.moveDisplayed(raw, visibleIds, 0, 5) === raw)
        assertTrue(PlaylistFilterLogic.moveDisplayed(raw, visibleIds, 1, 1) === raw)
    }
}
