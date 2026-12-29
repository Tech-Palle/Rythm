package com.techpalle.rythm.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import kotlin.math.abs
import kotlin.math.roundToInt

/** Clamps and quantizes a slider value to [min, max] in [step] increments. */
internal fun snapSliderValue(value: Float, min: Float, max: Float, step: Float): Float {
    if (step <= 0f) return value.coerceIn(min, max)
    val steps = ((value - min) / step).roundToInt()
    return (min + steps * step).coerceIn(min, max)
}

/**
 * Stitch-spec settings slider: thin outlined rounded track, small circular
 * accent thumb, and caller-provided endpoint/scale labels below. Dragging
 * previews snapped values live; release commits once.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsSlider(
    value: Float,
    min: Float,
    max: Float,
    step: Float,
    palette: LibraryPalette,
    label: String,
    valueDescription: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    labels: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val clamped = value.coerceIn(min, max)
    val fraction = if (max > min) (clamped - min) / (max - min) else 0f
    val sliderSteps = ((max - min) / step).roundToInt() - 1
    val thumbRadiusDp = 8.dp
    val trackHeightDp = 6.dp
    val trackCenterYDp = 12.dp
    val borderWidthDp = 0.7.dp
    val inactiveTrackColor = palette.progressTrack
    val trackBorderColor = palette.secondaryText.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                stateDescription = valueDescription
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clamped,
                    range = min..max,
                    steps = sliderSteps.coerceAtLeast(0),
                )
                setProgress { target ->
                    val snapped = snapSliderValue(target, min, max, step)
                    latestOnValueChange(snapped)
                    latestOnValueChangeFinished()
                    true
                }
            }
            .pointerInput(Unit) {
                val thumbRadiusPx = thumbRadiusDp.toPx()
                fun valueAt(x: Float, width: Float): Float {
                    val travel = (width - 2f * thumbRadiusPx).coerceAtLeast(1f)
                    val valueFraction = ((x - thumbRadiusPx) / travel).coerceIn(0f, 1f)
                    return snapSliderValue(min + valueFraction * (max - min), min, max, step)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragging) {
                                latestOnValueChangeFinished()
                            } else if (!change.isConsumed) {
                                latestOnValueChange(valueAt(change.position.x, size.width.toFloat()))
                                latestOnValueChangeFinished()
                            }
                            break
                        }
                        if (change.isConsumed && !dragging) break
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!dragging) {
                            val touchSlop = viewConfiguration.touchSlop
                            if (abs(dx) > touchSlop && abs(dx) >= abs(dy)) {
                                dragging = true
                            } else if (abs(dy) > touchSlop) {
                                // Vertical scroll stays with the surrounding column.
                                break
                            }
                        }
                        if (dragging) {
                            latestOnValueChange(valueAt(change.position.x, size.width.toFloat()))
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val trackHeight = trackHeightDp.toPx()
            val thumbRadius = thumbRadiusDp.toPx()
            val borderWidth = borderWidthDp.toPx()
            val centerY = trackCenterYDp.toPx()
            val trackTop = centerY - trackHeight / 2f
            val width = size.width
            val travel = (width - 2f * thumbRadius).coerceAtLeast(0f)
            val thumbCenterX = thumbRadius + travel * fraction

            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(0f, trackTop),
                size = Size(width, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f),
            )
            if (fraction > 0f) {
                val activeWidth = thumbCenterX.coerceIn(0f, width)
                drawRoundRect(
                    color = palette.accent,
                    topLeft = Offset(0f, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = CornerRadius(minOf(activeWidth, trackHeight) / 2f),
                )
            }
            drawRoundRect(
                color = trackBorderColor,
                topLeft = Offset(borderWidth / 2f, trackTop + borderWidth / 2f),
                size = Size(width - borderWidth, trackHeight - borderWidth),
                cornerRadius = CornerRadius((trackHeight - borderWidth) / 2f),
                style = Stroke(width = borderWidth),
            )
            drawCircle(
                color = palette.accent,
                radius = thumbRadius,
                center = Offset(thumbCenterX, centerY),
            )
        }
        Box(Modifier.fillMaxWidth().padding(top = 20.dp)) {
            labels()
        }
    }
}

/** Label row aligned to the track edges and true center. */
@Composable
fun SettingsSliderLabels(
    start: String,
    middle: String,
    end: String,
    palette: LibraryPalette,
) {
    Box(Modifier.fillMaxWidth()) {
        Text(
            text = start,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            color = palette.secondaryText,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            text = middle,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            color = palette.secondaryText,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        Text(
            text = end,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            color = palette.secondaryText,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}
