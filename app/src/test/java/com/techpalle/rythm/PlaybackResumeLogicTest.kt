package com.techpalle.rythm

import com.techpalle.rythm.domain.HeadsetResumeLogic
import com.techpalle.rythm.domain.PlaybackSnapshot
import com.techpalle.rythm.domain.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumeLogicTest {

    @Test
    fun `resume on headset connect only after output-disconnect pause`() {
        val base = HeadsetResumeLogic.shouldResumeOnConnect(
            enabled = true,
            pausedByOutputDisconnect = true,
            userPausedManually = false,
            isPlaying = false,
            playWhenReady = false,
            hasQueue = true,
            inCall = false,
        )
        assertTrue(base)

        assertFalse(base.copy(enabled = false))
        assertFalse(base.copy(pausedByOutputDisconnect = false))
        assertFalse(base.copy(userPausedManually = true))
        assertFalse(base.copy(isPlaying = true))
        assertFalse(base.copy(playWhenReady = true))
        assertFalse(base.copy(hasQueue = false))
        assertFalse(base.copy(inCall = true))
    }

    @Test
    fun `playback snapshot is resumable only with a valid queue and index`() {
        val valid = PlaybackSnapshot(queueIds = listOf(10L, 20L), currentIndex = 1, positionMs = 1234L)
        assertTrue(valid.isResumable())
        assertEquals(RepeatMode.OFF, valid.repeatMode())

        val invalidEmpty = PlaybackSnapshot(queueIds = emptyList(), currentIndex = 0, positionMs = 0L)
        assertFalse(invalidEmpty.isResumable())

        val invalidIndex = PlaybackSnapshot(queueIds = listOf(1L), currentIndex = 3, positionMs = 0L)
        assertFalse(invalidIndex.isResumable())

        val repeatOne = valid.copy(repeatModeName = "ONE")
        assertEquals(RepeatMode.ONE, repeatOne.repeatMode())

        val unknown = valid.copy(repeatModeName = "???")
        assertEquals(RepeatMode.OFF, unknown.repeatMode())
    }

    private fun Boolean.copy(
        enabled: Boolean = true,
        pausedByOutputDisconnect: Boolean = true,
        userPausedManually: Boolean = false,
        isPlaying: Boolean = false,
        playWhenReady: Boolean = false,
        hasQueue: Boolean = true,
        inCall: Boolean = false,
    ): Boolean = HeadsetResumeLogic.shouldResumeOnConnect(
        enabled = enabled,
        pausedByOutputDisconnect = pausedByOutputDisconnect,
        userPausedManually = userPausedManually,
        isPlaying = isPlaying,
        playWhenReady = playWhenReady,
        hasQueue = hasQueue,
        inCall = inCall,
    )
}
