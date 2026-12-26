package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song

/**
 * Pure UI math for Playlist Details: pinned-header background fade and the
 * in-playlist search filter. Kept free of Compose/Android types so both rules
 * are unit-testable.
 */
object PlaylistDetailLogic {
    /** Scroll distance (dp) over which the pinned bar's background fades in. */
    const val HEADER_FADE_DISTANCE_DP = 96f

    /**
     * 0 = fully transparent over the hero at rest, 1 = solid bar background.
     * Once the hero item has scrolled out (index > 0) the bar is always solid.
     */
    fun headerBackgroundFraction(
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffsetPx: Int,
        fadeDistancePx: Float,
    ): Float {
        if (firstVisibleItemIndex > 0) return 1f
        if (fadeDistancePx <= 0f) return 1f
        return (firstVisibleItemScrollOffsetPx / fadeDistancePx).coerceIn(0f, 1f)
    }

    /**
     * Case-insensitive match on title, artist and album. Falls back to the
     * snapshot fields stored on [PlaylistSong] when the song is unavailable.
     * A blank query returns every item unchanged.
     */
    fun filterPlaylistSongs(
        items: List<PlaylistSong>,
        query: String,
        songById: (Long) -> Song?,
    ): List<PlaylistSong> {
        val needle = query.trim()
        if (needle.isEmpty()) return items
        return items.filter { item ->
            val song = songById(item.songId)
            val title = song?.title ?: item.title
            val artist = song?.artist ?: item.artist
            val album = song?.album.orEmpty()
            title.contains(needle, ignoreCase = true) ||
                artist.contains(needle, ignoreCase = true) ||
                album.contains(needle, ignoreCase = true)
        }
    }

    /**
     * Songs that can still be added to the playlist: every library song whose id
     * is not already present. Existing membership is checked by song id, so
     * unavailable/relinked rows still block duplicates.
     */
    fun songsNotInPlaylist(
        librarySongs: List<Song>,
        existingPlaylistSongIds: Collection<Long>,
    ): List<Song> {
        val existing = existingPlaylistSongIds.toHashSet()
        return librarySongs.filter { it.id !in existing }
    }

    /** Case-insensitive search over the add-songs picker (title, artist, album). */
    fun filterLibrarySongs(songs: List<Song>, query: String): List<Song> {
        val needle = query.trim()
        if (needle.isEmpty()) return songs
        return songs.filter { song ->
            song.title.contains(needle, ignoreCase = true) ||
                song.artist.contains(needle, ignoreCase = true) ||
                song.album.contains(needle, ignoreCase = true)
        }
    }
}
