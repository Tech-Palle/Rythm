package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.PlaylistSong

/**
 * Pure editing helpers for the dedicated Edit Playlist screen. Kept separate from
 * Compose so the reorder/remove/save-dirty rules are unit-testable.
 */
object PlaylistEditLogic {
    fun move(items: List<PlaylistSong>, from: Int, to: Int): List<PlaylistSong> {
        if (items.isEmpty() || from !in items.indices || to !in items.indices) return items
        if (from == to) return items
        val copy = items.toMutableList()
        val item = copy.removeAt(from)
        copy.add(to, item)
        return copy
    }

    fun remove(items: List<PlaylistSong>, itemId: Long): List<PlaylistSong> =
        items.filterNot { it.itemId == itemId }

    fun canSave(
        originalName: String,
        originalDescription: String,
        originalArtworkUri: String?,
        originalItemIds: List<Long>,
        name: String,
        description: String,
        artworkUri: String?,
        items: List<PlaylistSong>,
    ): Boolean =
        name != originalName ||
            description != originalDescription ||
            artworkUri != originalArtworkUri ||
            items.map { it.itemId } != originalItemIds
}