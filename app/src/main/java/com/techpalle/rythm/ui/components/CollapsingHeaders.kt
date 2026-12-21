package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.motion.MotionLogic
import com.techpalle.rythm.ui.theme.HeaderSpacing
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.libraryPalette
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * Large "Library" title that scales into a compact title via graphicsLayer only.
 * [progress] is read inside graphicsLayer/drawBehind, so scrolling never re-measures text.
 */
@Composable
fun LargeTitleHeader(
    title: String,
    progress: () -> Float,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    reducedMotion: Boolean = false,
) {
    val palette = libraryPalette()
    Box(
        modifier
            .fillMaxWidth()
            .height(112.dp)
            .drawBehind {
                // the bar background settles to the surface token as the title collapses
                val a = 0.92f * MotionLogic.progress(progress(), 0f, 1f)
                drawRect(palette.background.copy(alpha = a))
            }
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                color = palette.primaryText,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        val p = progress()
                        scaleX = MotionLogic.titleScale(p, reducedMotion)
                        scaleY = scaleX
                        translationY = -p * 12f
                    }
                    .semantics { heading() },
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(
                icon = Icons.Filled.Search,
                contentDescription = stringResource(R.string.search),
                onClick = onSearchClick,
                size = 48.dp,
                iconSize = 20.dp,
            )
        }
        if (subtitle != null) {
            Text(
                subtitle,
                color = palette.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .graphicsLayer { alpha = MotionLogic.subtitleAlpha(progress()) },
            )
        }
    }
}

/**
 * Pinned detail top bar. Back and overflow never move. The bar title fades in and rises only
 * during the handoff range; the big title below the artwork fades out over the same range.
 */
@Composable
fun DetailTopBar(
    title: String,
    fraction: () -> Float,
    onBack: () -> Unit,
    onOverflow: (() -> Unit)?,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val palette = screenPalette()
    val surface = palette.surface
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current.density
    Row(
        modifier
            .fillMaxWidth()
            .height(HeaderSpacing.HEADER_HEIGHT_DP.dp + statusTop)
            .drawBehind {
                val f = fraction()
                drawRect(surface.copy(alpha = MotionLogic.barScrimAlpha(f)))
                val dividerAlpha = MotionLogic.dividerAlpha(f)
                if (dividerAlpha > 0f) {
                    drawLine(
                        color = palette.glassBorder.copy(alpha = dividerAlpha),
                        start = androidx.compose.ui.geometry.Offset(0f, size.height),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                        strokeWidth = 1f,
                    )
                }
            }
            .padding(top = HeaderSpacing.HEADER_TOP_DP.dp + statusTop, start = 20.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack,
            size = 48.dp,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = palette.primaryText,
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    val f = fraction()
                    alpha = MotionLogic.barTitleAlpha(f)
                    translationY = MotionLogic.barTitleOffsetDp(f) * density
                    if (!reducedMotion) {
                        val s = 0.97f + 0.03f * MotionLogic.barTitleAlpha(f)
                        scaleX = s
                        scaleY = s
                    }
                }
                .semantics { heading() },
        )
        if (onOverflow != null) {
            GlassIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.overflow_menu),
                onClick = onOverflow,
                size = 48.dp,
            )
        } else {
            Spacer(Modifier.width(48.dp))
        }
    }
}
