package com.techpalle.rythm.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Cinema" Now Playing palette and type scale, taken from
 * `docs/design/CINEMA_PLAYER.md` and the Stitch HTML. The player is always dark
 * in both system themes, so its colors read the selected [AppColorPalette]'s
 * dark tokens (primary/secondary/surfaces/error). They are animated by
 * [RythmTheme], so switching the app color cross-fades Now Playing too.
 */
object CinemaTokens {
    private val palette: AppColorTokens get() = activeRythmDarkTokens

    // Dark player surfaces.
    val Obsidian: Color get() = palette.surface
    val Graphite: Color get() = palette.surfaceContainerLow
    val Slate: Color get() = palette.surfaceContainer
    val SlateHigh: Color get() = palette.surfaceContainerHigh
    val SlateHighest: Color get() = palette.surfaceContainerHighest
    val DarkBorder: Color get() = palette.outlineVariant
    val Muted: Color get() = palette.onSurfaceVariant
    val Ivory: Color get() = palette.onSurface

    // Brand and playback accents.
    val Coral: Color get() = palette.primary
    val Peach: Color get() = palette.secondary
    val Terracotta: Color get() = palette.primaryContainer

    // Light bottom-sheet surfaces.
    val SheetWhite = Color(0xFFFFFFFF)
    val SheetBackground = Color(0xFFF5F1EB)
    val SheetSurface = Color(0xFFEBE4DC)
    val SheetBorder = Color(0xFFDDD4CA)
    val SheetText = Color(0xFF141414)
    val SheetMuted = Color(0xFF5E5852)

    // Glass buttons (backdrop blur is not reproduced; translucent fill only).
    val GlassFill: Color get() = Graphite.copy(alpha = 0.25f)
    val GlassBorder: Color get() = Ivory.copy(alpha = 0.20f)
    val GlassHighlight: Color get() = Ivory.copy(alpha = 0.22f)

    // Buttons.
    val FavouriteFill: Color get() = SlateHigh.copy(alpha = 0.80f)
    val SkipFill: Color get() = SlateHighest.copy(alpha = 0.60f)
    val SkipBorder: Color get() = DarkBorder.copy(alpha = 0.60f)
    val PlayBorder: Color get() = Obsidian.copy(alpha = 0.20f)
    val PlayHalo: Color get() = Terracotta.copy(alpha = 0.25f)
    val QueueFill: Color get() = SlateHigh.copy(alpha = 0.80f)
    val RemainingWave: Color get() = Muted.copy(alpha = 0.50f)
    val ElapsedTime: Color get() = Coral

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
        val UpNextBackground: Color get() = Obsidian
        val UpNextSurface: Color get() = Graphite
        val UpNextSurfaceHigh: Color get() = Slate
        val UpNextSurfaceHighest: Color get() = SlateHighest
        val UpNextBorder: Color get() = SheetBorder
        val UpNextText: Color get() = Ivory
        val UpNextMuted: Color get() = Muted.copy(alpha = 0.90f)
        val UpNextCoral: Color get() = Coral
        val UpNextPlayFill: Color get() = Terracotta
        val UpNextPlayRing: Color get() = Terracotta.copy(alpha = 0.30f)
        val UpNextGrabber: Color get() = Muted.copy(alpha = 0.60f)

        // Landscape "Cinema" screen accents (from now-playing-landscape-dark.html).
        val LandscapeAccent: Color get() = palette.primary
        val LandscapeAccentGlow: Color get() = palette.primaryContainer
        val LandscapeOnSurface: Color get() = palette.onSurface
        val LandscapeOnSurfaceVariant: Color get() = palette.onSurfaceVariant
        val LandscapeSurfaceDim: Color get() = palette.surfaceDim
        val LandscapeTrack: Color get() = palette.surfaceContainerHighest
        val UpNextHeaderFill: Color get() = Graphite.copy(alpha = 0.25f)
        val UpNextHeaderBorder: Color get() = Ivory.copy(alpha = 0.20f)
        val UpNextHeaderHighlight: Color get() = Ivory.copy(alpha = 0.22f)
        val UpNextRowSurface: Color get() = Graphite
        val UpNextRowHover: Color get() = SlateHigh
        val UpNextDestructive: Color get() = Coral.copy(alpha = 0.18f)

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
