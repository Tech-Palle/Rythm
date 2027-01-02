package com.techpalle.rythm.ui.theme

import android.graphics.Bitmap
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Half-size snapshot: a quarter of the memory, invisible under a moving wavefront. */
private const val SNAPSHOT_SCALE = 0.5f

/** How far past the top-right corner the circle travels so no old sliver lingers. */
private const val REVEAL_OVERSHOOT = 1.25f

/**
 * Hosts the app theme and plays the app-color change as a circular wave reveal
 * from the bottom-left corner: the old screen is captured, the new color theme
 * is drawn beneath it, and a circle centered on the bottom-left corner grows
 * until it covers the top-right corner. Inside the circle the new theme shows
 * through, led by a glow and ring in the new accent color, so the wave stays
 * clearly visible even when the old and new themes share neutral surfaces. A
 * null [appColorId] means the stored color is not loaded yet; only the neutral
 * window surface is drawn until the first value arrives, which is applied
 * directly without a reveal.
 */
@Composable
fun RythmColorRevealHost(
    appColorId: String?,
    content: @Composable () -> Unit,
) {
    if (appColorId == null) {
        // Surface tokens are identical across palettes, so this never shows the
        // default accent while the persisted color is still loading.
        RythmTheme(appColorId = AppColorPalettes.default.id, animateTokens = false) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        }
        return
    }
    val view = LocalView.current
    var shownColorId by remember { mutableStateOf(appColorId) }
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var revealing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(appColorId) {
        val targetId = appColorId
        if (targetId == shownColorId) return@LaunchedEffect

        // A tap during a running reveal settles it at once, then starts a new reveal
        // from the settled theme so the snapshot never includes the old overlay.
        if (revealing) {
            snapshot = null
            revealing = false
            withFrameNanos { }
            withFrameNanos { }
        }

        val previous = captureScreen(view)
        if (previous == null) {
            shownColorId = targetId
            return@LaunchedEffect
        }

        snapshot = previous
        revealing = true
        progress.snapTo(0f)
        shownColorId = targetId
        // Wait until the new theme is composed and drawn under the snapshot.
        repeat(3) { withFrameNanos { } }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = RythmMotion.COLOR_REVEAL_DURATION_MS,
                easing = RythmMotion.COLOR_REVEAL_EASING,
            ),
        )
        snapshot = null
        revealing = false
    }

    RythmTheme(appColorId = shownColorId, animateTokens = !revealing) {
        Box(Modifier.fillMaxSize()) {
            content()
            snapshot?.let { image ->
                // Read progress only in the draw phase so the reveal never recomposes the app.
                ColorRevealSnapshot(
                    image = image,
                    waveColor = MaterialTheme.colorScheme.primary,
                    progress = { progress.value },
                )
            }
        }
    }
}

@Composable
private fun ColorRevealSnapshot(
    image: ImageBitmap,
    waveColor: Color,
    progress: () -> Float,
) {
    Canvas(Modifier.fillMaxSize()) {
        val p = progress().coerceIn(0f, 1f)
        // Center stays fixed at the bottom-left corner; the radius overshoots the
        // top-right corner so the old screen fully leaves before the clock ends.
        val center = Offset(0f, size.height)
        val radius = hypot(size.width, size.height) * REVEAL_OVERSHOOT * p
        val circle = Path().apply {
            addOval(
                Rect(
                    center.x - radius,
                    center.y - radius,
                    center.x + radius,
                    center.y + radius,
                ),
            )
        }
        // Draw the old screen outside the growing circle; inside it shows the new theme.
        clipPath(circle, clipOp = ClipOp.Difference) {
            drawImage(
                image = image,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
        if (p > 0f && p < 1f && radius > 2f) {
            val fade = (1f - p).coerceIn(0f, 1f)
            // Soft inner glow near the wavefront, in the new accent color.
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color.Transparent,
                    0.70f to Color.Transparent,
                    1f to waveColor.copy(alpha = 0.50f * fade),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            // Bright leading edge so the wave reads clearly on every palette.
            drawCircle(
                color = waveColor.copy(alpha = 0.22f * fade),
                radius = radius,
                center = center,
                style = Stroke(width = 12.dp.toPx()),
            )
            drawCircle(
                color = waveColor.copy(alpha = 0.85f * fade),
                radius = radius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

private fun captureScreen(view: View): ImageBitmap? {
    if (view.width <= 0 || view.height <= 0) return null
    return runCatching {
        val width = (view.width * SNAPSHOT_SCALE).roundToInt()
        val height = (view.height * SNAPSHOT_SCALE).roundToInt()
        if (width <= 0 || height <= 0) return@runCatching null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.scale(SNAPSHOT_SCALE, SNAPSHOT_SCALE)
        view.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
