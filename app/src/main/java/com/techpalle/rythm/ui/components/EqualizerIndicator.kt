package com.techpalle.rythm.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.RythmTheme

/**
 * Three-bar equalizer shown on the currently playing song only. Bars loop
 * with staggered durations while playing and freeze at fixed heights when
 * paused.
 */
@Composable
fun EqualizerIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val fractions: List<Float> = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "equalizer")
        val first by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar1",
        )
        val second by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 560, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar2",
        )
        val third by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 380, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar3",
        )
        listOf(first, second, third)
    } else {
        listOf(0.55f, 0.85f, 0.4f)
    }

    Row(
        modifier = modifier.height(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        fractions.forEach { fraction ->
            Box(
                Modifier
                    .width(3.dp)
                    .height((16 * fraction).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(barColor),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EqualizerIndicatorPlayingPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        Surface {
            Box(Modifier.padding(16.dp)) {
                EqualizerIndicator(isPlaying = true)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EqualizerIndicatorPausedPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        Surface {
            Box(Modifier.padding(16.dp)) {
                EqualizerIndicator(isPlaying = false)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EqualizerIndicatorIdlePreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        Surface {
            Box(Modifier.padding(16.dp)) {
                // Idle rows render nothing — shown here as a blank slot.
            }
        }
    }
}
