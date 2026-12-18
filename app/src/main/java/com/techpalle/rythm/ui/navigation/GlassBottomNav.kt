package com.techpalle.rythm.ui.navigation

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.ui.components.glassSurface
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.libraryPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class BottomNavItem<T : Any>(
    val route: T,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun <T : Any> GlassBottomNav(
    items: List<BottomNavItem<T>>,
    selectedRoute: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = libraryPalette()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val barHeight = 68.dp
    val iconSize = 24.dp
    val labelSize = 12.sp
    val pillInset = 4.dp // single token: visible gap on all four sides between pill and outer bar
    val pillShape = RoundedCornerShape(999.dp)

    val targetIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    val lastIndex = (items.lastIndex).coerceAtLeast(0)
    val pillIndex = remember { Animatable(targetIndex.toFloat()) }
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val pressScale = remember { Animatable(1f) }
    var dragging by remember { mutableStateOf(false) }
    var barWidthPx by remember { mutableIntStateOf(0) }
    val itemCount = items.size.coerceAtLeast(1)
    val tabWidthPx = if (itemCount == 0) 0f else barWidthPx.toFloat() / itemCount
    val latestTargetIndex by rememberUpdatedState(targetIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestItems by rememberUpdatedState(items)

    fun springSpec() = if (reduceMotion) {
        spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
    } else {
        spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
    }

    fun animatePillTo(index: Int, from: Float) {
        val distance = index - from
        scope.launch {
            if (reduceMotion) {
                scaleX.snapTo(1f); scaleY.snapTo(1f); pressScale.snapTo(1f)
                pillIndex.animateTo(index.toFloat(), tween(180))
            } else {
                val stretch = pillStretchFactor(distance)
                val squash = pillSquashFactor(distance)
                launch { scaleX.animateTo(stretch, tween(90)); scaleX.animateTo(1f, springSpec()) }
                launch { scaleY.animateTo(squash, tween(90)); scaleY.animateTo(1f, springSpec()) }
                launch { pressScale.animateTo(1f, tween(100)) }
                pillIndex.animateTo(index.toFloat(), springSpec())
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun selectTab(index: Int, from: Float) {
        val routes = items.map { it.route }
        val startRoute = routes.firstOrNull() ?: return
        val action = resolveTabNavigation(
            targetIndex = index,
            currentIndex = targetIndex,
            routes = routes,
            startRoute = startRoute,
        )
        if (action != TabNavAction.NONE && index in routes.indices) {
            onSelect(routes[index])
        }
        animatePillTo(index, from)
    }

    // Sync external selection changes (e.g. back stack) without stealing drag.
    LaunchedEffect(targetIndex, dragging) {
        if (!dragging && pillIndex.value.roundToInt() != targetIndex) {
            animatePillTo(targetIndex, pillIndex.value)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .glassSurface(
                    shape = RoundedCornerShape(999.dp),
                    fill = palette.navFill,
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    elevation = 10.dp,
                )
                .padding(pillInset)
                .onSizeChanged { barWidthPx = it.width }
                .pointerInput(items, barWidthPx, lastIndex, reduceMotion) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val tabW = if (itemCount == 0) 0f else size.width.toFloat() / itemCount
                        if (tabW <= 0f) return@awaitEachGesture
                        val currentPx = pillIndex.value * tabW + tabW / 2f
                        val touchPx = down.position.x
                        val onPill = abs(touchPx - currentPx) <= tabW * 0.65f
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var moved = false
                        var totalDragPx = 0f
                        if (onPill) {
                            dragging = true
                            scope.launch { pressScale.animateTo(1.06f, tween(80)) }
                        }
                        horizontalDrag(down.id) { change ->
                            val dx = change.positionChange().x
                            totalDragPx += dx
                            if (!moved && abs(totalDragPx) > 8f) moved = true
                            if (!moved) return@horizontalDrag
                            if (!dragging) {
                                // start dragging even if touch began slightly off-pill but moved horizontally
                                dragging = true
                                scope.launch { pressScale.animateTo(1.06f, tween(80)) }
                            }
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val deltaTabs = dx / tabW
                            val next = (pillIndex.value + deltaTabs).coerceIn(0f, lastIndex.toFloat())
                            scope.launch { pillIndex.snapTo(next) }
                            if (!reduceMotion) {
                                val dragStretch = 1f + (abs(deltaTabs) * 0.8f).coerceIn(0f, 0.25f)
                                val dragSquash = 1f - (abs(deltaTabs) * 0.4f).coerceIn(0f, 0.08f)
                                scope.launch { scaleX.snapTo(dragStretch); scaleY.snapTo(dragSquash) }
                            }
                        }
                        val velocity = tracker.calculateVelocity().x
                        val upX = down.position.x + totalDragPx
                        val current = latestTargetIndex
                        val routes = latestItems.map { it.route }
                        val startRoute = routes.firstOrNull()
                        if (moved && dragging) {
                            val settle = settleTabIndex(pillIndex.value, velocity, tabW, lastIndex)
                            dragging = false
                            if (startRoute != null) {
                                val action = resolveTabNavigation(settle, current, routes, startRoute)
                                if (action != TabNavAction.NONE && settle in routes.indices) latestOnSelect(routes[settle])
                            }
                            animatePillTo(settle, pillIndex.value)
                        } else {
                            // tap
                            if (dragging) {
                                dragging = false
                                scope.launch { pressScale.animateTo(1f, tween(100)) }
                            }
                            val tappedIndex = ((upX / tabW).toInt()).coerceIn(0, lastIndex)
                            if (startRoute != null) {
                                val action = resolveTabNavigation(tappedIndex, current, routes, startRoute)
                                if (action != TabNavAction.NONE) {
                                    if (tappedIndex in routes.indices) latestOnSelect(routes[tappedIndex])
                                    animatePillTo(tappedIndex, pillIndex.value)
                                } else {
                                    // already selected: relax
                                    scope.launch {
                                        pressScale.animateTo(1f, tween(100))
                                        scaleX.animateTo(1f, springSpec())
                                        scaleY.animateTo(1f, springSpec())
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val tabWidthDp = maxWidth / itemCount

            // Sliding pill (position/scale driven in layout/graphics lambdas - no composition reads).
            // Rect is clamped to inner bounds so overshoot/stretch never crosses the bar border.
            Box(
                Modifier
                    .offset {
                        val xPx = pillIndex.value * tabWidthPx
                        IntOffset(xPx.roundToInt(), 0)
                    }
                    .size(width = tabWidthDp, height = maxHeight)
                    .graphicsLayer {
                        val ps = pressScale.value
                        val sx = scaleX.value * ps
                        val sy = scaleY.value * ps
                        val innerW = tabWidthPx * itemCount
                        val innerH = size.height
                        val cx = pillIndex.value * tabWidthPx + size.width / 2f
                        val cy = innerH / 2f
                        val scaledW = size.width * sx
                        val scaledH = innerH * sy
                        val clampedCx = if (innerW <= scaledW) innerW / 2f else cx.coerceIn(scaledW / 2f, innerW - scaledW / 2f)
                        val clampedCy = if (innerH <= scaledH) innerH / 2f else cy.coerceIn(scaledH / 2f, innerH - scaledH / 2f)
                        translationX = clampedCx - cx
                        translationY = clampedCy - cy
                        this.scaleX = sx
                        this.scaleY = sy
                    }
                    .clip(pillShape)
                    .background(palette.navActiveFill)
            )

            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = selectedRoute == item.route
                    val label = stringResource(item.labelRes)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                this.selected = selected
                                this.role = Role.Tab
                                this.contentDescription = label
                                onClick(label = label) {
                                    val routes = items.map { it.route }
                                    val startRoute = routes.firstOrNull()
                                    if (startRoute != null) {
                                        val action = resolveTabNavigation(index, targetIndex, routes, startRoute)
                                        if (action != TabNavAction.NONE) {
                                            if (index in routes.indices) onSelect(routes[index])
                                            animatePillTo(index, pillIndex.value)
                                        }
                                    }
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Two-layer color crossfade driven by pill position (read in graphicsLayer only).
                        TabContent(
                            icon = item.icon,
                            label = label,
                            color = palette.secondaryText,
                            iconSize = iconSize,
                            labelSize = labelSize,
                            fontWeight = FontWeight.Medium,
                            iconScale = 1f,
                            modifier = Modifier,
                            alphaProvider = { abs(pillIndex.value - index).coerceIn(0f, 1f) },
                        )
                        TabContent(
                            icon = item.icon,
                            label = label,
                            color = palette.accent,
                            iconSize = iconSize,
                            labelSize = labelSize,
                            fontWeight = FontWeight.SemiBold,
                            iconScale = 1.12f,
                            modifier = Modifier,
                            alphaProvider = { (1f - abs(pillIndex.value - index)).coerceIn(0f, 1f) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: androidx.compose.ui.graphics.Color,
    iconSize: androidx.compose.ui.unit.Dp,
    labelSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight,
    iconScale: Float,
    modifier: Modifier = Modifier,
    alphaProvider: () -> Float,
) {
    Column(
        modifier.graphicsLayer { alpha = alphaProvider() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Text(
            text = label,
            fontFamily = OutfitFamily,
            fontWeight = fontWeight,
            fontSize = labelSize,
            color = color,
            maxLines = 1,
        )
    }
}

private fun isReducedMotionEnabled(context: android.content.Context): Boolean {
    val resolver = context.contentResolver
    val duration = try {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    } catch (_: Throwable) {
        1f
    }
    val transition = try {
        Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
    } catch (_: Throwable) {
        1f
    }
    return duration == 0f || transition == 0f
}
