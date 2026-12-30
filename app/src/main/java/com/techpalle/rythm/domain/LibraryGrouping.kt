package com.techpalle.rythm.domain

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song

/**
 * Groups a song list into the Library's album, artist and genre views.
 * Shared by the raw MediaStore repository and the filtered library snapshot so
 * the two can never disagree about counts or membership.
 */
object LibraryGrouping {
    fun albums(songs: List<Song>): List<Album> {
        val byAlbum = LinkedHashMap<Long, MutableList<Song>>()
        songs.forEach { song ->
            byAlbum.getOrPut(song.albumId) { mutableListOf() }.add(song)
        }
        return byAlbum.map { (id, items) ->
            Album(
                id = id,
                title = items.first().album,
                artist = items.first().artist,
                songCount = items.size,
                artworkUri = items.first().artworkUri,
            )
        }.sortedBy { it.title.lowercase() }
    }

    fun artists(songs: List<Song>): List<Artist> {
        val byArtist = LinkedHashMap<Long, MutableList<Song>>()
        songs.forEach { song ->
            byArtist.getOrPut(song.artistId) { mutableListOf() }.add(song)
        }
        return byArtist.map { (id, items) ->
            Artist(
                id = id,
                name = items.first().artist,
                albumCount = items.map { it.albumId }.distinct().size,
                songCount = items.size,
                artworkUri = items.firstNotNullOfOrNull { it.artworkUri },
            )
        }.sortedBy { it.name.lowercase() }
    }

    fun genres(songs: List<Song>): List<Genre> {
        val byGenre = LinkedHashMap<String, MutableList<Song>>()
        songs.forEach { song ->
            byGenre.getOrPut(song.genre) { mutableListOf() }.add(song)
        }
        return byGenre.map { (name, items) ->
            Genre(id = name.hashCode().toLong(), name = name, songCount = items.size)
        }.sortedBy { it.name.lowercase() }
    }
}
