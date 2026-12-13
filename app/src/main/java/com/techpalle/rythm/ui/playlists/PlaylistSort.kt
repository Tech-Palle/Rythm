package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.SortChoice
import java.util.Locale

/**
 * Pure sorting rules for the playlist list: name, date created,
 * date updated, song count. Same conventions as [LibrarySort].
 */
object PlaylistSort {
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
}
