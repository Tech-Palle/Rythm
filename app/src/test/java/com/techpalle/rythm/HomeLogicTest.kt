package com.techpalle.rythm

import com.techpalle.rythm.domain.HomeLogic
import com.techpalle.rythm.domain.SongPlayStats
import com.techpalle.rythm.domain.library.PlayThreshold
import com.techpalle.rythm.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLogicTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L

    private fun song(
        id: Long,
        title: String = "Song $id",
        artistId: Long = id,
        artist: String = "Artist $artistId",
        albumId: Long = id,
        album: String = "Album $albumId",
        dateAdded: Long = 1_600_000_000L,
        durationMs: Long = 200_000L,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        genre = "Genre",
        durationMs = durationMs,
        track = 1,
        year = 2024,
        dateAdded = dateAdded,
        mimeType = "audio/mpeg",
        displayName = "$title.mp3",
        artworkUri = null,
    )

    @Test
    fun `empty library returns an empty snapshot`() {
        val data = HomeLogic.build(
            songs = emptyList(),
            stats = mapOf(1L to SongPlayStats(playCount = 5, lastPlayedAt = now)),
            favouriteSongs = listOf(song(1)),
            nowMs = now,
        )
        assertTrue(data.rediscover.isEmpty())
        assertTrue(data.mostPlayed.isEmpty())
        assertTrue(data.recents.isEmpty())
        assertTrue(data.topTracks.isEmpty())
        assertTrue(data.topAlbums.isEmpty())
        assertTrue(data.recentlyAdded.isEmpty())
        assertTrue(data.recentArtists.isEmpty())
        assertTrue(data.favourites.isEmpty())
    }

    @Test
    fun `most played is top 30 by plays then last played and total sums every counted play`() {
        val songs = (1L..40L).map { song(it) }
        val stats = songs.associate { s ->
            s.id to SongPlayStats(
                playCount = (s.id % 5L).toInt() + 1,
                lastPlayedAt = now - s.id * 1_000L,
            )
        }
        val data = HomeLogic.build(songs, stats, emptyList(), now)

        assertEquals(30, data.mostPlayed.size)
        assertEquals(songs.sumOf { stats.getValue(it.id).playCount }, data.mostPlayedTotalPlays)
        // Sorted by play count desc, then most recent lastPlayedAt.
        val sorted = data.mostPlayed
        sorted.zipWithNext().forEach { (a, b) ->
            assertTrue(a.playCount > b.playCount || (a.playCount == b.playCount && a.lastPlayedAt!! >= b.lastPlayedAt!!))
        }
        // Highest play count is ids 4, 9, 14... (id % 5 == 4 -> 5 plays).
        assertEquals(5, data.mostPlayed.first().playCount)
        assertEquals(4L, data.mostPlayed.first().song.id)
    }

    @Test
    fun `rediscover only has songs not played in 60 days and is oldest first`() {
        val justInside = song(1)
        val exactlyBoundary = song(2)
        val ancient = song(3)
        val neverPlayed = song(4)
        val recent = song(5)
        val stats = mapOf(
            justInside.id to SongPlayStats(playCount = 2, lastPlayedAt = now - 59 * dayMs),
            exactlyBoundary.id to SongPlayStats(playCount = 1, lastPlayedAt = now - 60 * dayMs),
            ancient.id to SongPlayStats(playCount = 9, lastPlayedAt = now - 200 * dayMs),
            recent.id to SongPlayStats(playCount = 4, lastPlayedAt = now - 1_000L),
        )
        val data = HomeLogic.build(
            songs = listOf(justInside, exactlyBoundary, ancient, neverPlayed, recent),
            stats = stats,
            favouriteSongs = emptyList(),
            nowMs = now,
        )
        // Exactly 60 days old counts as "not in the last 60 days"; 59 days does not.
        assertEquals(listOf(3L, 2L), data.rediscover.map { it.id })
        assertTrue(data.rediscover.none { it.id == neverPlayed.id })
        assertTrue(data.rediscover.none { it.id == recent.id })
    }

    @Test
    fun `rediscover is capped at 25 tracks`() {
        val songs = (1L..40L).map { song(it) }
        val stats = songs.associate { it.id to SongPlayStats(playCount = 1, lastPlayedAt = now - 100 * dayMs - it.id) }
        val data = HomeLogic.build(songs, stats, emptyList(), now)
        assertEquals(HomeLogic.REDISCOVER_TOTAL, data.rediscover.size)
        // Oldest first = largest id has the oldest timestamp in this fixture.
        assertEquals(40L, data.rediscover.first().id)
    }

    @Test
    fun `top tracks caps at 25 while preview keeps 4`() {
        val songs = (1L..40L).map { song(it) }
        val stats = songs.associate { it.id to SongPlayStats(playCount = it.id.toInt(), lastPlayedAt = now) }
        val data = HomeLogic.build(songs, stats, emptyList(), now)
        assertEquals(HomeLogic.TOP_TRACKS_TOTAL, data.topTracks.size)
        assertEquals(HomeLogic.TOP_TRACKS_PREVIEW, data.topTracksPreview.size)
        assertEquals(listOf(40L, 39L, 38L, 37L), data.topTracksPreview.map { it.song.id })
    }

    @Test
    fun `recents is last played descending and capped at 50`() {
        val songs = (1L..60L).map { song(it) }
        val stats = songs.associate { it.id to SongPlayStats(playCount = 1, lastPlayedAt = now - it.id) }
        val data = HomeLogic.build(songs, stats, emptyList(), now)
        assertEquals(HomeLogic.RECENTS_TOTAL, data.recents.size)
        assertEquals(60, data.recentsTotal)
        assertEquals((1L..50L).toList(), data.recents.map { it.song.id })
    }

    @Test
    fun `top albums sums counted plays per album and caps at 12`() {
        val songs = (1L..30L).flatMap { index ->
            listOf(
                song(id = index * 10, albumId = index, album = "Album ${index.toString().padStart(2, '0')}"),
                song(id = index * 10 + 1, albumId = index, album = "Album ${index.toString().padStart(2, '0')}"),
            )
        }
        val stats = songs.associate { s ->
            val albumIndex = s.albumId
            s.id to SongPlayStats(playCount = albumIndex.toInt(), lastPlayedAt = now - s.id)
        }
        val data = HomeLogic.build(songs, stats, emptyList(), now)
        assertEquals(HomeLogic.TOP_ALBUMS_TOTAL, data.topAlbums.size)
        // Album 30 has 2 tracks * 30 plays = 60 plays; chips in descending order.
        assertEquals(30L, data.topAlbums.first().album.id)
        assertEquals(60, data.topAlbums.first().playCount)
        assertEquals("Album 30", data.topAlbums.first().album.title)
        val counts = data.topAlbums.map { it.playCount }
        assertEquals(counts.sortedDescending(), counts)
    }

    @Test
    fun `top albums ignores songs without counted plays`() {
        val a = song(1, albumId = 1, album = "A")
        val b = song(2, albumId = 2, album = "B")
        val data = HomeLogic.build(
            songs = listOf(a, b),
            stats = mapOf(1L to SongPlayStats(playCount = 3, lastPlayedAt = now)),
            favouriteSongs = emptyList(),
            nowMs = now,
        )
        assertEquals(listOf(1L), data.topAlbums.map { it.album.id })
    }

    @Test
    fun `recently added returns the latest 18 and marks only the last 7 days as new`() {
        val nowSec = now / 1000L
        val fresh = song(1, dateAdded = nowSec)
        val boundary = song(2, dateAdded = nowSec - 7L * 24 * 3600)
        val stale = song(3, dateAdded = nowSec - 7L * 24 * 3600 - 1)
        val older = (4L..25L).map { song(it, dateAdded = nowSec - 30L * 24 * 3600 - it) }
        val data = HomeLogic.build(
            songs = listOf(older.first(), fresh, stale, boundary) + older.drop(1),
            stats = emptyMap(),
            favouriteSongs = emptyList(),
            nowMs = now,
        )
        assertEquals(HomeLogic.RECENTLY_ADDED_TOTAL, data.recentlyAdded.size)
        // Sorted by dateAdded desc; 7-day boundary is inclusive.
        assertEquals(listOf(1L, 2L, 3L), data.recentlyAdded.take(3).map { it.song.id })
        assertTrue(data.recentlyAdded.first { it.song.id == fresh.id }.isNew)
        assertTrue(data.recentlyAdded.first { it.song.id == boundary.id }.isNew)
        assertTrue(!data.recentlyAdded.first { it.song.id == stale.id }.isNew)
        val dates = data.recentlyAdded.map { it.song.dateAdded }
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun `recent artists are the last 8 distinct artists played`() {
        val songs = (1L..12L).map { song(it, artistId = it, artist = "Artist $it") }
        // Play artists in order 5, 5, 3, 9, 1, 2, 4, 6, 7, 8 — the last 8 distinct are
        // 3, 9, 1, 2, 4, 6, 7, 8 (5 is first and gets dropped when 8 is added after it).
        val order = listOf(5, 5, 3, 9, 1, 2, 4, 6, 7, 8)
        val base = now - 100_000L
        val stats = order.mapIndexed { index, id ->
            id.toLong() to SongPlayStats(playCount = 1, lastPlayedAt = base + index * 1_000L)
        }.toMap()
        val data = HomeLogic.build(songs, stats, emptyList(), now)
        assertEquals(8, data.recentArtists.size)
        assertEquals(listOf(8L, 7L, 6L, 4L, 2L, 1L, 9L, 3L), data.recentArtists.map { it.id })
        assertTrue(data.recentArtists.none { it.id == 5L })
        assertTrue(data.recentArtists.all { it.songCount == 1 })
    }

    @Test
    fun `favourites keep their order but drop songs not in the visible library`() {
        val songs = listOf(song(1), song(2), song(3))
        val data = HomeLogic.build(
            songs = songs,
            stats = emptyMap(),
            favouriteSongs = listOf(song(3), song(99), song(1)),
            nowMs = now,
        )
        assertEquals(listOf(3L, 1L), data.favourites.map { it.id })
    }

    @Test
    fun `songs without stats or with zero plays are not played tracks`() {
        val data = HomeLogic.build(
            songs = listOf(song(1), song(2), song(3)),
            stats = mapOf(1L to SongPlayStats(playCount = 0, lastPlayedAt = null)),
            favouriteSongs = emptyList(),
            nowMs = now,
        )
        assertTrue(data.mostPlayed.isEmpty())
        assertTrue(data.topTracks.isEmpty())
        assertTrue(data.recents.isEmpty())
        assertTrue(data.recentArtists.isEmpty())
    }

    @Test
    fun `play threshold is the smaller of 30 seconds and half the duration`() {
        assertEquals(30_000L, PlayThreshold.thresholdMs(600_000L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(60_000L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(61_000L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(0L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(-5L))
        assertEquals(15_020L, PlayThreshold.thresholdMs(30_041L))
        assertEquals(5_000L, PlayThreshold.thresholdMs(10_000L))
    }
}
