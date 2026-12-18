package com.techpalle.rythm.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Fixed "Cinema" Now Playing palette and type scale, taken from
 * `docs/design/CINEMA_PLAYER.md` and the Stitch HTML. The page is always dark, in both system
 * themes, so these colours are intentionally independent of `MaterialTheme.colorScheme`.
 */
object CinemaTokens {
    // Dark player surfaces.
    val Obsidian = Color(0xFF141414)
    val Graphite = Color(0xFF222222)
    val Slate = Color(0xFF303030)
    val SlateHigh = Color(0xFF383838)
    val SlateHighest = Color(0xFF424242)
    val DarkBorder = Color(0xFF3D3D3D)
    val Muted = Color(0xFFB5AFA8)
    val Ivory = Color(0xFFF5F1EB)

    // Brand and playback accents.
    val Coral = Color(0xFFFF795B)
    val Peach = Color(0xFFFFAE91)
    val Terracotta = Color(0xFFC4482D)

    // Light bottom-sheet surfaces.
    val SheetWhite = Color(0xFFFFFFFF)
    val SheetBackground = Color(0xFFF5F1EB)
    val SheetSurface = Color(0xFFEBE4DC)
    val SheetBorder = Color(0xFFDDD4CA)
    val SheetText = Color(0xFF141414)
    val SheetMuted = Color(0xFF5E5852)

    // Glass buttons (backdrop blur is not reproduced; translucent fill only).
    val GlassFill = Graphite.copy(alpha = 0.25f)
    val GlassBorder = Ivory.copy(alpha = 0.20f)
    val GlassHighlight = Ivory.copy(alpha = 0.22f)

    // Buttons.
    val FavouriteFill = SlateHigh.copy(alpha = 0.80f)
    val SkipFill = SlateHighest.copy(alpha = 0.60f)
    val SkipBorder = DarkBorder.copy(alpha = 0.60f)
    val PlayBorder = Obsidian.copy(alpha = 0.20f)
    val PlayHalo = Terracotta.copy(alpha = 0.25f)
    val QueueFill = SlateHigh.copy(alpha = 0.80f)
    val RemainingWave = Muted.copy(alpha = 0.50f)
    /** Deviation from the HTML (terracotta): coral keeps 12sp time text above 4.5:1 on obsidian. */
    val ElapsedTime = Coral

    // Radii.
    val RadiusSmall = 12.dp
    val Radius = 16.dp
    val RadiusLarge = 20.dp
    val RadiusSheet = 24.dp
    val RadiusPill = 9999.dp

    // Layout.
    val PageMargin = 20.dp
    val HeaderTopGap = 8.dp
    val GlassButtonSize = 44.dp
    val GlassTouchSize = 48.dp
    val GlassCorner = 16.dp
    val GlassElevation = 8.dp
    val BadgeHorizontalPadding = 16.dp
    val BadgeVerticalPadding = 4.dp
    val ArtworkSpacerPreferred = 310.dp
    val ArtworkSpacerMin = 96.dp
    val MinSectionGap = 24.dp
    val TrackRowGap = 16.dp
    val TitleArtistGap = 4.dp
    val FavouriteSize = 48.dp
    val FavouriteCorner = 16.dp
    val WaveformHeight = 56.dp
    val WaveformBarMaxHeight = 48.dp
    val WaveformGap = 4.dp
    val WaveformMinBarWidth = 2.dp
    val TimeGap = 8.dp
    val TransportGap = 8.dp
    val MinorControlSize = 44.dp
    val MinorTouchSize = 48.dp
    val MinorCorner = 16.dp
    val SkipSize = 64.dp
    val SkipSizeCompact = 56.dp
    val PlaySize = 80.dp
    val PlaySizeCompact = 72.dp
    val PlayRingWidth = 4.dp
    val TransportToggleIconSize = 24.dp
    val TransportSkipIconSize = 32.dp
    val TransportPlayIconSize = 40.dp
    val TopScrimHeight = 112.dp
    val DockTopPadding = 16.dp
    val DockBottomPadding = 24.dp
    val DockMinHeight = 56.dp
    val DockCorner = 16.dp
    val DockHorizontalPadding = 16.dp
    val DockVerticalPadding = 8.dp
    val QueueIconSize = 20.dp
    val ChevronIconSize = 20.dp
    val SleepDotSize = 8.dp
    val SleepDotInset = 8.dp
    val WaveformPressLift = 0.12f
    val WaveformPressNeighbours = 3

    // Type.
    val Title = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    )
    val TitleCompact = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.25).sp,
    )
    val Subtitle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    )
    val BadgeSource = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )
    val BadgeAlbum = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    )
    val Clock = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    )
    val DockLabel = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )
    val DockTrack = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.25.sp,
    )
    val SheetTitle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )
    /** Sleep Timer sheet: headline and dial value (Playfair 20/26 w600 in the HTML). */
    val SleepTimerHeadline = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    )
    val SheetOption = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.25.sp,
    )
    val QueueTitle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.25.sp,
    )
    val QueueSubtitle = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )
    val QueueDuration = TextStyle(
            fontFamily = SpaceMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum",
        )

        // Up Next dark sheet.
        val UpNextBackground = Obsidian
        val UpNextSurface = Graphite
        val UpNextSurfaceHigh = Slate
        val UpNextSurfaceHighest = SlateHighest
        val UpNextBorder = SheetBorder
        val UpNextText = Ivory
        val UpNextMuted = Muted.copy(alpha = 0.90f)
        val UpNextCoral = Coral
        val UpNextPlayFill = Terracotta
        val UpNextPlayRing = Terracotta.copy(alpha = 0.30f)
        val UpNextGrabber = Muted.copy(alpha = 0.60f)

        // Landscape "Cinema" screen accents (from now-playing-landscape-dark.html).
        val LandscapeAccent = Color(0xFF68D6E2)
        val LandscapeAccentGlow = Color(0xFF37AEB9)
        val LandscapeOnSurface = Color(0xFFE8E1DF)
        val LandscapeOnSurfaceVariant = Color(0xFFD9C2B6)
        val LandscapeSurfaceDim = Color(0xFF151312)
        val LandscapeTrack = Color(0xFF373433)
        val UpNextHeaderFill = Graphite.copy(alpha = 0.25f)
        val UpNextHeaderBorder = Ivory.copy(alpha = 0.20f)
        val UpNextHeaderHighlight = Ivory.copy(alpha = 0.22f)
        val UpNextRowSurface = Graphite
        val UpNextRowHover = SlateHigh
        val UpNextDestructive = Coral.copy(alpha = 0.18f)

        val UpNextLabel = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        )
        val UpNextHeading = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
        )
        val UpNextTitle = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        )
        val UpNextSubtitle = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        )
        val UpNextQueueTitle = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.25.sp,
        )
        val UpNextQueueSubtitle = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        )
        val UpNextTip = TextStyle(
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        )
    }
