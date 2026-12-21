package com.techpalle.rythm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.ui.motion.MotionLogic
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.libraryPalette
import kotlin.math.roundToInt

/**
 * Category capsules drawn in strict order: track background, moving indicator, then labels.
 * Labels have no background of their own, so the indicator can never be hidden behind them.
 * The indicator position is read from [position] inside graphicsLayer (no per-frame composition).
 */
@Composable
fun SlidingCapsuleTabs(
    labels: List<Int>,
    selectedIndex: Int,
    position: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val palette = libraryPalette()
    val density = LocalDensity.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
    var stripWidthPx by remember { mutableStateOf(0f) }
    val tabWidthPx = if (labels.isEmpty()) 0f else stripWidthPx / labels.size
    val stripHeight = 34.dp
    val stripHeightPx = with(density) { stripHeight.toPx() }
    val indicatorColor by animateColorAsState(palette.accent, tween(160, easing = RythmMotion.emphasizedEasing), label = "capsuleIndicator")

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onGloballyPositioned { stripWidthPx = it.size.width.toFloat() }
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 1. track background
        Box(
            Modifier
                .fillMaxWidth()
                .height(stripHeight)
                .clip(shape)
                .glassSurface(
                    shape,
                    fill = palette.tabUnselectedFill,
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    elevation = 0.dp,
                ),
        )

        // 2. moving indicator, above the track, below the labels
        if (tabWidthPx > 0f) {
            Box(
                Modifier
                    .width(with(density) { tabWidthPx.toDp() })
                    .height(stripHeight)
                    .graphicsLayer {
                        val pos = position().coerceIn(0f, labels.size.toFloat())
                        translationX = pos * tabWidthPx
                        val off = (pos - pos.toInt()).coerceIn(0f, 1f)
                        scaleX = MotionLogic.indicatorStretch(off, reducedMotion)
                        translationY = if (reducedMotion) 0f else
                            MotionLogic.indicatorJiggle(off * 2f - 1f, false) * 0.5f
                    }
                    .clip(shape)
                    .glassSurface(
                        shape,
                        fill = indicatorColor,
                        borderColor = palette.glassBorder,
                        highlightColor = palette.glassHighlight,
                        elevation = 0.dp,
                    ),
            )
        }

        // 3. transparent label items
        Row(Modifier.fillMaxWidth().height(stripHeight), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, labelRes ->
                val label = stringResource(labelRes)
                val selected = index == selectedIndex
                val textColor by animateColorAsState(
                    if (selected) palette.onAccent else palette.primaryText,
                    tween(160, easing = RythmMotion.emphasizedEasing),
                    label = "capsuleLabel$index",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(stripHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .semantics {
                            contentDescription = label
                            this.selected = selected
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = textColor,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Exposed for tests/measurements: indicator rect in dp for a given page fraction. */
fun capsuleIndicatorRectDp(
    page: Int,
    offsetFraction: Float,
    tabWidthDp: Float,
    stripHeightDp: Float = 34f,
): androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect(
    MotionLogic.indicatorPosition(page, offsetFraction, tabWidthDp),
    0f,
    MotionLogic.indicatorPosition(page, offsetFraction, tabWidthDp) + tabWidthDp,
    stripHeightDp,
)

/** Unused density helper kept private to avoid accidental per-frame allocations. */
@Composable
private fun rememberStripHeightPx(): Float {
    val density = LocalDensity.current
    return remember(density) { with(density) { 34.dp.toPx() } }
}
