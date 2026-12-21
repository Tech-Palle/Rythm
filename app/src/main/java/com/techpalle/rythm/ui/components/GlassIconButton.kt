package com.techpalle.rythm.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.libraryPalette

/** Shared glass circular action button (back / overflow) over hero artwork. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val palette = libraryPalette()
    val shape = androidx.compose.foundation.shape.CircleShape
    Box(
        modifier
            .size(size)
            .clip(shape)
            .glassSurface(
                shape,
                fill = palette.glassFill,
                borderColor = palette.glassBorder,
                highlightColor = palette.glassHighlight,
                elevation = 4.dp,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = tint ?: palette.primaryText,
        )
    }
}

/** Extracted carousel backdrop: up to 5 capped artwork tiles that move with the hero. */
@Composable
fun HeroBackdrop(
    artworkUris: List<String?>,
    fraction: () -> Float,
    modifier: Modifier = Modifier,
) {
    val items = artworkUris.take(5)
    androidx.compose.foundation.layout.Row(modifier) {
        items.forEachIndexed { index, uri ->
            SongArtwork(
                artworkUri = uri,
                contentDescription = null,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = (1f - fraction() * 0.85f).coerceIn(0.15f, 1f)
                    },
            )
        }
    }
}
