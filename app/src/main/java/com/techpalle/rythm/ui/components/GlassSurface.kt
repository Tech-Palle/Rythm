package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid-glass look: a translucent tinted fill, a soft shadow and a 1dp border
 * whose top-left edge catches the light. Used by the floating mini player, the
 * bottom navigation pill and the filter pills so they read as one material.
 *
 * The project deliberately avoids a RenderEffect backdrop blur (see
 * docs/design/DIFF.md), so the glass depth comes from layered translucency and
 * the highlight gradient instead. It works identically in light and dark themes
 * because every colour is supplied by [LibraryPalette].
 */
fun Modifier.glassSurface(
    shape: RoundedCornerShape,
    fill: Color,
    borderColor: Color,
    highlightColor: Color,
    elevation: Dp = 8.dp,
): Modifier = this
    .shadow(elevation, shape, clip = false)
    .background(fill, shape)
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(listOf(highlightColor, borderColor, borderColor)),
        shape = shape,
    )
