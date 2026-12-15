package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.RythmMotion

/**
 * Spec-shaped seek bar: a 4dp track with a 12dp thumb, inside a 48dp touch target. It keeps
 * the existing drag-to-seek and release-to-commit behavior while matching Stitch's thin track
 * and small thumb. No playback logic lives here; the caller still owns the seek event.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    enabled: Boolean = true,
    isLandscape: Boolean = false,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    label: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) RythmMotion.SEEK_THUMB_PRESSED_SCALE else 1f,
        animationSpec = RythmMotion.seekThumbEnlarge(),
        label = "seekThumbScale",
    )
    val density = LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = label
                if (enabled) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        value.coerceIn(0f, 1f),
                        0f..1f,
                    )
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val boxWidth = size.width.toFloat().coerceAtLeast(1f)
                    var isDragging = false
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (!isDragging) {
                                latestOnValueChange(fraction(down.position, boxWidth))
                            }
                            break
                        }
                        val currentWidth = size.width.toFloat().coerceAtLeast(1f)
                        if (
                            !isDragging &&
                            (change.position - down.position).getDistance() > touchSlop
                        ) {
                            isDragging = true
                        }
                        if (isDragging) {
                            latestOnValueChange(fraction(change.position, currentWidth))
                        }
                        change.consume()
                    }
                    latestOnValueChangeFinished()
                }
            }
    ) {
        val trackHeightDp = if (isLandscape) 6.dp else 4.dp
        val trackHeight = with(density) { trackHeightDp.toPx() }
        val trackTop = (size.height - trackHeight) / 2f
        val fraction = value.coerceIn(0f, 1f)
        val width = size.width
        val fillWidth = width * fraction
        val thumbRadiusDp = if (isLandscape) 7.dp else 6.dp
        val thumbRadius = with(density) { (thumbRadiusDp * scale).toPx() }

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, trackTop),
            size = Size(width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f),
        )
        if (fillWidth > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(0f, trackTop),
                size = Size(fillWidth, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f),
            )
        }
        drawCircle(
            color = thumbColor,
            radius = thumbRadius,
            center = Offset(fillWidth, size.height / 2f),
        )
    }
}

private fun fraction(position: Offset, width: Float): Float =
    if (width <= 0f) 0f else position.x.coerceIn(0f, width) / width