package com.techpalle.rythm

import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.ui.player.nextTrackIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextTrackLogicTest {

    @Test
    fun `middle of queue returns next`() {
        val order = listOf(0, 2, 1)
        assertEquals(2, nextTrackIndex(order, currentIndex = 0, repeat = RepeatMode.OFF, size = 3))
    }

    @Test
    fun `last with repeat off returns null`() {
        val order = listOf(0, 2, 1)
        assertNull(nextTrackIndex(order, currentIndex = 2, repeat = RepeatMode.OFF, size = 3))
    }

    @Test
    fun `last with repeat all wraps`() {
        val order = listOf(0, 2, 1)
        assertEquals(0, nextTrackIndex(order, currentIndex = 2, repeat = RepeatMode.ALL, size = 3))
    }

    @Test
    fun `single song returns null`() {
        val order = listOf(0)
        assertNull(nextTrackIndex(order, currentIndex = 0, repeat = RepeatMode.ALL, size = 1))
    }

    @Test
    fun `shuffled order uses playback order`() {
        val order = listOf(2, 0, 1)
        assertEquals(0, nextTrackIndex(order, currentIndex = 0, repeat = RepeatMode.OFF, size = 3))
        assertEquals(1, nextTrackIndex(order, currentIndex = 1, repeat = RepeatMode.OFF, size = 3))
        assertNull(nextTrackIndex(order, currentIndex = 2, repeat = RepeatMode.OFF, size = 3))
    }
}
