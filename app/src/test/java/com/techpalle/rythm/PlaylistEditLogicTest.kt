package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.PlaylistSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistEditLogicTest {
    private fun item(id: Long): PlaylistSong = PlaylistSong(
        itemId = id,
        songId = id + 100,
        position = 0,
        title = "Track $id",
        artist = "Artist",
        durationMs = 1_000L,
        displayName = "Track $id",
        available = true,
    )

    @Test
    fun `move swaps items and clamps out-of-range indexes`() {
        val items = listOf(item(1), item(2), item(3))
        assertEquals(listOf(item(2), item(1), item(3)), PlaylistEditLogic.move(items, 0, 1))
        assertEquals(listOf(item(1), item(3), item(2)), PlaylistEditLogic.move(items, 1, 2))
        assertEquals(items, PlaylistEditLogic.move(items, 0, 0))
        assertEquals(items, PlaylistEditLogic.move(items, -5, 99))
    }

    @Test
    fun `remove drops only the requested item`() {
        val items = listOf(item(1), item(2), item(3))
        assertEquals(listOf(item(1), item(3)), PlaylistEditLogic.remove(items, 2))
        assertEquals(items, PlaylistEditLogic.remove(items, 999))
    }

    @Test
    fun `dragTarget clamps to the playlist bounds`() {
        assertEquals(2, PlaylistEditLogic.dragTarget(index = 1, steps = 1, size = 3))
        assertEquals(0, PlaylistEditLogic.dragTarget(index = 0, steps = -5, size = 3))
        assertEquals(2, PlaylistEditLogic.dragTarget(index = 2, steps = 5, size = 3))
        assertEquals(0, PlaylistEditLogic.dragTarget(index = 0, steps = 0, size = 0))
    }

    @Test
    fun `canSave detects name description artwork and order changes`() {
        val items = listOf(item(1), item(2))
        val originalIds = listOf(1L, 2L)
        assertFalse(
            PlaylistEditLogic.canSave(
                originalName = "Night",
                originalDescription = "note",
                originalArtworkUri = null,
                originalItemIds = originalIds,
                name = "Night",
                description = "note",
                artworkUri = null,
                items = items,
            ),
        )
        assertTrue(
            PlaylistEditLogic.canSave(
                originalName = "Night",
                originalDescription = "note",
                originalArtworkUri = null,
                originalItemIds = originalIds,
                name = "Night ",
                description = "note",
                artworkUri = null,
                items = items,
            ),
        )
        assertTrue(
            PlaylistEditLogic.canSave(
                originalName = "Night",
                originalDescription = "note",
                originalArtworkUri = null,
                originalItemIds = originalIds,
                name = "Night",
                description = "changed",
                artworkUri = null,
                items = items,
            ),
        )
        assertTrue(
            PlaylistEditLogic.canSave(
                originalName = "Night",
                originalDescription = "note",
                originalArtworkUri = null,
                originalItemIds = originalIds,
                name = "Night",
                description = "note",
                artworkUri = "content://art",
                items = items,
            ),
        )
        assertTrue(
            PlaylistEditLogic.canSave(
                originalName = "Night",
                originalDescription = "note",
                originalArtworkUri = null,
                originalItemIds = originalIds,
                name = "Night",
                description = "note",
                artworkUri = null,
                items = listOf(item(2), item(1)),
            ),
        )
    }
}