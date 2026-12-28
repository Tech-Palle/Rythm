package com.techpalle.rythm.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Theme-aware counterpart of [StitchPalette] for the Stitch-designed screens
 * (Playlists, Playlist Details, Favourites, Settings, About and the shared
 * Stitch components). Every token derives from the selected [AppColorPalette],
 * so the app color setting reaches all of these screens.
 */
data class ScreenPalette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val divider: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val danger: Color,
    val success: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val highlightFill: Color,
    /** Card/container fill: secondary container in light theme, dark card surface in dark theme. */
    val cardAccentFill: Color,
)

@Composable
fun screenPalette(): ScreenPalette {
    val theme = LocalRythmAppTheme.current
    val tokens = theme.tokens
    val dark = theme.dark
    val accentDim = tokens.accentDim(dark)
    return ScreenPalette(
        background = tokens.surface,
        surface = tokens.elevatedFill(dark),
        surfaceHigh = tokens.surfaceContainer,
        divider = tokens.outlineVariant,
        accent = tokens.primary,
        accentDim = accentDim,
        onAccent = tokens.onPrimary,
        primaryText = tokens.onSurface,
        secondaryText = tokens.onSurfaceVariant,
        mutedText = lerp(tokens.onSurfaceVariant, tokens.surface, 0.30f),
        danger = tokens.error,
        success = if (dark) Color(0xFF68B984) else Color(0xFF2E7D4F),
        glassFill = tokens.elevatedFill(dark).copy(alpha = if (dark) 1f else 0.95f),
        glassBorder = tokens.outlineVariant,
        highlightFill = accentDim,
        cardAccentFill = tokens.surfaceContainer,
    )
}
