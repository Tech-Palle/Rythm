package com.techpalle.rythm

import com.techpalle.rythm.ui.player.PlayerGestureConfig
import com.techpalle.rythm.ui.player.PlayerSheetValue
import com.techpalle.rythm.ui.player.resolveSheetTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSheetLogicTest {

    @Test
    fun `past threshold expands and below collapses`() {
        assertEquals(
            PlayerSheetValue.Expanded,
            resolveSheetTarget(progress = 0.9f, velocityDpPerSec = 0f, currentlyExpanded = false),
        )
        assertEquals(
            PlayerSheetValue.Collapsed,
            resolveSheetTarget(progress = 0.1f, velocityDpPerSec = 0f, currentlyExpanded = true),
        )
    }

    @Test
    fun `strong upward fling expands even from low progress`() {
        assertEquals(
            PlayerSheetValue.Expanded,
            resolveSheetTarget(
                progress = 0.05f,
                velocityDpPerSec = PlayerGestureConfig.EXPAND_FLING_DP_PER_SEC + 1f,
                currentlyExpanded = false,
            ),
        )
    }

    @Test
    fun `strong downward fling collapses even from high progress`() {
        assertEquals(
            PlayerSheetValue.Collapsed,
            resolveSheetTarget(
                progress = 0.95f,
                velocityDpPerSec = -PlayerGestureConfig.EXPAND_FLING_DP_PER_SEC - 1f,
                currentlyExpanded = true,
            ),
        )
    }

    @Test
    fun `exact threshold keeps the current state`() {
        val at = PlayerGestureConfig.EXPAND_THRESHOLD_FRACTION
        assertEquals(
            PlayerSheetValue.Expanded,
            resolveSheetTarget(progress = at, velocityDpPerSec = 0f, currentlyExpanded = true),
        )
        assertEquals(
            PlayerSheetValue.Collapsed,
            resolveSheetTarget(progress = at, velocityDpPerSec = 0f, currentlyExpanded = false),
        )
    }
}
