package com.techpalle.rythm

import com.techpalle.rythm.domain.QueueLogic
import com.techpalle.rythm.domain.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepeatModeTest {

    @Test
    fun `cycle goes OFF to ALL to ONE to OFF`() {
        assertEquals(RepeatMode.ALL, QueueLogic.nextRepeatMode(RepeatMode.OFF))
        assertEquals(RepeatMode.ONE, QueueLogic.nextRepeatMode(RepeatMode.ALL))
        assertEquals(RepeatMode.OFF, QueueLogic.nextRepeatMode(RepeatMode.ONE))
    }

    @Test
    fun `mapping matches Media3 Player constants`() {
        // Player.REPEAT_MODE_OFF = 0, REPEAT_MODE_ONE = 1, REPEAT_MODE_ALL = 2.
        assertEquals(0, RepeatMode.OFF.toPlayerRepeatModeValue())
        assertEquals(1, RepeatMode.ONE.toPlayerRepeatModeValue())
        assertEquals(2, RepeatMode.ALL.toPlayerRepeatModeValue())
    }

    @Test
    fun `next index wraps only under repeat all`() {
        assertEquals(0, QueueLogic.nextIndex(2, 3, RepeatMode.ALL))
        assertNull(QueueLogic.nextIndex(2, 3, RepeatMode.OFF))
        assertEquals(2, QueueLogic.nextIndex(2, 3, RepeatMode.ONE))
        assertEquals(1, QueueLogic.nextIndex(0, 3, RepeatMode.OFF))
    }
}
