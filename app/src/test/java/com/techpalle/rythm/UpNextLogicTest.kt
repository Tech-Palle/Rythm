package com.techpalle.rythm

import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.playback.QueueEntry
import com.techpalle.rythm.playback.UpNextLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpNextLogicTest {

    @Test
    fun `upcoming follows sequential order`() {
        assertEquals(
            listOf(2, 3, 4),
            UpNextLogic.upcomingIndices(1, 5, listOf(0, 1, 2, 3, 4), RepeatMode.OFF),
        )
        assertEquals(
            emptyList<Int>(),
            UpNextLogic.upcomingIndices(4, 5, listOf(0, 1, 2, 3, 4), RepeatMode.OFF),
        )
    }

    @Test
    fun `upcoming follows the shuffle order chain`() {
        val shuffleOrder = listOf(2, 0, 4, 1, 3)
        assertEquals(
            listOf(1, 3),
            UpNextLogic.upcomingIndices(4, 5, shuffleOrder, RepeatMode.OFF),
        )
        assertEquals(
            listOf(4, 1, 3),
            UpNextLogic.upcomingIndices(0, 5, shuffleOrder, RepeatMode.OFF),
        )
    }

    @Test
    fun `repeat all wraps through the whole cycle except current`() {
        assertEquals(
            listOf(3, 4, 0, 1),
            UpNextLogic.upcomingIndices(2, 5, listOf(0, 1, 2, 3, 4), RepeatMode.ALL),
        )
    }

    @Test
    fun `repeat one still lists the rest for manual next`() {
        assertEquals(
            listOf(2, 3, 4),
            UpNextLogic.upcomingIndices(1, 5, listOf(0, 1, 2, 3, 4), RepeatMode.ONE),
        )
    }

    @Test
    fun `invalid current index yields nothing`() {
        assertEquals(
            emptyList<Int>(),
            UpNextLogic.upcomingIndices(-1, 5, listOf(0, 1, 2, 3, 4), RepeatMode.OFF),
        )
        assertEquals(
            emptyList<Int>(),
            UpNextLogic.upcomingIndices(0, 0, emptyList(), RepeatMode.OFF),
        )
    }

    @Test
    fun `remove and move do index math`() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "c", "d"), UpNextLogic.removeAt(list, 1))
        assertEquals(list, UpNextLogic.removeAt(list, 9))
        assertEquals(listOf("b", "c", "a", "d"), UpNextLogic.move(list, 0, 2))
        assertEquals(listOf("a", "d", "b", "c"), UpNextLogic.move(list, 3, 1))
        assertEquals(list, UpNextLogic.move(list, 1, 1))
        assertEquals(list, UpNextLogic.move(list, -1, 2))
    }

    @Test
    fun `adjusted current index after removal`() {
        // Removing before current shifts it left.
        assertEquals(1, UpNextLogic.adjustedCurrentIndex(2, 0, 4))
        // Removing current: next entry slides into place.
        assertEquals(2, UpNextLogic.adjustedCurrentIndex(2, 2, 4))
        // Removing current when it was last: fall back to the new last index.
        assertEquals(2, UpNextLogic.adjustedCurrentIndex(3, 3, 3))
        // Removing after current: unchanged.
        assertEquals(1, UpNextLogic.adjustedCurrentIndex(1, 3, 4))
        // Empty queue: nothing left to play.
        assertNull(UpNextLogic.adjustedCurrentIndex(0, 0, 0))
    }

    private fun entry(id: Long) = QueueEntry(
        uid = "uid-$id",
        songId = id,
        title = "t$id",
        artist = "a$id",
        durationMs = 1000,
        artworkUri = null,
    )

    @Test
    fun `track window follows playback order`() {
        val queue = (0L..4L).map { entry(it) }
        val order = listOf(2, 0, 4, 1, 3)

        val window = UpNextLogic.resolveTrackWindow(queue, order, currentIndex = 4, repeat = RepeatMode.OFF)
        assertEquals(0L, window.previous?.songId)
        assertEquals(4L, window.current?.songId)
        assertEquals(1L, window.next?.songId)

        val shuffleStart = UpNextLogic.resolveTrackWindow(queue, order, currentIndex = 2, repeat = RepeatMode.OFF)
        assertEquals(null, shuffleStart.previous)
        assertEquals(2L, shuffleStart.current?.songId)
        assertEquals(0L, shuffleStart.next?.songId)
    }

    @Test
    fun `track window ends are null without repeat all and wrap with it`() {
        val queue = (0L..2L).map { entry(it) }
        val sequential = listOf(0, 1, 2)

        val atStart = UpNextLogic.resolveTrackWindow(queue, sequential, 0, RepeatMode.OFF)
        assertEquals(null, atStart.previous)
        assertEquals(1L, atStart.next?.songId)

        val atEnd = UpNextLogic.resolveTrackWindow(queue, sequential, 2, RepeatMode.OFF)
        assertEquals(1L, atEnd.previous?.songId)
        assertEquals(null, atEnd.next)

        val wrapped = UpNextLogic.resolveTrackWindow(queue, sequential, 2, RepeatMode.ALL)
        assertEquals(0L, wrapped.next?.songId)
        val wrappedPrev = UpNextLogic.resolveTrackWindow(queue, sequential, 0, RepeatMode.ALL)
        assertEquals(2L, wrappedPrev.previous?.songId)
    }
}
