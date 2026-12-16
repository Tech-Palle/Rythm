package com.techpalle.rythm.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Fixed dark palette and type scale for the Stitch-designed screens (album/artist/genre
 * details, playlists, favourites, search, sheets). These screens follow the dark Stitch
 * mockups regardless of the system theme; all colors and text styles live here so no
 * composable contains a literal color or font size.
 */
object StitchPalette {
    val background: Color = Color(0xFF141414)
    val surface: Color = Color(0xFF222222)
    val surfaceHigh: Color = Color(0xFF303030)
    val divider: Color = Color(0xFF303030)
    val accent: Color = Color(0xFFFF795B)
    val accentDim: Color = Color(0xFF4A332D)
    val onAccent: Color = Color(0xFF141414)
    val primaryText: Color = Color(0xFFF5F1EB)
    val secondaryText: Color = Color(0xFFB5AFA8)
    val mutedText: Color = Color(0xFF8C8781)
    val danger: Color = Color(0xFFFF7A7A)
    val success: Color = Color(0xFF68B984)
    val glassFill: Color = Color(0xFF222222)
    val glassBorder: Color = Color(0xFF303030)
    val highlightFill: Color = Color(0xFF2A1F1C)
}

object StitchType {
    val screenTitle: TextStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
    )
    val detailTitle: TextStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
    )
    val sectionTitle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    )
    val rowTitle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
    )
    val label: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )
    val body: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
    )
    val meta: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
    )
    val mono: TextStyle = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
    )
}
