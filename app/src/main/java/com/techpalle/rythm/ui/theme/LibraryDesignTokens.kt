package com.techpalle.rythm.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Palette for the Library tab strip, floating mini player and glass navigation
 * bar. Colors follow the selected [AppColorPalette]; light values keep the same
 * roles with readable contrast. All colours live here so composables never
 * contain literals.
 */
data class LibraryPalette(
    val background: Color,
    val headerTop: Color,
    val headerBottom: Color,
    val divider: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val tabUnselectedFill: Color,
    val tabUnselectedText: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val rowHighlightFill: Color,
    val rowHighlightBorder: Color,
    val miniFill: Color,
    val navFill: Color,
    val navActiveFill: Color,
    val progressTrack: Color,
    val danger: Color,
)

@Composable
fun libraryPalette(): LibraryPalette {
    val theme = LocalRythmAppTheme.current
    val tokens = theme.tokens
    val dark = theme.dark
    val accentDim = tokens.accentDim(dark)
    val elevatedFill = tokens.elevatedFill(dark)
    return LibraryPalette(
        background = tokens.surface,
        headerTop = elevatedFill,
        headerBottom = tokens.surface,
        divider = tokens.outlineVariant,
        glassFill = elevatedFill.copy(alpha = if (dark) 0.92f else 0.95f),
        glassBorder = tokens.outlineVariant,
        glassHighlight = tokens.primary.copy(alpha = if (dark) 0.20f else 0.35f),
        accent = tokens.primary,
        accentDim = accentDim,
        onAccent = tokens.onPrimary,
        tabUnselectedFill = elevatedFill,
        tabUnselectedText = tokens.onSurfaceVariant,
        primaryText = tokens.onSurface,
        secondaryText = tokens.onSurfaceVariant,
        rowHighlightFill = elevatedFill,
        rowHighlightBorder = if (dark) {
            lerp(tokens.surfaceContainerHigh, tokens.primary, 0.35f)
        } else {
            lerp(tokens.primary, Color.White, 0.55f)
        },
        miniFill = elevatedFill,
        navFill = elevatedFill,
        navActiveFill = accentDim,
        progressTrack = tokens.surfaceVariant,
        danger = tokens.error,
    )
}
