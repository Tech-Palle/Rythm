package com.techpalle.rythm.domain

import com.techpalle.rythm.domain.model.Song

/**
 * Pure queue filtering rules shared by PlaybackController and unit tests.
 * Excluded upcoming entries are removed, while the currently playing entry is
 * kept so it can finish normally and then hand over to the next valid track.
 */
object QueueFilterLogic {

    /**
     * Timeline indices to remove for a queue whose per-entry filter result is
     * [includedInTimeline]. [currentIndex] is always preserved.
     */
    fun indicesToRemove(includedInTimeline: List<Boolean>, currentIndex: Int): List<Int> =
        includedInTimeline.indices.filter { index ->
            index != currentIndex && !includedInTimeline[index]
        }

    /**
     * Keeps the playlist/original-order queue in sync after a filter change.
     * The current track stays until it stops being current; all other excluded
     * entries are dropped.
     */
    fun filterQueueSongs(
        queueSongs: List<Song>,
        settings: LibraryFilterSettings,
        currentSongId: Long?,
    ): List<Song> {
        var keptCurrent = false
        return queueSongs.filter { song ->
            if (LibraryFilter.isIncluded(song, settings)) return@filter true
            // Keep at most one entry for the excluded current song so timeline
            // and original-order queue stay in sync even with duplicates.
            if (song.id == currentSongId && !keptCurrent) {
                keptCurrent = true
                true
            } else {
                false
            }
        }
    }
}
