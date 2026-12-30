package com.techpalle.rythm.domain

import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Song

/** Aggregated listen statistics for one song (mirrors `song_stats` without Room types). */
data class SongPlayStats(
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val lastSkippedAt: Long? = null,
    val totalListenedMs: Long = 0L,
)

data class HomeTrack(
    val song: Song,
    val playCount: Int,
    val lastPlayedAt: Long?,
)

data class HomeAlbum(
    val album: Album,
    val playCount: Int,
    val lastPlayedAt: Long?,
)

data class HomeRecentSong(
    val song: Song,
    val isNew: Boolean,
)

data class HomeData(
    val rediscover: List<Song> = emptyList(),
    val mostPlayed: List<HomeTrack> = emptyList(),
    val mostPlayedTotalPlays: Int = 0,
    val favourites: List<Song> = emptyList(),
    val recents: List<HomeTrack> = emptyList(),
    val recentsTotal: Int = 0,
    val topTracks: List<HomeTrack> = emptyList(),
    val topTracksPreview: List<HomeTrack> = emptyList(),
    val topAlbums: List<HomeAlbum> = emptyList(),
    val recentlyAdded: List<HomeRecentSong> = emptyList(),
    val recentArtists: List<Artist> = emptyList(),
)

/**
 * Pure list rules for the For You home screen (see docs/DECISIONS.md):
 *
 * - Rediscover: played before, not in the last 60 days (oldest first).
 * - Most played: top 30 by play count, then last played.
 * - Favourites: existing favourites, newest first.
 * - Recents: last played descending.
 * - Top tracks: top 25 by play count, preview 4.
 * - Top albums: top 12 by summed counted plays of their visible songs.
 * - Recently added: latest 18 by date added (seconds); NEW if added in last 7 days.
 * - Recent artists: last 8 distinct artists played.
 *
 * Every list only contains songs from [songs] (the visible library snapshot).
 */
object HomeLogic {
    const val REDISCOVER_DAYS = 60L
    const val NEW_BADGE_DAYS = 7L
    const val MOST_PLAYED_TOP = 30
    const val TOP_TRACKS_TOTAL = 25
    const val TOP_TRACKS_PREVIEW = 4
    const val TOP_ALBUMS_TOTAL = 12
    const val RECENTLY_ADDED_TOTAL = 18
    const val RECENT_ARTISTS_TOTAL = 8
    const val RECENTS_TOTAL = 50
    const val REDISCOVER_TOTAL = 25

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    private val playOrder = compareByDescending<HomeTrack> { it.playCount }
        .thenByDescending { it.lastPlayedAt ?: Long.MIN_VALUE }
        .thenBy { it.song.title.lowercase() }
        .thenBy { it.song.id }

    fun build(
        songs: List<Song>,
        stats: Map<Long, SongPlayStats>,
        favouriteSongs: List<Song>,
        nowMs: Long,
    ): HomeData {
        if (songs.isEmpty()) return HomeData()
        val songsById = songs.associateBy { it.id }
        val tracks = songs.mapNotNull { song ->
            val s = stats[song.id] ?: return@mapNotNull null
            if (s.playCount <= 0 && s.lastPlayedAt == null) return@mapNotNull null
            HomeTrack(song = song, playCount = s.playCount, lastPlayedAt = s.lastPlayedAt)
        }

        val played = tracks.filter { it.playCount > 0 }.sortedWith(playOrder)
        val totalPlays = played.sumOf { it.playCount }

        val topTracks = played.take(TOP_TRACKS_TOTAL)
        val mostPlayed = played.take(MOST_PLAYED_TOP)

        val rediscoverCutoff = nowMs - REDISCOVER_DAYS * DAY_MS
        val rediscover = tracks
            .filter { it.lastPlayedAt != null && it.lastPlayedAt!! <= rediscoverCutoff }
            .sortedWith(
                compareBy<HomeTrack> { it.lastPlayedAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.playCount }
                    .thenBy { it.song.title.lowercase() }
                    .thenBy { it.song.id },
            )
            .take(REDISCOVER_TOTAL)
            .map { it.song }

        val allPlayed = tracks
            .filter { it.lastPlayedAt != null }
            .sortedWith(
                compareByDescending<HomeTrack> { it.lastPlayedAt ?: Long.MIN_VALUE }
                    .thenBy { it.song.title.lowercase() }
                    .thenBy { it.song.id },
            )
        val recents = allPlayed.take(RECENTS_TOTAL)

        // Top albums: sum counted plays of the visible songs belonging to each album.
        val albumPlays = LinkedHashMap<Long, MutableList<HomeTrack>>()
        played.forEach { track ->
            albumPlays.getOrPut(track.song.albumId) { mutableListOf() }.add(track)
        }
        val albumsById = LibraryGrouping.albums(songs).associateBy { it.id }
        val topAlbums = albumPlays.mapNotNull { (albumId, list) ->
            val album = albumsById[albumId] ?: return@mapNotNull null
            HomeAlbum(
                album = album,
                playCount = list.sumOf { it.playCount },
                lastPlayedAt = list.maxOfOrNull { it.lastPlayedAt ?: Long.MIN_VALUE }
                    ?.takeIf { it != Long.MIN_VALUE },
            )
        }.sortedWith(
            compareByDescending<HomeAlbum> { it.playCount }
                .thenByDescending { it.lastPlayedAt ?: Long.MIN_VALUE }
                .thenBy { it.album.title.lowercase() }
                .thenBy { it.album.id },
        ).take(TOP_ALBUMS_TOTAL)

        // Recently added: MediaStore DATE_ADDED is in seconds.
        val nowSec = nowMs / 1000L
        val newCutoffSec = nowSec - NEW_BADGE_DAYS * 24L * 60L * 60L
        val recentlyAdded = songs
            .sortedWith(
                compareByDescending<Song> { it.dateAdded }
                    .thenByDescending { it.id },
            )
            .take(RECENTLY_ADDED_TOTAL)
            .map { song ->
                HomeRecentSong(song = song, isNew = song.dateAdded >= newCutoffSec)
            }

        // Recent artists: first appearance while walking recents (last played desc).
        val songsByArtist = songs.groupBy { it.artistId }
        val recentArtists = allPlayed
            .map { it.song.artistId }
            .distinct()
            .take(RECENT_ARTISTS_TOTAL)
            .mapNotNull { artistId ->
                val artistSongs = songsByArtist[artistId] ?: return@mapNotNull null
                val first = artistSongs.first()
                Artist(
                    id = artistId,
                    name = first.artist,
                    albumCount = artistSongs.map { it.albumId }.distinct().size,
                    songCount = artistSongs.size,
                    artworkUri = artistSongs.firstNotNullOfOrNull { it.artworkUri },
                )
            }

        val favourites = favouriteSongs.filter { it.id in songsById }

        return HomeData(
            rediscover = rediscover,
            mostPlayed = mostPlayed,
            mostPlayedTotalPlays = totalPlays,
            favourites = favourites,
            recents = recents,
            recentsTotal = allPlayed.size,
            topTracks = topTracks,
            topTracksPreview = topTracks.take(TOP_TRACKS_PREVIEW),
            topAlbums = topAlbums,
            recentlyAdded = recentlyAdded,
            recentArtists = recentArtists,
        )
    }
}
