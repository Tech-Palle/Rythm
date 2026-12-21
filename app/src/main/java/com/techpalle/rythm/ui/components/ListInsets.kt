package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset

/**
 * Constant bottom content padding for scrollables (O).
 * Uses host-provided mini/nav inset when available; adds safety gap so last item is reachable.
 */
@Composable
fun listBottomPadding(extra: Dp = 16.dp): Dp {
    val hostInset = LocalMiniPlayerInset.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val base = if (hostInset > 0.dp) hostInset else navInset
    return base + extra
}

@Composable
fun listBottomContentPadding(
    start: Dp = 0.dp,
    top: Dp = 0.dp,
    end: Dp = 0.dp,
    extraBottom: Dp = 16.dp,
): PaddingValues = PaddingValues(start = start, top = top, end = end, bottom = listBottomPadding(extraBottom))
