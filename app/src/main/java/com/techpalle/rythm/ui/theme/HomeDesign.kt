package com.techpalle.rythm.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Color roles for the Library > For You home screen.
 *
 * Every value derives from the selected [AppColorPalette] through
 * [LocalRythmAppTheme] (dark or light tokens), so the screen follows all app
 * colors and both system themes. With the Coral palette these roles map 1:1 to
 * the Home HTML design tokens (background, surface-container-low cards,
 * outline-variant borders, primary accents). Composables must only reference
 * these roles, never color literals.
 */
@Immutable
data class HomePalette(
    val background: Color,
    /** Card / tile fill (HTML `surface-container-low`). */
    val card: Color,
    /** Raised fill for icon wells and badges. */
    val surface: Color,
    /** Card border base (`outline-variant`) at the HTML opacities. */
    val border: Color,
    val borderStrong: Color,
    val borderMedium: Color,
    val borderSoft: Color,
    val rowDivider: Color,
    val headerDivider: Color,
    val primary: Color,
    val onPrimary: Color,
    val text: Color,
    val textSecondary: Color,
    val tabSelectedFill: Color,
    val tabSelectedBorder: Color,
    val tabSelectedText: Color,
    val tabUnselectedFill: Color,
    val tabUnselectedBorder: Color,
    val tabUnselectedText: Color,
    /** Translucent pill behind the Rediscover eyebrow. */
    val badgeFill: Color,
    /** Translucent circular icon wells on image cards. */
    val iconWellFill: Color,
    /** NEW pill background (`primary` at 15 %). */
    val newBadgeFill: Color,
    /** Artwork border for highlighted rows (`primary` at 40 %). */
    val artworkBorderActive: Color,
    val artworkBorderSoft: Color,
    val artistRingActive: Color,
    val danger: Color,
)

@Composable
fun homePalette(): HomePalette {
    val theme = LocalRythmAppTheme.current
    val tokens = theme.tokens
    val dark = theme.dark
    val border = tokens.outlineVariant
    return HomePalette(
        background = tokens.surface,
        card = tokens.surfaceContainerLow,
        surface = tokens.surface,
        border = border,
        borderStrong = border.copy(alpha = 0.70f),
        borderMedium = border.copy(alpha = 0.60f),
        borderSoft = border.copy(alpha = 0.50f),
        rowDivider = border.copy(alpha = 0.40f),
        headerDivider = border.copy(alpha = 0.50f),
        primary = tokens.primary,
        onPrimary = tokens.onPrimary,
        text = tokens.onSurface,
        textSecondary = tokens.onSurfaceVariant,
        tabSelectedFill = tokens.surfaceContainerHighest,
        tabSelectedBorder = tokens.primary.copy(alpha = 0.60f),
        tabSelectedText = tokens.onSurface,
        tabUnselectedFill = tokens.surfaceContainerLow,
        tabUnselectedBorder = border.copy(alpha = 0.60f),
        tabUnselectedText = tokens.onSurfaceVariant,
        badgeFill = tokens.surfaceContainer.copy(alpha = if (dark) 0.90f else 0.94f),
        iconWellFill = tokens.surface.copy(alpha = if (dark) 0.75f else 0.86f),
        newBadgeFill = tokens.primary.copy(alpha = 0.15f),
        artworkBorderActive = tokens.primary.copy(alpha = 0.40f),
        artworkBorderSoft = border.copy(alpha = 0.50f),
        artistRingActive = tokens.primary.copy(alpha = 0.70f),
        danger = tokens.error,
    )
}

/** Type scale for the For You home screen (Home HTML tokens, Outfit/Playfair/Space Mono). */
object HomeType {
    /** `headline-lg-mobile` used as the compact header title (leading-none). */
    val headerTitle: TextStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp,
    )

    /** `headline-lg-mobile` for the Rediscover hero title. */
    val heroTitle: TextStyle = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    )

    /** `title-lg` — section headers. */
    val sectionTitle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    )

    /** `title-md` — card and row titles. */
    val cardTitle: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )

    /** `body-md`. */
    val body: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    )

    /** `label-sm` — metadata rows. */
    val label: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )

    /** `label-sm` in regular weight (tab labels use Medium via fontWeight override). */
    val labelRegular: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )

    /** `mono-md`. */
    val mono: TextStyle = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    )

    /** `mono-sm` — counts, eyebrows, NEW badge. */
    val monoSmall: TextStyle = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    )

    /** Tab pill label (`label-sm`, Outfit). */
    val tab: TextStyle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )
}

/** Corner shapes for the For You home cards (Home HTML borderRadius tokens). */
object HomeShapes {
    val hero = RoundedCornerShape(20.dp)
    val pill = RoundedCornerShape(999.dp)
    val topTracks = RoundedCornerShape(24.dp)
    val cell = RoundedCornerShape(16.dp)
    val artwork = RoundedCornerShape(6.dp)
    val badge = RoundedCornerShape(6.dp)
    val recentSingle = RoundedCornerShape(24.dp)
    val recentTop = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val recentMiddle = RoundedCornerShape(6.dp)
    val recentBottom = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
}
