package com.techpalle.rythm.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Now Playing spec tokens (from docs/design/SPEC.md). */
object NowPlayingTokens {
    val ScreenHorizontalPadding = 24.dp
    val ScreenTopPadding = 12.dp
    val ScreenBottomPadding = 32.dp

    val KnobWidth = 36.dp
    val KnobHeight = 4.dp
    val KnobTouchHeight = 48.dp

    val ArtworkMaxSize = 340.dp
    val ArtworkCornerRadius = 16.dp
    val ArtworkLandscapeCornerRadius = 12.dp
    val ArtworkShadowElevation = 28.dp
    val ArtworkShadowBlur = 60.dp
    val ArtworkShadowColor = Color.Black.copy(alpha = 0.72f)

    val SectionGap = 24.dp
    val TitleArtistGap = 4.dp
    val SeekBlockGap = 8.dp
    val TransportTopGap = 24.dp
    val ActionTopGap = 24.dp

    val SeekTrackHeight = 4.dp
    val SeekThumbSize = 12.dp
    val SeekTouchHeight = 48.dp

    val TransportSideButtonSize = 48.dp
    val TransportSideIconSize = 32.dp
    val TransportToggleIconSize = 22.dp
    val PlayButtonSize = 68.dp
    val PlayButtonSizeLandscape = 64.dp
    val PlayIconSize = 36.dp
    val PlayIconSizeLandscape = 34.dp

    val ActionIconSize = 22.dp
    val ActionIconSizeLandscape = 20.dp
    val ActionItemGap = 6.dp
    val ActionItemRadius = 12.dp

    /** Design label-md: Inter 12/16/500, 0.02em, tabular figures. */
    val NowPlayingLabel = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.02.sp,
        fontFeatureSettings = "tnum",
    )

    /** Design body-lg: Inter 16/24/400 with the design's zero tracking. */
    val NowPlayingArtist = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
}