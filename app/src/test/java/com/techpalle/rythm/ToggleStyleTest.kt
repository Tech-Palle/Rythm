package com.techpalle.rythm

import com.techpalle.rythm.ui.components.toggleStyle
import com.techpalle.rythm.ui.theme.ControlStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToggleStyleTest {

    @Test
    fun `active shows dot and circle at full alpha`() {
        val style = toggleStyle(active = true, enabled = true)
        assertTrue(style.active)
        assertEquals(1f, style.alpha, 0.001f)
        assertTrue(style.showDot)
        assertEquals(ControlStyle.ACTIVE_CIRCLE_ALPHA, style.circleAlpha, 0.001f)
    }

    @Test
    fun `inactive dims to 60 percent without dot or circle`() {
        val style = toggleStyle(active = false, enabled = true)
        assertFalse(style.active)
        assertEquals(ControlStyle.INACTIVE_ALPHA, style.alpha, 0.001f)
        assertFalse(style.showDot)
        assertEquals(0f, style.circleAlpha, 0.001f)
    }

    @Test
    fun `disabled wins over active`() {
        val style = toggleStyle(active = true, enabled = false)
        assertFalse(style.active)
        assertEquals(ControlStyle.DISABLED_ALPHA, style.alpha, 0.001f)
        assertFalse(style.showDot)
        assertEquals(0f, style.circleAlpha, 0.001f)
    }
}
