package com.techpalle.rythm.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.techpalle.rythm.R

/**
 * System-level app color palette. Every palette carries a full Material 3 token
 * set for light and dark themes plus the swatch shown on the Settings picker.
 *
 * All palettes share the same neutral surface and text tokens ([NeutralDark] /
 * [NeutralLight]), so the app color stays an accent on controls, highlights and
 * the player. It never washes the whole screen as a single-color tint. Only the
 * accent roles (primary, secondary, tertiary and their containers) carry the
 * palette hue.
 *
 * To add a new palette (or wire a user-picked seed color later), add one
 * [AppColorPalette] entry to [AppColorPalettes.all] and its label to strings.
 * Every screen, the Material theme, the Settings picker and the persisted
 * setting follow it automatically.
 */
@Immutable
data class AppColorTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
)

@Immutable
data class AppColorPalette(
    val id: String,
    @StringRes val nameRes: Int,
    /** Accent swatch shown in the App color picker. */
    val swatch: Color,
    val dark: AppColorTokens,
    val light: AppColorTokens,
)

/** Accent roles that differ per palette. Surface/text roles are shared. */
@Immutable
private data class AccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
)

/** Neutral surface and text roles shared by every palette. */
@Immutable
private data class NeutralTokens(
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
)

@Immutable
private data class ErrorTokens(
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
)

private val NeutralDark = NeutralTokens(
    background = Color(0xFF141414),
    onBackground = Color(0xFFF5F1EB),
    surface = Color(0xFF141414),
    surfaceDim = Color(0xFF141414),
    surfaceBright = Color(0xFF383838),
    surfaceContainerLowest = Color(0xFF141414),
    surfaceContainerLow = Color(0xFF222222),
    surfaceContainer = Color(0xFF303030),
    surfaceContainerHigh = Color(0xFF383838),
    surfaceContainerHighest = Color(0xFF424242),
    onSurface = Color(0xFFF5F1EB),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFB5AFA8),
    outline = Color(0xFFB5AFA8),
    outlineVariant = Color(0xFF3D3D3D),
    inverseSurface = Color(0xFFF5F1EB),
    inverseOnSurface = Color(0xFF141414),
)

private val NeutralLight = NeutralTokens(
    background = Color(0xFFF5F1EB),
    onBackground = Color(0xFF141414),
    surface = Color(0xFFF5F1EB),
    surfaceDim = Color(0xFFDDD4CA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F1EB),
    surfaceContainer = Color(0xFFEBE4DC),
    surfaceContainerHigh = Color(0xFFEBE4DC),
    surfaceContainerHighest = Color(0xFFDDD4CA),
    onSurface = Color(0xFF141414),
    surfaceVariant = Color(0xFFEBE4DC),
    onSurfaceVariant = Color(0xFF5E5852),
    outline = Color(0xFF5E5852),
    outlineVariant = Color(0xFFDDD4CA),
    inverseSurface = Color(0xFF141414),
    inverseOnSurface = Color(0xFFF5F1EB),
)

/**
 * Signature surface skin for the non-core palettes: the main background and text
 * stay neutral, while cards, raised fills, sheets and borders carry a quiet wash
 * of the palette hue. Each color reads as its own premium theme without turning
 * the whole screen into one tint.
 */
private fun NeutralTokens.withSurfaceTint(tint: Color, dark: Boolean): NeutralTokens {
    fun mix(base: Color, fraction: Float): Color = lerp(base, tint, fraction)
    return if (dark) {
        copy(
            surfaceBright = mix(surfaceBright, 0.16f),
            surfaceContainerLow = mix(surfaceContainerLow, 0.10f),
            surfaceContainer = mix(surfaceContainer, 0.14f),
            surfaceContainerHigh = mix(surfaceContainerHigh, 0.17f),
            surfaceContainerHighest = mix(surfaceContainerHighest, 0.20f),
            surfaceVariant = mix(surfaceVariant, 0.14f),
            outlineVariant = mix(outlineVariant, 0.18f),
        )
    } else {
        copy(
            surfaceDim = mix(surfaceDim, 0.12f),
            surfaceBright = mix(surfaceBright, 0.03f),
            surfaceContainerLowest = mix(surfaceContainerLowest, 0.04f),
            surfaceContainerLow = mix(surfaceContainerLow, 0.06f),
            surfaceContainer = mix(surfaceContainer, 0.10f),
            surfaceContainerHigh = mix(surfaceContainerHigh, 0.12f),
            surfaceContainerHighest = mix(surfaceContainerHighest, 0.15f),
            surfaceVariant = mix(surfaceVariant, 0.10f),
            outlineVariant = mix(outlineVariant, 0.14f),
        )
    }
}

private val DarkError = ErrorTokens(
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightError = ErrorTokens(
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
)

private fun buildTokens(
    accent: AccentTokens,
    neutral: NeutralTokens,
    error: ErrorTokens,
    inversePrimary: Color,
): AppColorTokens = AppColorTokens(
    primary = accent.primary,
    onPrimary = accent.onPrimary,
    primaryContainer = accent.primaryContainer,
    onPrimaryContainer = accent.onPrimaryContainer,
    secondary = accent.secondary,
    onSecondary = accent.onSecondary,
    secondaryContainer = accent.secondaryContainer,
    onSecondaryContainer = accent.onSecondaryContainer,
    tertiary = accent.tertiary,
    onTertiary = accent.onTertiary,
    tertiaryContainer = accent.tertiaryContainer,
    onTertiaryContainer = accent.onTertiaryContainer,
    error = error.error,
    onError = error.onError,
    errorContainer = error.errorContainer,
    onErrorContainer = error.onErrorContainer,
    background = neutral.background,
    onBackground = neutral.onBackground,
    surface = neutral.surface,
    surfaceDim = neutral.surfaceDim,
    surfaceBright = neutral.surfaceBright,
    surfaceContainerLowest = neutral.surfaceContainerLowest,
    surfaceContainerLow = neutral.surfaceContainerLow,
    surfaceContainer = neutral.surfaceContainer,
    surfaceContainerHigh = neutral.surfaceContainerHigh,
    surfaceContainerHighest = neutral.surfaceContainerHighest,
    onSurface = neutral.onSurface,
    surfaceVariant = neutral.surfaceVariant,
    onSurfaceVariant = neutral.onSurfaceVariant,
    outline = neutral.outline,
    outlineVariant = neutral.outlineVariant,
    inverseSurface = neutral.inverseSurface,
    inverseOnSurface = neutral.inverseOnSurface,
    inversePrimary = inversePrimary,
)

private fun appColorPalette(
    id: String,
    @StringRes nameRes: Int,
    swatch: Color,
    dark: AccentTokens,
    light: AccentTokens,
    distinctSurfaces: Boolean = false,
    darkError: ErrorTokens = DarkError,
): AppColorPalette {
    val darkNeutral = if (distinctSurfaces) {
        NeutralDark.withSurfaceTint(dark.primary, dark = true)
    } else {
        NeutralDark
    }
    val lightNeutral = if (distinctSurfaces) {
        NeutralLight.withSurfaceTint(light.primary, dark = false)
    } else {
        NeutralLight
    }
    return AppColorPalette(
        id = id,
        nameRes = nameRes,
        swatch = swatch,
        dark = buildTokens(dark, darkNeutral, darkError, inversePrimary = light.primary),
        light = buildTokens(light, lightNeutral, LightError, inversePrimary = dark.primary),
    )
}

/** Registry of every selectable app color. The first entry is the default. */
object AppColorPalettes {
    val Coral = appColorPalette(
        id = "coral",
        nameRes = R.string.color_coral,
        swatch = Color(0xFFFF795B),
        dark = AccentTokens(
            primary = Color(0xFFFF795B),
            onPrimary = Color(0xFF141414),
            primaryContainer = Color(0xFFE86A4D),
            onPrimaryContainer = Color(0xFF141414),
            secondary = Color(0xFFFFAE91),
            onSecondary = Color(0xFF141414),
            secondaryContainer = Color(0xFF303030),
            onSecondaryContainer = Color(0xFFFFAE91),
            tertiary = Color(0xFFE9BFA0),
            onTertiary = Color(0xFF141414),
            tertiaryContainer = Color(0xFF3A3A3A),
            onTertiaryContainer = Color(0xFFF5F1EB),
        ),
        light = AccentTokens(
            primary = Color(0xFFC4482D),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFC4482D),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFF8C4B38),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFEBE4DC),
            onSecondaryContainer = Color(0xFF141414),
            tertiary = Color(0xFF5E544C),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFEBE4DC),
            onTertiaryContainer = Color(0xFF141414),
        ),
        darkError = ErrorTokens(
            error = Color(0xFFF08089),
            onError = Color(0xFF141414),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
        ),
    )

    val Fjord = appColorPalette(
        id = "fjord",
        nameRes = R.string.color_fjord,
        swatch = Color(0xFF2A8C96),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFF7BD4DF),
            onPrimary = Color(0xFF00363B),
            primaryContainer = Color(0xFF409DA7),
            onPrimaryContainer = Color(0xFF001A1D),
            secondary = Color(0xFFABCCD1),
            onSecondary = Color(0xFF153539),
            secondaryContainer = Color(0xFF2F4E52),
            onSecondaryContainer = Color(0xFF9DBEC2),
            tertiary = Color(0xFFFFB689),
            onTertiary = Color(0xFF512300),
            tertiaryContainer = Color(0xFFC97F4F),
            onTertiaryContainer = Color(0xFF2B0F00),
        ),
        light = AccentTokens(
            primary = Color(0xFF00666F),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFF17818A),
            onPrimaryContainer = Color(0xFFF6FEFF),
            secondary = Color(0xFF446467),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFC7E9ED),
            onSecondaryContainer = Color(0xFF4A6A6D),
            tertiary = Color(0xFF8A4C20),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFA76436),
            onTertiaryContainer = Color(0xFFFFFBFF),
        ),
    )

    val Sage = appColorPalette(
        id = "sage",
        nameRes = R.string.color_sage,
        swatch = Color(0xFF529E6E),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFF89D7A2),
            onPrimary = Color(0xFF00391D),
            primaryContainer = Color(0xFF54A070),
            onPrimaryContainer = Color(0xFF002F17),
            secondary = Color(0xFFAFCEB5),
            onSecondary = Color(0xFF1B3624),
            secondaryContainer = Color(0xFF334F3C),
            onSecondaryContainer = Color(0xFFA1C0A7),
            tertiary = Color(0xFFFFB2BC),
            onTertiary = Color(0xFF5B1827),
            tertiaryContainer = Color(0xFFD17684),
            onTertiaryContainer = Color(0xFF4F0F1F),
        ),
        light = AccentTokens(
            primary = Color(0xFF17693E),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFF368355),
            onPrimaryContainer = Color(0xFFF6FFF4),
            secondary = Color(0xFF486550),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFCAEBD0),
            onSecondaryContainer = Color(0xFF4E6B56),
            tertiary = Color(0xFF924351),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFB05B68),
            onTertiaryContainer = Color(0xFFFFFBFF),
        ),
    )

    val Amber = appColorPalette(
        id = "amber",
        nameRes = R.string.color_amber,
        swatch = Color(0xFFD98A2B),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFFFFB86E),
            onPrimary = Color(0xFF492900),
            primaryContainer = Color(0xFFD98A2B),
            onPrimaryContainer = Color(0xFF4E2B00),
            secondary = Color(0xFFEDBE90),
            onSecondary = Color(0xFF472A08),
            secondaryContainer = Color(0xFF63421E),
            onSecondaryContainer = Color(0xFFDEB083),
            tertiary = Color(0xFF68D3FF),
            onTertiary = Color(0xFF003546),
            tertiaryContainer = Color(0xFF1EA8D5),
            onTertiaryContainer = Color(0xFF00384A),
        ),
        light = AccentTokens(
            primary = Color(0xFF8A5100),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD98A2B),
            onPrimaryContainer = Color(0xFF4E2B00),
            secondary = Color(0xFF7B5731),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFCE9F),
            onSecondaryContainer = Color(0xFF7A5630),
            tertiary = Color(0xFF006684),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFF1EA8D5),
            onTertiaryContainer = Color(0xFF00384A),
        ),
    )

    val Garnet = appColorPalette(
        id = "garnet",
        nameRes = R.string.color_garnet,
        swatch = Color(0xFFD4475B),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFFFFB2B7),
            onPrimary = Color(0xFF67001B),
            primaryContainer = Color(0xFFF35E71),
            onPrimaryContainer = Color(0xFF220004),
            secondary = Color(0xFFFFB2B7),
            onSecondary = Color(0xFF571C24),
            secondaryContainer = Color(0xFF76343B),
            onSecondaryContainer = Color(0xFFF9A0A6),
            tertiary = Color(0xFF6EDBA3),
            onTertiary = Color(0xFF003822),
            tertiaryContainer = Color(0xFF30A370),
            onTertiaryContainer = Color(0xFF000E06),
        ),
        light = AccentTokens(
            primary = Color(0xFFAC2940),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFCD4256),
            onPrimaryContainer = Color(0xFFFFFBFF),
            secondary = Color(0xFF90494F),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFDA3A9),
            onSecondaryContainer = Color(0xFF78363D),
            tertiary = Color(0xFF006A43),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFF008656),
            onTertiaryContainer = Color(0xFFF6FFF6),
        ),
    )

    val Olive = appColorPalette(
        id = "olive",
        nameRes = R.string.color_olive,
        swatch = Color(0xFF859E3A),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFFB6D167),
            onPrimary = Color(0xFF283500),
            primaryContainer = Color(0xFF859E3A),
            onPrimaryContainer = Color(0xFF253100),
            secondary = Color(0xFFC0CC99),
            onSecondary = Color(0xFF2B340F),
            secondaryContainer = Color(0xFF414B24),
            onSecondaryContainer = Color(0xFFAFBA89),
            tertiary = Color(0xFFF6ADFD),
            onTertiary = Color(0xFF50145C),
            tertiaryContainer = Color(0xFFC07CC8),
            onTertiaryContainer = Color(0xFF4C1058),
        ),
        light = AccentTokens(
            primary = Color(0xFF506600),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFF859E3A),
            onPrimaryContainer = Color(0xFF253100),
            secondary = Color(0xFF586339),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD9E5B1),
            onSecondaryContainer = Color(0xFF5C673D),
            tertiary = Color(0xFF84468E),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFC07CC8),
            onTertiaryContainer = Color(0xFF4C1058),
        ),
    )

    val Iris = appColorPalette(
        id = "iris",
        nameRes = R.string.color_iris,
        swatch = Color(0xFF7B6CF6),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFFC7BFFF),
            onPrimary = Color(0xFF32209E),
            primaryContainer = Color(0xFF4C3BC4),
            onPrimaryContainer = Color(0xFFE8E2FF),
            secondary = Color(0xFFCBC2E6),
            onSecondary = Color(0xFF332C4D),
            secondaryContainer = Color(0xFF4A4266),
            onSecondaryContainer = Color(0xFFE7DFFF),
            tertiary = Color(0xFFFFB0CE),
            onTertiary = Color(0xFF5A1137),
            tertiaryContainer = Color(0xFF8C3B68),
            onTertiaryContainer = Color(0xFFFFD9E8),
        ),
        light = AccentTokens(
            primary = Color(0xFF5B4BD6),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE5DFFF),
            onPrimaryContainer = Color(0xFF1B0F63),
            secondary = Color(0xFF625B7A),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE8E3F3),
            onSecondaryContainer = Color(0xFF1F1A2E),
            tertiary = Color(0xFF8F4C6F),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFFFD8E8),
            onTertiaryContainer = Color(0xFF3A071F),
        ),
    )

    val Sapphire = appColorPalette(
        id = "sapphire",
        nameRes = R.string.color_sapphire,
        swatch = Color(0xFF2F6FED),
        distinctSurfaces = true,
        dark = AccentTokens(
            primary = Color(0xFFAEC6FF),
            onPrimary = Color(0xFF002F6B),
            primaryContainer = Color(0xFF2B5CC9),
            onPrimaryContainer = Color(0xFFDCE2FF),
            secondary = Color(0xFFBFC6DC),
            onSecondary = Color(0xFF283141),
            secondaryContainer = Color(0xFF3E4758),
            onSecondaryContainer = Color(0xFFDAE2F9),
            tertiary = Color(0xFFFFB0CE),
            onTertiary = Color(0xFF5A1137),
            tertiaryContainer = Color(0xFF8C3B68),
            onTertiaryContainer = Color(0xFFFFD9E8),
        ),
        light = AccentTokens(
            primary = Color(0xFF2455B8),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFDCE2FF),
            onPrimaryContainer = Color(0xFF00174A),
            secondary = Color(0xFF565E71),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFDAE2F9),
            onSecondaryContainer = Color(0xFF131C2B),
            tertiary = Color(0xFF8F4C6F),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFFFD8E8),
            onTertiaryContainer = Color(0xFF3A071F),
        ),
    )

    /** Apple Music-inspired music red on neutral graphite. */
    val Ruby = appColorPalette(
        id = "ruby",
        nameRes = R.string.color_ruby,
        swatch = Color(0xFFFA243C),
        dark = AccentTokens(
            primary = Color(0xFFFF5C72),
            onPrimary = Color(0xFF3B0009),
            primaryContainer = Color(0xFFFA243C),
            onPrimaryContainer = Color(0xFF2D0005),
            secondary = Color(0xFFFFB3BE),
            onSecondary = Color(0xFF5E1120),
            secondaryContainer = Color(0xFF7E2534),
            onSecondaryContainer = Color(0xFFFFD9DE),
            tertiary = Color(0xFFFFB68A),
            onTertiary = Color(0xFF512400),
            tertiaryContainer = Color(0xFF8A4A1C),
            onTertiaryContainer = Color(0xFFFFDCC6),
        ),
        light = AccentTokens(
            primary = Color(0xFFC4172F),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFC4172F),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFF8E2F3E),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFD9DE),
            onSecondaryContainer = Color(0xFF3E0713),
            tertiary = Color(0xFF8A4B1F),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFF8A4B1F),
            onTertiaryContainer = Color(0xFFFFFFFF),
        ),
    )

    /** Spotify-inspired emerald green on neutral graphite. */
    val Emerald = appColorPalette(
        id = "emerald",
        nameRes = R.string.color_emerald,
        swatch = Color(0xFF1ED760),
        dark = AccentTokens(
            primary = Color(0xFF1ED760),
            onPrimary = Color(0xFF0B2B16),
            primaryContainer = Color(0xFF1DB954),
            onPrimaryContainer = Color(0xFF04200D),
            secondary = Color(0xFFA8E6BC),
            onSecondary = Color(0xFF0D3A1E),
            secondaryContainer = Color(0xFF1E4D30),
            onSecondaryContainer = Color(0xFFC2F5D1),
            tertiary = Color(0xFF7FD7FF),
            onTertiary = Color(0xFF003548),
            tertiaryContainer = Color(0xFF0F6C8C),
            onTertiaryContainer = Color(0xFFC9EEFF),
        ),
        light = AccentTokens(
            primary = Color(0xFF0B7A3A),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFF0B7A3A),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFF2E6B45),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFC7F2D6),
            onSecondaryContainer = Color(0xFF0B2E18),
            tertiary = Color(0xFF006783),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFF006783),
            onTertiaryContainer = Color(0xFFFFFFFF),
        ),
    )

    /** Display order of the color picker on the Settings screen. */
    val all: List<AppColorPalette> =
        listOf(Coral, Ruby, Emerald, Fjord, Sage, Amber, Garnet, Olive, Iris, Sapphire)

    val default: AppColorPalette = Coral

    fun byId(id: String): AppColorPalette = all.firstOrNull { it.id == id } ?: default
}

/** Resolved palette for the current composition: selected color + animated tokens. */
@Immutable
data class RythmAppTheme(
    val palette: AppColorPalette,
    val dark: Boolean,
    val tokens: AppColorTokens,
)

@Composable
fun rythmAppTheme(): RythmAppTheme = LocalRythmAppTheme.current

/** Tinted accent container shared by the app palettes (nav pill, chips, row highlights). */
fun AppColorTokens.accentDim(dark: Boolean): Color =
    lerp(surfaceContainer, primary, if (dark) 0.22f else 0.18f)

/** Raised neutral fill: card surface on dark, white on light. */
fun AppColorTokens.elevatedFill(dark: Boolean): Color =
    if (dark) surfaceContainerLow else surfaceContainerLowest

fun AppColorTokens.toColorScheme(dark: Boolean): ColorScheme {
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        surfaceDim = surfaceDim,
        surfaceBright = surfaceBright,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        surfaceTint = primary,
    )
}
