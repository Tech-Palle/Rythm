package com.techpalle.rythm.ui.playlists

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.ui.player.UpNextReorderLogic
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlin.math.roundToInt

/**
 * Drag state for the Edit Playlist screen. The held row follows the finger and
 * is lifted, neighbours slide out of the way in real time, and the new order is
 * committed once on drop. Keys are item IDs, never indices.
 */
internal class EditReorderState(
    private val listState: LazyListState,
    private val defaultStridePx: Float,
) {
    var itemCount by mutableIntStateOf(0)
    var onMove: (from: Int, to: Int) -> Unit = { _, _ -> }

    var draggingId by mutableStateOf<Long?>(null)
        private set
    var from by mutableIntStateOf(0)
        private set
    var target by mutableIntStateOf(0)
        private set
    var dragOffsetPx by mutableFloatStateOf(0f)
        private set
    var settleId by mutableStateOf<Long?>(null)
        private set
    var settleFromPx by mutableFloatStateOf(0f)
        private set
    var stridePx by mutableFloatStateOf(defaultStridePx)
        private set

    var listTopPx = 0f
    var listHeightPx = 0f

    private var pointerY = 0f
    private var startContentY = 0f

    private fun measureStridePx(): Float {
        val offsets = listState.layoutInfo.visibleItemsInfo
            .filter { it.key is Long }
            .map { it.offset.toFloat() }
        if (offsets.size >= 2) {
            val distance = offsets[1] - offsets[0]
            if (distance > 0f) return distance
        }
        return defaultStridePx
    }

    private fun contentScrollPx(): Float =
        listState.firstVisibleItemIndex * stridePx + listState.firstVisibleItemScrollOffset

    fun start(id: Long, position: Int, pointerYRoot: Float) {
        settleId = null
        stridePx = measureStridePx()
        draggingId = id
        from = position.coerceIn(0, maxOf(0, itemCount - 1))
        target = from
        pointerY = pointerYRoot
        startContentY = pointerYRoot - listTopPx + contentScrollPx()
        dragOffsetPx = 0f
    }

    fun update(pointerYRoot: Float) {
        if (draggingId == null) return
        pointerY = pointerYRoot
        refresh()
    }

    fun refresh() {
        if (draggingId == null) return
        stridePx = measureStridePx()
        val travel = (pointerY - listTopPx + contentScrollPx()) - startContentY
        target = UpNextReorderLogic.targetPosition(from, travel, stridePx, itemCount)
        dragOffsetPx = UpNextReorderLogic.clampedTravel(travel, from, stridePx, itemCount)
    }

    fun finish() {
        val id = draggingId ?: return
        val destination = target
        settleFromPx = UpNextReorderLogic.settleOffsetPx(dragOffsetPx, stridePx, from, destination)
        draggingId = null
        settleId = id
        if (destination != from) onMove(from, destination)
    }

    fun cancel() {
        val id = draggingId ?: return
        draggingId = null
        settleId = id
        settleFromPx = dragOffsetPx
    }

    fun clearSettle(id: Long) {
        if (settleId == id) settleId = null
    }

    fun isDragging(id: Long): Boolean = draggingId == id

    fun autoScrollDelta(dtSeconds: Float, edgePx: Float, maxSpeedPx: Float): Float {
        if (draggingId == null || listHeightPx <= 0f || edgePx <= 0f) return 0f
        val y = pointerY - listTopPx
        return when {
            y < edgePx && listState.canScrollBackward ->
                -(1f - (y / edgePx).coerceIn(0f, 1f)) * maxSpeedPx * dtSeconds
            y > listHeightPx - edgePx && listState.canScrollForward ->
                ((y - (listHeightPx - edgePx)) / edgePx).coerceIn(0f, 1f) * maxSpeedPx * dtSeconds
            else -> 0f
        }
    }
}

/** Wraps one edit row so it follows the finger, lifts, and lets neighbours make room. */
@Composable
internal fun EditReorderRow(
    item: PlaylistSong,
    position: Int,
    reorder: EditReorderState,
    content: @Composable () -> Unit,
) {
    val id = item.itemId
    val dragActive = reorder.draggingId != null
    val isDragging = reorder.draggingId == id
    val settling = reorder.settleId == id
    val animations = rememberAnimationsEnabled()
    val stride = reorder.stridePx
    val density = LocalDensity.current
    val elevationPx = with(density) { RythmMotion.queueReorderElevation.toPx() }

    val shiftTarget = if (!dragActive || isDragging) {
        0f
    } else {
        UpNextReorderLogic.neighbourShiftPx(position, reorder.from, reorder.target, stride)
    }
    val shift by animateFloatAsState(
        targetValue = shiftTarget,
        animationSpec = if (dragActive && animations) RythmMotion.queueReorderShift else snap(),
        label = "editReorderShift",
    )
    val settle = remember(settling) { Animatable(if (settling) reorder.settleFromPx else 0f) }
    LaunchedEffect(settling) {
        if (settling) {
            settle.animateTo(
                0f,
                animationSpec = if (animations) RythmMotion.queueReorderSettle else snap(),
            )
            reorder.clearSettle(id)
        }
    }
    val lift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = if (animations) RythmMotion.queueReorderLift else snap(),
        label = "editReorderLift",
    )
    val translation = when {
        isDragging -> reorder.dragOffsetPx
        settling -> settle.value
        else -> 0f
    }

    Box(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, (translation + shift).roundToInt()) }
            .graphicsLayer {
                shadowElevation = lift * elevationPx
                val scale = 1f + 0.02f * lift
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .then(if (isDragging) Modifier.zIndex(2f) else Modifier),
    ) {
        content()
    }
}

/** Frame-driven auto-scroll while a row is held near the list boundary. */
@Composable
internal fun EditReorderAutoScroll(
    reorder: EditReorderState,
    listState: LazyListState,
    edgePx: Float,
    maxSpeedPx: Float,
) {
    val dragging = reorder.draggingId != null
    LaunchedEffect(reorder, dragging, edgePx, maxSpeedPx) {
        if (!dragging) return@LaunchedEffect
        var lastFrame = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrame != 0L) {
                    val dt = (frameTimeNanos - lastFrame) / 1_000_000_000f
                    val delta = reorder.autoScrollDelta(dt, edgePx, maxSpeedPx)
                    if (delta != 0f) {
                        listState.dispatchRawDelta(delta)
                        reorder.refresh()
                    }
                }
                lastFrame = frameTimeNanos
            }
        }
    }
}
