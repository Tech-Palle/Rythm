package com.techpalle.rythm

import com.techpalle.rythm.domain.QueueLogic
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class QueueLogicTest {

    private fun songs(count: Int) = (1..count).map { n ->
        Song(
            id = n.toLong(),
            title = "Song $n",
            artist = "Artist",
            artistId = 1,
            album = "Album",
            albumId = 1,
            genre = "Genre",
            durationMs = 10_000,
            track = n,
            year = 2024,
            dateAdded = n.toLong(),
            mimeType = "audio/mpeg",
            displayName = "$n.mp3",
            artworkUri = null,
        )
    }

    @Test
    fun buildQueueKeepsStartSongFirst() {
        val input = songs(5)
        val queue = QueueLogic.buildQueue(input, startIndex = 3, shuffle = true, random = Random(42))
        assertEquals(5, queue.size)
        assertEquals(input[3].id, queue.first().id)
        assertEquals(input.map { it.id }.toSet(), queue.map { it.id }.toSet())
    }

    @Test
    fun nextIndexHonoursRepeatModes() {
        assertNull(QueueLogic.nextIndex(2, 3, RepeatMode.OFF))
        assertEquals(0, QueueLogic.nextIndex(2, 3, RepeatMode.ALL))
        assertEquals(2, QueueLogic.nextIndex(2, 3, RepeatMode.ONE))
        assertEquals(1, QueueLogic.nextIndex(0, 3, RepeatMode.OFF))
    }

    @Test
    fun previousIndexWrapsOnlyInRepeatAll() {
        assertEquals(0, QueueLogic.previousIndex(0, 3, RepeatMode.OFF))
        assertEquals(2, QueueLogic.previousIndex(0, 3, RepeatMode.ALL))
        assertEquals(1, QueueLogic.previousIndex(2, 3, RepeatMode.OFF))
    }
}
