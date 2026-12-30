package com.techpalle.rythm.ui.library

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Folder
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import java.util.Locale

/** View mode for Library categories that support grid/list layouts (Albums). */
enum class LibraryViewMode { GRID, LIST }

/** Library tabs in tab-row order: For You, Songs, Albums, Artists, Genres, Files. */
enum class LibraryTab {
    FOR_YOU,
    SONGS,
    ALBUMS,
    ARTISTS,
    GENRES,
    FOLDERS,
    ;

    companion object {
        fun fromIndex(index: Int): LibraryTab = entries.getOrElse(index) { SONGS }
    }
}

/** One tab's saved sort choice: a key understood by [LibrarySort] plus direction. */
data class SortChoice(
    val key: String,
    val ascending: Boolean = true,
) {
    companion object {
        fun defaultFor(tab: LibraryTab): SortChoice = when (tab) {
            LibraryTab.FOR_YOU -> SortChoice(LibrarySort.KEY_TITLE)
            LibraryTab.SONGS -> SortChoice(LibrarySort.KEY_TITLE)
            LibraryTab.ALBUMS -> SortChoice(LibrarySort.KEY_TITLE)
            LibraryTab.ARTISTS -> SortChoice(LibrarySort.KEY_NAME)
                        LibraryTab.GENRES -> SortChoice(LibrarySort.KEY_NAME)
                        LibraryTab.FOLDERS -> SortChoice(LibrarySort.KEY_NAME)
                    }
    }
}

/**
 * Pure sorting rules for the Library tabs. String keys compare
 * case-insensitively with the given locale; every comparator ends with a
 * stable tie-breaker so equal items keep a deterministic order.
 */
object LibrarySort {
    const val KEY_TITLE = "title"
    const val KEY_ARTIST = "artist"
    const val KEY_ALBUM = "album"
    const val KEY_DATE_ADDED = "date_added"
    const val KEY_DURATION = "duration"
    const val KEY_YEAR = "year"
    const val KEY_SONG_COUNT = "song_count"
    const val KEY_ALBUM_COUNT = "album_count"
    const val KEY_NAME = "name"
    const val KEY_DATE_CREATED = "date_created"
    const val KEY_DATE_UPDATED = "date_updated"

    fun sortSongs(
        songs: List<Song>,
        choice: SortChoice,
        locale: Locale = Locale.getDefault(),
    ): List<Song> {
        val comparator = when (choice.key) {
            KEY_ARTIST -> compareBy<Song> { it.artist.lower(locale) }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            KEY_ALBUM -> compareBy<Song> { it.album.lower(locale) }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            KEY_DATE_ADDED -> compareBy<Song> { it.dateAdded }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            KEY_DURATION -> compareBy<Song> { it.durationMs }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            else -> compareBy<Song> { it.title.lower(locale) }
                .thenBy { it.artist.lower(locale) }
                .thenBy { it.id }
        }
        return songs.sortedWith(comparator).directed(choice.ascending)
    }

    /**
     * [Album] carries no year of its own, so an album's year is derived from
     * its songs (the latest track year, 0 when unknown) for the year key.
     */
    fun sortAlbums(
        albums: List<Album>,
        songs: List<Song>,
        choice: SortChoice,
        locale: Locale = Locale.getDefault(),
    ): List<Album> {
        val yearByAlbumId = songs
            .filter { it.year > 0 }
            .groupBy { it.albumId }
            .mapValues { (_, albumSongs) -> albumSongs.maxOf { it.year } }

        val comparator = when (choice.key) {
            KEY_ARTIST -> compareBy<Album> { it.artist.lower(locale) }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            KEY_YEAR -> compareBy<Album> { yearByAlbumId[it.id] ?: 0 }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            KEY_SONG_COUNT -> compareBy<Album> { it.songCount }
                .thenBy { it.title.lower(locale) }
                .thenBy { it.id }
            else -> compareBy<Album> { it.title.lower(locale) }
                .thenBy { it.artist.lower(locale) }
                .thenBy { it.id }
        }
        return albums.sortedWith(comparator).directed(choice.ascending)
    }

    fun sortArtists(
        artists: List<Artist>,
        choice: SortChoice,
        locale: Locale = Locale.getDefault(),
    ): List<Artist> {
        val comparator = when (choice.key) {
            KEY_SONG_COUNT -> compareBy<Artist> { it.songCount }
                .thenBy { it.name.lower(locale) }
                .thenBy { it.id }
            KEY_ALBUM_COUNT -> compareBy<Artist> { it.albumCount }
                .thenBy { it.name.lower(locale) }
                .thenBy { it.id }
            else -> compareBy<Artist> { it.name.lower(locale) }
                .thenBy { it.id }
        }
        return artists.sortedWith(comparator).directed(choice.ascending)
    }

    fun sortGenres(
        genres: List<Genre>,
        choice: SortChoice,
        locale: Locale = Locale.getDefault(),
    ): List<Genre> {
        val comparator = when (choice.key) {
            KEY_SONG_COUNT -> compareBy<Genre> { it.songCount }
                .thenBy { it.name.lower(locale) }
                .thenBy { it.id }
            else -> compareBy<Genre> { it.name.lower(locale) }
                .thenBy { it.id }
        }
        return genres.sortedWith(comparator).directed(choice.ascending)
    }

    /**
     * Folders derived from the live MediaStore song list. The folder path is the
     * stable key; the display name is the last path segment. Empty folders are
     * not representable because they contain no indexed songs.
     */
    object FolderLogic {
        fun fromSongs(songs: List<Song>): List<Folder> =
            songs.filter { it.folder.isNotBlank() }
                .groupBy { it.folder }
                .map { (path, items) ->
                    Folder(
                        path = path,
                        name = path.substringAfterLast('/').ifEmpty { path },
                        songCount = items.size,
                    )
                }
                .sortedBy { it.name.lowercase() }

        fun sort(
            folders: List<Folder>,
            choice: SortChoice,
            locale: Locale = Locale.getDefault(),
        ): List<Folder> {
            val comparator = compareBy<Folder> { it.name.lowercase(locale) }
                .thenBy { it.path }
                .thenBy { it.songCount }
            return folders.sortedWith(comparator).directed(choice.ascending)
        }
    }

    /** Locale-aware natural order: "Track 2" before "Track 10". */
    private fun String.lower(locale: Locale): String = lowercase(locale)

    private fun <T> List<T>.directed(ascending: Boolean): List<T> =
        if (ascending) this else reversed()
}
