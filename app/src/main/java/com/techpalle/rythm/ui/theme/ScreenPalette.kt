package com.techpalle.rythm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Theme-aware counterpart of [StitchPalette]. The Stitch-designed screens
 * (Playlists, Playlist Details, Favourites and the shared Stitch components)
 * used to be hard-coded dark. This palette keeps the exact saffron accent and
 * dark tokens for dark theme, and mirrors the Library light palette when the
 * system is in light theme, so those screens now follow the app theme.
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
fun screenPalette(): ScreenPalette = if (isSystemInDarkTheme()) DarkScreenPalette else LightScreenPalette

private val DarkScreenPalette = ScreenPalette(
    background = Color(0xFF141414),
    surface = Color(0xFF222222),
    surfaceHigh = Color(0xFF303030),
    divider = Color(0xFF303030),
    accent = Color(0xFFFF795B),
    accentDim = Color(0xFF4A332D),
    onAccent = Color.White,
    primaryText = Color(0xFFF5F1EB),
    secondaryText = Color(0xFFB5AFA8),
    mutedText = Color(0xFF8C8781),
    danger = Color(0xFFFF7A7A),
    success = Color(0xFF68B984),
    glassFill = Color(0xFF222222),
    glassBorder = Color(0xFF303030),
    highlightFill = Color(0xFF2A1F1C),
    cardAccentFill = Color(0xFF222222),
)

private val LightScreenPalette = ScreenPalette(
    background = Color(0xFFF5F1EB),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF0E9E2),
    divider = Color(0xFFE3D9D1),
    accent = Color(0xFFFF795B),
    accentDim = Color(0xFFFFE7DF),
    onAccent = Color.White,
    primaryText = Color(0xFF141414),
    secondaryText = Color(0xFF5E5852),
    mutedText = Color(0xFF8C8781),
    danger = Color(0xFFC0392B),
    success = Color(0xFF2E7D4F),
    glassFill = Color(0xF2FFFFFF),
    glassBorder = Color(0xFFE3D9D1),
    highlightFill = Color(0xFFFFE7DF),
    cardAccentFill = Color(0xFFEBE4DC),
)
