package com.techpalle.rythm.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.glassSurface
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.libraryPalette

/** Nominal height (36dp controls + 10dp vertical padding); content pads by this under the overlay bar. */
val LibraryActionHeaderHeight = 56.dp

/** Count on the left, Play all / Shuffle pills and the glass sort button on the right. */
@Composable
fun LibraryActionHeader(
    countText: String,
    onOpenSort: () -> Unit,
    onPlayAll: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    viewMode: LibraryViewMode? = null,
    onToggleView: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = libraryPalette()
    val pillShape = RoundedCornerShape(999.dp)

    Row(
        modifier
            .fillMaxWidth()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = countText,
            fontFamily = SpaceMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            color = palette.secondaryText,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        if (onPlayAll != null) {
            ActionPill(
                label = stringResource(R.string.play_all),
                icon = Icons.Filled.PlayArrow,
                enabled = true,
                onClick = onPlayAll,
                shape = pillShape,
            )
            Spacer(Modifier.width(8.dp))
        }
        if (onShuffle != null) {
            ActionPill(
                label = stringResource(R.string.shuffle_all),
                icon = Icons.Filled.Shuffle,
                enabled = true,
                onClick = onShuffle,
                shape = pillShape,
            )
            Spacer(Modifier.width(8.dp))
        }
        if (viewMode != null && onToggleView != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .glassSurface(
                        shape = CircleShape,
                        fill = palette.glassFill,
                        borderColor = palette.glassBorder,
                        highlightColor = palette.glassHighlight,
                        elevation = 0.dp,
                    )
                    .clip(CircleShape)
                    .clickable(onClick = onToggleView),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (viewMode == LibraryViewMode.GRID) Icons.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = stringResource(
                        if (viewMode == LibraryViewMode.GRID) R.string.list_view else R.string.grid_view,
                    ),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier
                .size(36.dp)
                .glassSurface(
                    shape = CircleShape,
                    fill = palette.glassFill,
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    elevation = 0.dp,
                )
                .clip(CircleShape)
                .clickable(onClick = onOpenSort),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Sort,
                contentDescription = stringResource(R.string.sort),
                tint = palette.secondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    shape: RoundedCornerShape,
) {
    val palette = libraryPalette()
    Row(
        Modifier
            .height(36.dp)
            .glassSurface(
                shape = shape,
                fill = palette.glassFill,
                borderColor = palette.glassBorder,
                highlightColor = palette.glassHighlight,
                elevation = 0.dp,
            )
            // Clip before clickable so the ripple follows the pill instead of its bounding box.
            .clip(shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = palette.primaryText,
            maxLines = 1,
        )
    }
}
