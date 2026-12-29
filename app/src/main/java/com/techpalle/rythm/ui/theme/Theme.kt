package com.techpalle.rythm.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Duration of the graceful color cross-fade when the app color changes. */
private const val APP_COLOR_TRANSITION_MS = 500

/**
 * App theme. The Material color scheme and every screen palette come from the
 * selected [AppColorPalette] ([appColorId]) for the current light/dark mode.
 *
 * Tokens are animated here once, so all downstream palettes (library, screen,
 * Material) cross-fade together with no extra animation code per screen.
 *
 * [dynamicColor] is kept for call-site compatibility (previews pass false);
 * the explicit app color always wins over wallpaper colors.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun RythmTheme(
    appColorId: String = AppColorPalettes.default.id,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    /** When false, tokens snap to the new palette at once (used under the circular reveal). */
    animateTokens: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = AppColorPalettes.byId(appColorId)
    val target = if (darkTheme) palette.dark else palette.light
    val tokens = if (animateTokens) animateAppColorTokens(target) else target
    // Always-dark players (Now Playing, sheets, skin previews) follow the palette's dark tokens.
    val darkTokens = if (animateTokens) animateAppColorTokens(palette.dark) else palette.dark
    SideEffect { activeRythmDarkTokens = darkTokens }
    val resolved = RythmAppTheme(palette = palette, dark = darkTheme, tokens = tokens)
    val colorScheme = tokens.toColorScheme(darkTheme)

    CompositionLocalProvider(LocalRythmAppTheme provides resolved) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}

/** Resolved palette for the current composition: selected color + animated tokens. */
val LocalRythmAppTheme = staticCompositionLocalOf {
    RythmAppTheme(
        palette = AppColorPalettes.default,
        dark = true,
        tokens = AppColorPalettes.default.dark,
    )
}

/**
 * Latest resolved dark tokens (animated), for always-dark surfaces such as Now
 * Playing, its sheets and skin previews. Updated once by [RythmTheme] through a
 * SideEffect, so design-token getters (e.g. [CinemaTokens]) stay reactive
 * without every screen reading a CompositionLocal.
 */
internal var activeRythmDarkTokens: AppColorTokens by mutableStateOf(AppColorPalettes.default.dark)

/** Animated-call helper: one place defines the shared color transition spec. */
@Composable
private fun animatedColor(target: Color, spec: AnimationSpec<Color>): Color =
    animateColorAsState(targetValue = target, animationSpec = spec, label = "appColor").value

/** Cross-fades every token of [target] so color changes blend smoothly app-wide. */
@Composable
fun animateAppColorTokens(target: AppColorTokens): AppColorTokens {
    val spec: AnimationSpec<Color> = tween(durationMillis = APP_COLOR_TRANSITION_MS, easing = FastOutSlowInEasing)
    return AppColorTokens(
        primary = animatedColor(target.primary, spec),
        onPrimary = animatedColor(target.onPrimary, spec),
        primaryContainer = animatedColor(target.primaryContainer, spec),
        onPrimaryContainer = animatedColor(target.onPrimaryContainer, spec),
        secondary = animatedColor(target.secondary, spec),
        onSecondary = animatedColor(target.onSecondary, spec),
        secondaryContainer = animatedColor(target.secondaryContainer, spec),
        onSecondaryContainer = animatedColor(target.onSecondaryContainer, spec),
        tertiary = animatedColor(target.tertiary, spec),
        onTertiary = animatedColor(target.onTertiary, spec),
        tertiaryContainer = animatedColor(target.tertiaryContainer, spec),
        onTertiaryContainer = animatedColor(target.onTertiaryContainer, spec),
        error = animatedColor(target.error, spec),
        onError = animatedColor(target.onError, spec),
        errorContainer = animatedColor(target.errorContainer, spec),
        onErrorContainer = animatedColor(target.onErrorContainer, spec),
        background = animatedColor(target.background, spec),
        onBackground = animatedColor(target.onBackground, spec),
        surface = animatedColor(target.surface, spec),
        surfaceDim = animatedColor(target.surfaceDim, spec),
        surfaceBright = animatedColor(target.surfaceBright, spec),
        surfaceContainerLowest = animatedColor(target.surfaceContainerLowest, spec),
        surfaceContainerLow = animatedColor(target.surfaceContainerLow, spec),
        surfaceContainer = animatedColor(target.surfaceContainer, spec),
        surfaceContainerHigh = animatedColor(target.surfaceContainerHigh, spec),
        surfaceContainerHighest = animatedColor(target.surfaceContainerHighest, spec),
        onSurface = animatedColor(target.onSurface, spec),
        surfaceVariant = animatedColor(target.surfaceVariant, spec),
        onSurfaceVariant = animatedColor(target.onSurfaceVariant, spec),
        outline = animatedColor(target.outline, spec),
        outlineVariant = animatedColor(target.outlineVariant, spec),
        inverseSurface = animatedColor(target.inverseSurface, spec),
        inverseOnSurface = animatedColor(target.inverseOnSurface, spec),
        inversePrimary = animatedColor(target.inversePrimary, spec),
    )
}
