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
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.libraryPalette
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * Home title header. Per latest feedback (F): title stays normal size and does not scale down
 * while scrolling. Search stays. Subtitle (if used) remains readable; no large-title snap.
 */
@Composable
fun LargeTitleHeader(
    title: String,
    progress: () -> Float,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    reducedMotion: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    val palette = libraryPalette()
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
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
                modifier = Modifier.align(Alignment.BottomStart),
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
    centeredTitle: Boolean = true,
) {
    val palette = screenPalette()
    val surface = palette.surface
    val density = LocalDensity.current.density
    Row(
        modifier
            .fillMaxWidth()
            .height(HeaderSpacing.HEADER_HEIGHT_DP.dp)
            .drawBehind {
                val f = fraction()
                val bg = surface.copy(alpha = MotionLogic.barScrimAlpha(f))
                drawRect(bg)
                val lineAlpha = MotionLogic.dividerAlpha(f) * 0.35f
                if (lineAlpha > 0f) {
                    drawLine(
                        color = palette.glassBorder.copy(alpha = lineAlpha),
                        start = androidx.compose.ui.geometry.Offset(0f, size.height - 1f),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height - 1f),
                        strokeWidth = 1f,
                    )
                }
            }
            .padding(horizontal = 20.dp, vertical = 4.dp),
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
            textAlign = if (centeredTitle) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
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
