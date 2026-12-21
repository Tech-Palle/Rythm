package com.techpalle.rythm.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Density
import com.techpalle.rythm.ui.motion.MotionLogic

/**
 * Host-level, non-consuming nested-scroll observer. One instance drives bottom-nav visibility.
 * Never consumes scroll. Nav stays visible for accessibility, overlays, top/end, or short content.
 */
class HideOnScrollController {
    var visible by mutableStateOf(true)
        private set
    private var state = MotionLogic.HideState()

    fun show() {
        visible = true
        state = MotionLogic.HideState()
    }

    fun onPostScroll(
        deltaYPx: Float,
        density: Density,
        atTop: Boolean,
        atEnd: Boolean,
        contentFits: Boolean,
        accessibilityEnabled: Boolean,
        navDragging: Boolean,
        overlayOpen: Boolean,
    ) {
        val deltaDp = with(density) { deltaYPx.toDp().value }
        state = MotionLogic.nextHideState(
            state = state,
            deltaDp = deltaDp,
            atTop = atTop,
            atEnd = atEnd,
            contentFits = contentFits,
            accessibilityEnabled = accessibilityEnabled,
            navDragging = navDragging,
            overlayOpen = overlayOpen,
        )
        visible = state.visible
    }
}

fun hideOnScrollConnection(
    controller: HideOnScrollController,
    density: Density,
    atTop: () -> Boolean = { false },
    atEnd: () -> Boolean = { false },
    contentFits: () -> Boolean = { false },
    accessibilityEnabled: () -> Boolean = { false },
    navDragging: () -> Boolean = { false },
    overlayOpen: () -> Boolean = { false },
): NestedScrollConnection = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        // Scrolling down the list gives negative consumed.y; positive deltaDp means hide.
        controller.onPostScroll(
            deltaYPx = -consumed.y,
            density = density,
            atTop = atTop(),
            atEnd = atEnd(),
            contentFits = contentFits(),
            accessibilityEnabled = accessibilityEnabled(),
            navDragging = navDragging(),
            overlayOpen = overlayOpen(),
        )
        return Offset.Zero
    }
}
