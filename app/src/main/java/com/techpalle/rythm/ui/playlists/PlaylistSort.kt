package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import java.util.Locale

/**
 * Pure sorting rules. [sort] handles the playlist list itself; [sortSongs]
 * handles the songs inside one playlist using the same [SortChoice] contract as
 * the Library, plus a [KEY_CUSTOM_ORDER] mode that keeps the stored order.
 */
object PlaylistSort {
    /** Stored (drag-edited) order; the only mode in which drag reorder is offered. */
    const val KEY_CUSTOM_ORDER = "custom_order"

    fun sort(
        playlists: List<Playlist>,
        choice: SortChoice,
        locale: Locale = Locale.getDefault(),
    ): List<Playlist> {
        val comparator = when (choice.key) {
            LibrarySort.KEY_DATE_CREATED -> compareBy<Playlist> { it.createdAt }
                .thenBy { it.name.lowercase(locale) }
                .thenBy { it.id }
            LibrarySort.KEY_DATE_UPDATED -> compareBy<Playlist> { it.updatedAt }
                .thenBy { it.name.lowercase(locale) }
                .thenBy { it.id }
            LibrarySort.KEY_SONG_COUNT -> compareBy<Playlist> { it.songCount }
                .thenBy { it.name.lowercase(locale) }
                .thenBy { it.id }
            else -> compareBy<Playlist> { it.name.lowercase(locale) }
                .thenBy { it.id }
        }
        val sorted = playlists.sortedWith(comparator)
        return if (choice.ascending) sorted else sorted.reversed()
    }

    /**
     * Sorts a playlist's songs by the resolved live song fields, falling back to
     * the stored snapshot for unavailable items. [KEY_CUSTOM_ORDER] returns the
     * input untouched so drag edits stay authoritative in that mode.
     */
    fun sortSongs(
        items: List<PlaylistSong>,
        choice: SortChoice,
        songById: (Long) -> Song?,
        locale: Locale = Locale.getDefault(),
    ): List<PlaylistSong> {
        if (choice.key == KEY_CUSTOM_ORDER) return items
        fun title(item: PlaylistSong) =
            (if (item.available) songById(item.songId)?.title else null) ?: item.title
        fun artist(item: PlaylistSong) =
            (if (item.available) songById(item.songId)?.artist else null) ?: item.artist
        fun album(item: PlaylistSong) =
            if (item.available) songById(item.songId)?.album.orEmpty() else ""
        fun dateAdded(item: PlaylistSong) =
            if (item.available) songById(item.songId)?.dateAdded ?: 0L else 0L
        fun duration(item: PlaylistSong) =
            (if (item.available) songById(item.songId)?.durationMs else null) ?: item.durationMs

        val comparator = when (choice.key) {
            LibrarySort.KEY_ARTIST -> compareBy<PlaylistSong> { artist(it).lowercase(locale) }
                .thenBy { title(it).lowercase(locale) }
                .thenBy { it.itemId }
            LibrarySort.KEY_ALBUM -> compareBy<PlaylistSong> { album(it).lowercase(locale) }
                .thenBy { title(it).lowercase(locale) }
                .thenBy { it.itemId }
            LibrarySort.KEY_DATE_ADDED -> compareBy<PlaylistSong> { dateAdded(it) }
                .thenBy { title(it).lowercase(locale) }
                .thenBy { it.itemId }
            LibrarySort.KEY_DURATION -> compareBy<PlaylistSong> { duration(it) }
                .thenBy { title(it).lowercase(locale) }
                .thenBy { it.itemId }
            else -> compareBy<PlaylistSong> { title(it).lowercase(locale) }
                .thenBy { artist(it).lowercase(locale) }
                .thenBy { it.itemId }
        }
        val sorted = items.sortedWith(comparator)
        return if (choice.ascending) sorted else sorted.reversed()
    }
}
