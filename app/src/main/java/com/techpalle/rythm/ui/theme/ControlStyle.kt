package com.techpalle.rythm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Shared toggle-button styling tokens (Feature 11). Active toggles are not
 * conveyed by color alone: the glyph also changes and a small dot appears.
 */
object ControlStyle {
    /** Inactive (off) toggles: onSurface at 60% — visible, not disabled-looking. */
    const val INACTIVE_ALPHA = 0.6f

    /** Disabled toggles: lower alpha and non-clickable. */
    const val DISABLED_ALPHA = 0.38f

    /** Optional tonal circle behind active icons, as an alpha over primary. */
    const val ACTIVE_CIRCLE_ALPHA = 0.14f
}

/** Favourite heart tint, resolved for the current theme. */
@Composable
fun favouriteTint(): Color =
    if (isSystemInDarkTheme()) FavouriteTintDark else FavouriteTintLight

/** Default active-toggle tint. */
@Composable
fun activeTint(): Color = MaterialTheme.colorScheme.primary
