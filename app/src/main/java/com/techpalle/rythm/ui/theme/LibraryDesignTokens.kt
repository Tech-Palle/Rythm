package com.techpalle.rythm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Palette for the Library tab strip, floating mini player and glass navigation
 * bar. Colors follow the Rythm design palette; light values keep the same roles
 * with readable contrast. All colours live here so composables never contain
 * literals.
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
)

@Composable
fun libraryPalette(): LibraryPalette = if (isSystemInDarkTheme()) DarkLibraryPalette else LightLibraryPalette

private val DarkLibraryPalette = LibraryPalette(
    background = Color(0xFF141414),
    headerTop = Color(0xFF222222),
    headerBottom = Color(0xFF141414),
    divider = Color(0xFF303030),
    glassFill = Color(0xEB222222),
    glassBorder = Color(0xFF303030),
    glassHighlight = Color(0x33FFAE91),
    accent = Color(0xFFFF795B),
    accentDim = Color(0xFF4A332D),
    onAccent = Color(0xFFF5F1EB),
    tabUnselectedFill = Color(0xFF222222),
    tabUnselectedText = Color(0xFFB5AFA8),
    primaryText = Color(0xFFF5F1EB),
    secondaryText = Color(0xFFB5AFA8),
    rowHighlightFill = Color(0xFF222222),
    rowHighlightBorder = Color(0xFF4A332D),
    miniFill = Color(0xFF222222),
    navFill = Color(0xFF222222),
    navActiveFill = Color(0xFF4A332D),
    progressTrack = Color(0xFF303030),
)

private val LightLibraryPalette = LibraryPalette(
    background = Color(0xFFF5F1EB),
    headerTop = Color(0xFFFFF8F3),
    headerBottom = Color(0xFFF5F1EB),
    divider = Color(0xFFE3D9D1),
    glassFill = Color(0xF2FFFFFF),
    glassBorder = Color(0xFFE3D9D1),
    glassHighlight = Color(0x80FFAE91),
    accent = Color(0xFFFF795B),
    accentDim = Color(0xFF4A332D),
    onAccent = Color(0xFFF5F1EB),
    tabUnselectedFill = Color(0xFFFFFFFF),
    tabUnselectedText = Color(0xFF5E5852),
    primaryText = Color(0xFF141414),
    secondaryText = Color(0xFF5E5852),
    rowHighlightFill = Color(0xFFFFFFFF),
    rowHighlightBorder = Color(0xFFFFAE91),
    miniFill = Color(0xFFFFFFFF),
    navFill = Color(0xFFFFFFFF),
    navActiveFill = Color(0xFFFFE7DF),
    progressTrack = Color(0xFFE3D9D1),
)
