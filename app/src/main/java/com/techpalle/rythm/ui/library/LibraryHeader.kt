package com.techpalle.rythm.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.glassSurface
import com.techpalle.rythm.ui.theme.HomeType
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.homePalette
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.libraryPalette

private val HeaderSide = 20.dp

/** Gradient Library header: waveform mark, serif title and a trailing action. */
@Composable
fun LibraryHeader(
    title: String,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = libraryPalette()

    Box(
        modifier
            .fillMaxWidth()
            .background(palette.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = HeaderSide),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .glassSurface(
                        shape = RoundedCornerShape(10.dp),
                        fill = palette.glassFill,
                        borderColor = palette.glassBorder,
                        highlightColor = palette.glassHighlight,
                        elevation = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                WaveformMark(color = palette.accent)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                color = palette.primaryText,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            if (trailing != null) {
                trailing()
            } else {
                Box(
                    Modifier
                        .size(40.dp)
                        .glassSurface(
                            shape = CircleShape,
                            fill = palette.glassFill,
                            borderColor = palette.glassBorder,
                            highlightColor = palette.glassHighlight,
                            elevation = 0.dp,
                        )
                        .clip(CircleShape)
                        .clickable(onClick = onSearchClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.search),
                        tint = palette.secondaryText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Five-bar audio mark drawn inside the header button (no icon dependency). */
@Composable
internal fun WaveformMark(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val barWidth = 2.dp.toPx()
        val gap = 3.dp.toPx()
        val heights = listOf(0.40f, 0.85f, 0.55f, 1.00f, 0.50f)
        val totalWidth = heights.size * barWidth + (heights.size - 1) * gap
        val startX = (size.width - totalWidth) / 2f
        heights.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(
                    x = startX + index * (barWidth + gap),
                    y = (size.height - barHeight) / 2f,
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** Pill tab strip with a liquid-glass sliding selected indicator. */
@Composable
fun LibraryTabStrip(
    labels: List<Int>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Continuous pager position (page + offsetFraction) for finger-following animation. */
    position: (() -> Float)? = null,
) {
    val palette = libraryPalette()
    val pillHeight = 34.dp
    val fontSize = 13.sp
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val tabBounds = remember { mutableStateMapOf<Int, Pair<Int, Int>>() } // x, width in px

    val target = tabBounds[selectedIndex]
    val animatedOffset by animateIntOffsetAsState(
        targetValue = IntOffset(target?.first ?: 0, 0),
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.82f),
        label = "tabIndicatorOffset",
    )
    val animatedWidth by animateDpAsState(
        targetValue = with(density) { (target?.second ?: 0).toDp() },
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.82f),
        label = "tabIndicatorWidth",
    )

    // When a continuous pager position is provided, follow the finger 1:1; otherwise use spring.
    val pos = position?.invoke()
    val indicatorOffset = if (pos != null) {
        val base = pos.toInt().coerceIn(0, labels.lastIndex.coerceAtLeast(0))
        val next = (base + 1).coerceIn(0, labels.lastIndex.coerceAtLeast(0))
        val frac = (pos - base).coerceIn(0f, 1f)
        val b = tabBounds[base]
        val n = tabBounds[next]
        if (b != null && n != null) {
            IntOffset((b.first + (n.first - b.first) * frac).roundToInt(), 0)
        } else animatedOffset
    } else animatedOffset
    val indicatorWidth = if (pos != null) {
        val base = pos.toInt().coerceIn(0, labels.lastIndex.coerceAtLeast(0))
        val next = (base + 1).coerceIn(0, labels.lastIndex.coerceAtLeast(0))
        val frac = (pos - base).coerceIn(0f, 1f)
        val b = tabBounds[base]
        val n = tabBounds[next]
        if (b != null && n != null) with(density) { (b.second + (n.second - b.second) * frac).toDp() } else animatedWidth
    } else animatedWidth

    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(start = HeaderSide, end = HeaderSide, top = 6.dp, bottom = 10.dp),
        ) {
            // 1) Unselected chip fills/borders (behind indicator) - preserves previous design.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                labels.forEachIndexed { index, _ ->
                    val selected = index == selectedIndex
                    Box(
                        Modifier
                            .height(pillHeight)
                            .onGloballyPositioned { coords ->
                                val pPos = coords.positionInParent()
                                tabBounds[index] = pPos.x.roundToInt() to coords.size.width
                            }
                            .glassSurface(
                                shape = RoundedCornerShape(999.dp),
                                fill = if (selected) Color.Transparent else palette.tabUnselectedFill,
                                borderColor = if (selected) Color.Transparent else palette.glassBorder,
                                highlightColor = if (selected) Color.Transparent else palette.glassHighlight,
                                elevation = 0.dp,
                            )
                            .padding(horizontal = 18.dp),
                    ) {
                        // size placeholder (text drawn in top layer)
                        Text(
                            text = stringResource(labels[index]),
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fontSize,
                            color = Color.Transparent,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 2) Moving indicator above fills, below labels (fixes z-order bug).
            if (tabBounds[selectedIndex] != null) {
                Box(
                    Modifier
                        .offset { indicatorOffset }
                        .width(indicatorWidth)
                        .height(pillHeight)
                        .glassSurface(
                            shape = RoundedCornerShape(999.dp),
                            fill = palette.accent,
                            borderColor = palette.accent.copy(alpha = 0.9f),
                            highlightColor = palette.glassHighlight,
                            elevation = 0.dp,
                        ),
                )
            }

            // 3) Labels on top.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                labels.forEachIndexed { index, labelRes ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val targetSelected = if (pos != null) {
                        val base = pos.toInt().coerceIn(0, labels.lastIndex.coerceAtLeast(0))
                        val next = (base + 1).coerceIn(0, labels.lastIndex.coerceAtLeast(0))
                        val frac = (pos - base).coerceIn(0f, 1f)
                        when (index) {
                            base -> 1f - frac
                            next -> frac
                            else -> 0f
                        } > 0.5f
                    } else index == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (targetSelected) palette.onAccent else palette.tabUnselectedText,
                        animationSpec = androidx.compose.animation.core.tween(180),
                        label = "libraryTabTextColor",
                    )
                    Box(
                        Modifier
                            .height(pillHeight)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { onSelect(index) }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fontSize,
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
    HorizontalDivider(color = palette.divider, thickness = 1.dp)
}

/**
 * Library top header styled after the Home design: 32 dp rounded logo, Playfair
 * "Library" title, 40 dp circular search button and pill category tabs (For You,
 * Songs, Albums, Artists, Genres, Files) with a bottom hairline divider.
 */
@Composable
fun LibraryTopHeader(
    title: String,
    labels: List<Int>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = homePalette()
    Column(modifier.fillMaxWidth().background(palette.background)) {
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    WaveformMark(color = palette.primary)
                }
                Text(
                    text = title,
                    style = HomeType.headerTitle,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.card)
                    .border(1.dp, palette.border, CircleShape)
                    .clickable(role = Role.Button, onClick = onSearchClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = palette.text,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, labelRes ->
                val selected = index == selectedIndex
                val shape = RoundedCornerShape(999.dp)
                val fill by animateColorAsState(
                    targetValue = if (selected) palette.tabSelectedFill else palette.tabUnselectedFill,
                    animationSpec = tween(100),
                    label = "libraryTabFill",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) palette.tabSelectedText else palette.tabUnselectedText,
                    animationSpec = tween(100),
                    label = "libraryTabText",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) palette.tabSelectedBorder else palette.tabUnselectedBorder,
                    animationSpec = tween(100),
                    label = "libraryTabBorder",
                )
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(fill)
                        .border(1.dp, borderColor, shape)
                        .clickable(role = Role.Tab) { onSelect(index) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = HomeType.tab,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = palette.headerDivider, thickness = 1.dp)
    }
}
