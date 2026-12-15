package com.techpalle.rythm.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlin.math.abs

/**
 * Cinema waveform seek bar: 36 decorative bars, 56dp tall, drag-to-scrub with commit on
 * release. The bar heights come from [WaveformShape] (deterministic per song), never audio
 * analysis. Pressing lifts the bars within three positions of the finger.
 */
@Composable
fun WaveformSeekBar(
    value: Float,
    heights: List<Float>,
    durationMs: Long,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val animations = rememberAnimationsEnabled()
    var pressed by remember { mutableStateOf(false) }
    var pressedX by remember { mutableFloatStateOf(0f) }
    val lift by animateFloatAsState(
        targetValue = if (pressed && animations) 1f else 0f,
        animationSpec = RythmMotion.seekThumbEnlarge(),
        label = "waveformLift",
    )
    val density = LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }
    val backLabel = stringResource(R.string.seek_back_10)
    val forwardLabel = stringResource(R.string.seek_forward_10)
    val latestValue by rememberUpdatedState(value)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    fun seekBy(seconds: Long) {
        val dur = latestDurationMs
        if (dur <= 0L) return
        val step = (seconds * 1000f) / dur.toFloat()
        latestOnValueChange((latestValue + step).coerceIn(0f, 1f))
        latestOnValueChangeFinished()
    }

    Canvas(
        modifier
            .height(CinemaTokens.WaveformHeight)
            .semantics {
                contentDescription = label
                if (enabled) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        value.coerceIn(0f, 1f),
                        0f..1f,
                    )
                    setProgress { target ->
                        latestOnValueChange(target.coerceIn(0f, 1f))
                        latestOnValueChangeFinished()
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(backLabel) {
                            if (durationMs > 0L) {
                                seekBy(-10)
                                true
                            } else {
                                false
                            }
                        },
                        CustomAccessibilityAction(forwardLabel) {
                            if (durationMs > 0L) {
                                seekBy(10)
                                true
                            } else {
                                false
                            }
                        },
                    )
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val boxWidth = size.width.toFloat().coerceAtLeast(1f)
                    var isDragging = false
                    pressedX = down.position.x.coerceIn(0f, boxWidth)
                    pressed = true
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
                        pressedX = change.position.x.coerceIn(0f, currentWidth)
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
                    pressed = false
                    latestOnValueChangeFinished()
                }
            },
    ) {
        val bars = heights.ifEmpty { WaveformShape.REFERENCE }
        val count = bars.size
        val gap = CinemaTokens.WaveformGap.toPx()
        val minBarWidth = CinemaTokens.WaveformMinBarWidth.toPx()
        val computedBar = (size.width - gap * (count - 1)) / count
        val barWidth = computedBar.coerceAtLeast(minBarWidth)
        val actualGap = if (computedBar >= minBarWidth) {
            gap
        } else {
            ((size.width - barWidth * count) / (count - 1).coerceAtLeast(1))
                .coerceIn(0f, gap)
        }
        val totalWidth = barWidth * count + actualGap * (count - 1)
        val startX = (size.width - totalWidth) / 2f
        val maxBarHeight = CinemaTokens.WaveformBarMaxHeight.toPx()
        val progressX = value.coerceIn(0f, 1f) * size.width
        val centreY = size.height / 2f
        val liftAmount = if (animations) lift else 0f
        val step = barWidth + actualGap

        bars.forEachIndexed { index, fraction ->
            val centreX = startX + index * step + barWidth / 2f
            val played = centreX <= progressX
            var barHeight = maxBarHeight * fraction.coerceIn(0f, 1f)
            if (liftAmount > 0f) {
                val distanceBars = if (step > 0f) {
                    abs(centreX - pressedX) / step
                } else {
                    Float.MAX_VALUE
                }
                val proximity = (1f - distanceBars / (CinemaTokens.WaveformPressNeighbours + 1))
                    .coerceIn(0f, 1f)
                barHeight *= 1f + CinemaTokens.WaveformPressLift * liftAmount * proximity
            }
            drawRoundRect(
                color = if (played) CinemaTokens.Terracotta else CinemaTokens.RemainingWave,
                topLeft = Offset(centreX - barWidth / 2f, centreY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

private fun fraction(position: Offset, width: Float): Float =
    if (width <= 0f) 0f else position.x.coerceIn(0f, width) / width
