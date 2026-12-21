package com.techpalle.rythm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.motion.MotionLogic
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * H: bottom-only rubber-band overscroll fallback.
 * Uses nested-scroll (not platform OverscrollEffect node API) because the pinned Compose
 * foundation overscroll node API was not safely verifiable in this environment. Decision logged.
 * Keeps default top-edge behavior untouched by only acting when available.y < 0 (past bottom)
 * or when an existing bottom stretch is being released upward.
 */
@Composable
fun Modifier.bottomOverscrollStretch(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetPx = remember { Animatable(0f) }
    val connection = remember(density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = offsetPx.value
                if (current <= 0f) return Offset.Zero
                val dy = available.y
                if (dy > 0f && source == NestedScrollSource.UserInput) {
                    val consume = dy.coerceAtMost(current)
                    scope.launch { offsetPx.snapTo(current - consume) }
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < 0f && source == NestedScrollSource.UserInput) {
                    val viewportPx = with(density) { 800.dp.toPx() }
                    val currentDp = with(density) { offsetPx.value.toDp().value }
                    val rawDp = currentDp + with(density) { abs(dy).toDp().value }
                    val nextDp = MotionLogic.overscrollOffset(rawDp, with(density) { viewportPx.toDp().value })
                    val nextPx = with(density) { nextDp.dp.toPx() }
                    scope.launch { offsetPx.snapTo(nextPx) }
                    return Offset(0f, dy)
                }
                if (dy == 0f && source != NestedScrollSource.UserInput && offsetPx.value > 0f) {
                    scope.launch {
                        offsetPx.animateTo(
                            0f,
                            spring(dampingRatio = MotionLogic.OVERSCROLL_SPRING_DAMPING, stiffness = 500f),
                        )
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetPx.value > 0f) {
                    offsetPx.animateTo(
                        0f,
                        spring(dampingRatio = MotionLogic.OVERSCROLL_SPRING_DAMPING, stiffness = 500f),
                    )
                }
                return Velocity.Zero
            }
        }
    }
    return this
        .nestedScroll(connection)
        .graphicsLayer { translationY = -offsetPx.value }
}
