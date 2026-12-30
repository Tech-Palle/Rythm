package com.techpalle.rythm.domain

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song

/**
 * Persisted value for Settings > Library & Scanning:
 * [ignoreShortClipsSeconds] is 0 (off) or 5..120 in 5-second steps; default 30.
 */
data class LibraryFilterSettings(
    val ignoreShortClipsSeconds: Int = DEFAULT_IGNORE_SHORT_CLIPS_SECONDS,
    val skipCallRecordings: Boolean = DEFAULT_SKIP_CALL_RECORDINGS,
) {
    /** Clamps the slider value to 0..120 and rounds it to the nearest 5-second step. */
    fun normalized(): LibraryFilterSettings = copy(
        ignoreShortClipsSeconds = normalizeSeconds(ignoreShortClipsSeconds),
    )

    companion object {
        const val DEFAULT_IGNORE_SHORT_CLIPS_SECONDS = 30
        const val DEFAULT_SKIP_CALL_RECORDINGS = true
        const val MIN_IGNORE_SHORT_CLIPS_SECONDS = 0
        const val MAX_IGNORE_SHORT_CLIPS_SECONDS = 120
        const val STEP_SECONDS = 5

        fun normalizeSeconds(seconds: Int): Int {
            val clamped = seconds.coerceIn(
                MIN_IGNORE_SHORT_CLIPS_SECONDS,
                MAX_IGNORE_SHORT_CLIPS_SECONDS,
            )
            val quantized = ((clamped + STEP_SECONDS / 2) / STEP_SECONDS) * STEP_SECONDS
            return quantized.coerceIn(
                MIN_IGNORE_SHORT_CLIPS_SECONDS,
                MAX_IGNORE_SHORT_CLIPS_SECONDS,
            )
        }
    }
}

/**
 * Duration rule: 0 disables the rule; otherwise audio strictly shorter than
 * the threshold is excluded, while files exactly at the threshold are kept.
 */
object DurationRule {
    fun isIncluded(durationMs: Long, ignoreShortClipsSeconds: Int): Boolean {
        if (ignoreShortClipsSeconds <= 0) return true
        return durationMs >= ignoreShortClipsSeconds * 1_000L
    }
}

/** Filtered snapshot published by the single shared filtering layer. */
data class FilteredLibrary(
    val settings: LibraryFilterSettings = LibraryFilterSettings(),
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val visibleIds: Set<Long> = emptySet(),
) {
    fun songsForAlbum(albumId: Long): List<Song> = songs.filter { it.albumId == albumId }

    fun songsForArtist(artistId: Long): List<Song> = songs.filter { it.artistId == artistId }

    fun songsForGenre(genreId: Long): List<Song> =
        songs.filter { it.genre.hashCode().toLong() == genreId }

    fun albumsForArtist(artistId: Long): List<Album> {
        val ids = songs.filter { it.artistId == artistId }.mapTo(HashSet()) { it.albumId }
        return albums.filter { it.id in ids }
    }
}

/**
 * ONE shared filtering layer used by every library surface, saved views,
 * search and the player queue. Raw library data stays untouched so hidden
 * files are never deleted and saved playlist/favourite entries are preserved.
 */
object LibraryFilter {
    fun isIncluded(song: Song, settings: LibraryFilterSettings): Boolean {
        if (!DurationRule.isIncluded(song.durationMs, settings.ignoreShortClipsSeconds)) return false
        if (settings.skipCallRecordings &&
            com.techpalle.rythm.domain.library.CallRecordingDetector.isCallRecording(
                song.folder,
                song.displayName,
            )
        ) {
            return false
        }
        return true
    }

    fun filter(songs: List<Song>, settings: LibraryFilterSettings): List<Song> {
        if (songs.isEmpty()) return songs
        val normalized = settings.normalized()
        if (normalized.ignoreShortClipsSeconds <= 0 && !normalized.skipCallRecordings) return songs
        return songs.filter { isIncluded(it, normalized) }
    }

    /** Applies the duration filter and derives albums/artists/genres from the surviving songs. */
    fun buildLibrary(songs: List<Song>, settings: LibraryFilterSettings): FilteredLibrary {
        val normalized = settings.normalized()
        val visible = filter(songs, normalized)
        return FilteredLibrary(
            settings = normalized,
            songs = visible,
            albums = LibraryGrouping.albums(visible),
            artists = LibraryGrouping.artists(visible),
            genres = LibraryGrouping.genres(visible),
            visibleIds = visible.mapTo(HashSet()) { it.id },
        )
    }
}
