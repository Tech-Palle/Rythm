package com.techpalle.rythm.ui.library

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/**
 * Shared scroll signal owned by the navigation host. Library lists publish a
 * 0..1 collapse progress; the header, tab strip, mini player and bottom bar all
 * read the same value so they shrink together instead of fighting each other.
 */
class LibraryScrollCollapse {
    var progress by mutableFloatStateOf(0f)
}

val LocalLibraryScrollCollapse = compositionLocalOf { LibraryScrollCollapse() }

object LibraryScrollLogic {
    /** 0 at the top of a list, 1 once [thresholdPx] has been scrolled. */
    fun progressFor(firstVisibleIndex: Int, scrollOffsetPx: Int, thresholdPx: Float): Float {
        if (firstVisibleIndex > 0) return 1f
        if (thresholdPx <= 0f) return if (scrollOffsetPx > 0) 1f else 0f
        return (scrollOffsetPx.toFloat() / thresholdPx).coerceIn(0f, 1f)
    }

    fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction.coerceIn(0f, 1f)
}
