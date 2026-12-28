package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong

/**
 * Pure playlist rules for the shared library filter. Saved rows are never
 * removed; hidden items are simply omitted from the visible/played subset and
 * from displayed counts and durations until the filter is relaxed.
 */
object PlaylistFilterLogic {

    data class Summary(val songCount: Int, val totalDurationMs: Long)

    /**
     * Items shown in the playlist detail. Unavailable (missing-file) snapshots
     * stay visible so the existing dimmed-row behavior is preserved; resolved
     * items are visible only when their song id survives the library filter.
     */
    fun visibleSongs(items: List<PlaylistSong>, visibleSongIds: Set<Long>): List<PlaylistSong> =
        items.filter { !it.available || it.songId in visibleSongIds }

    /** Count includes visible unavailable snapshots, matching existing behavior. */
    fun summary(items: List<PlaylistSong>, visibleSongIds: Set<Long>): Summary {
        val shown = visibleSongs(items, visibleSongIds)
        return Summary(
            songCount = shown.size,
            totalDurationMs = shown.filter { it.available }.sumOf { it.durationMs },
        )
    }

    fun withSummary(playlist: Playlist, items: List<PlaylistSong>, visibleSongIds: Set<Long>): Playlist {
        val summary = summary(items, visibleSongIds)
        return playlist.copy(
            songCount = summary.songCount,
            totalDurationMs = summary.totalDurationMs,
        )
    }

    /**
     * Moves item at [from] to [to] in the displayed (filtered) list while
     * keeping hidden rows in the persisted order. Returns [rawItems] unchanged
     * for invalid indexes. Only meaningful in custom order, where the
     * displayed list is the raw order minus hidden rows.
     */
    fun moveDisplayed(
        rawItems: List<PlaylistSong>,
        visibleSongIds: Set<Long>,
        from: Int,
        to: Int,
    ): List<PlaylistSong> {
        val displayed = visibleSongs(rawItems, visibleSongIds)
        if (from !in displayed.indices || to !in displayed.indices || from == to) return rawItems
        val fromItemId = displayed[from].itemId
        val toItemId = displayed[to].itemId
        val full = rawItems.toMutableList()
        val fromIndex = full.indexOfFirst { it.itemId == fromItemId }
        val toIndex = full.indexOfFirst { it.itemId == toItemId }
        if (fromIndex < 0 || toIndex < 0) return rawItems
        val moved = full.removeAt(fromIndex)
        // Inserting at the target's original index works in both directions:
        // moving down places the item after the target, moving up before it.
        full.add(toIndex.coerceIn(0, full.size), moved)
        return full
    }
}
