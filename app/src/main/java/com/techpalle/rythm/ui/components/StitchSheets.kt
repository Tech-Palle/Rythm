package com.techpalle.rythm.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/** A single sort choice shown in [StitchSortSheet]. */
data class StitchSortOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Dark Stitch sort bottom sheet: Playfair title with count, an
 * Ascending/Descending pill pair, a check-marked option list and
 * Cancel / Apply actions. The host owns sort state and applies it on Apply.
 */
@Composable
fun StitchSortSheet(
    title: String,
    countText: String,
    ascending: Boolean,
    options: List<StitchSortOption>,
    selectedKey: String,
    onAscendingChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
) {
    StitchBottomSheet(onDismiss = onCancel) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = StitchType.screenTitle,
                color = screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = countText,
                style = StitchType.body,
                color = screenPalette().secondaryText,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StitchPill(
                label = stringResource(R.string.ascending),
                filled = ascending,
                onClick = { onAscendingChange(true) },
                modifier = Modifier.weight(1f),
            )
            StitchPill(
                label = stringResource(R.string.descending),
                filled = !ascending,
                onClick = { onAscendingChange(false) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = { onSelect(option.key) })
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = null,
                    tint = screenPalette().secondaryText,
                    modifier = Modifier.width(22.dp).height(22.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = option.label,
                    style = StitchType.body,
                    color = screenPalette().primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (option.key == selectedKey) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = screenPalette().accent,
                        modifier = Modifier.width(20.dp).height(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StitchPill(
                label = stringResource(R.string.cancel),
                filled = false,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            StitchPill(
                label = "Apply",
                filled = true,
                onClick = onApply,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Dark Stitch song-options bottom sheet: compact song header, the full set
 * of song actions, then a danger-tinted Delete row. Mirrors the overflow
 * menu offered by [SongActionDialogs] hosts, but in Stitch styling.
 */
@Composable
fun StitchSongOptionsSheet(
    song: Song,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onPlayNext: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    StitchBottomSheet(onDismiss = onDismiss) {
        StitchSheetSongHeader(
            song = song,
            isFavourite = isFavourite,
            onFavourite = onToggleFavourite,
        )
        StitchSheetDivider()
        StitchActionRow(
            icon = Icons.Filled.PlayArrow,
            label = stringResource(R.string.play_next),
            onClick = onPlayNext,
        )
        StitchActionRow(
            icon = Icons.Filled.Album,
            label = stringResource(R.string.go_to_album),
            onClick = onGoToAlbum,
        )
        StitchActionRow(
            icon = Icons.Filled.Person,
            label = stringResource(R.string.go_to_artist),
            onClick = onGoToArtist,
        )
        StitchActionRow(
            icon = Icons.Filled.PlaylistAdd,
            label = stringResource(R.string.add_to_playlist),
            onClick = onAddToPlaylist,
        )
        StitchActionRow(
            icon = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            label = stringResource(
                if (isFavourite) R.string.remove_from_favourites
                else R.string.add_to_favourites,
            ),
            onClick = onToggleFavourite,
            tint = screenPalette().accent,
        )
        StitchActionRow(
            icon = Icons.Filled.Info,
            label = stringResource(R.string.details),
            onClick = onDetails,
        )
        StitchActionRow(
            icon = Icons.Filled.Share,
            label = stringResource(R.string.share),
            onClick = onShare,
        )
        if (onRemoveFromPlaylist != null) {
            StitchActionRow(
                icon = Icons.Filled.Delete,
                label = stringResource(R.string.remove_from_playlist),
                onClick = onRemoveFromPlaylist,
            )
        }
        if (onMoveUp != null) {
            StitchActionRow(
                icon = Icons.Filled.Info,
                label = stringResource(R.string.move_up),
                onClick = onMoveUp,
            )
        }
        if (onMoveDown != null) {
            StitchActionRow(
                icon = Icons.Filled.Info,
                label = stringResource(R.string.move_down),
                onClick = onMoveDown,
            )
        }
        StitchSheetDivider()
        StitchActionRow(
            icon = Icons.Filled.Delete,
            label = stringResource(R.string.delete),
            onClick = onDelete,
            tint = screenPalette().danger,
        )
        Spacer(Modifier.height(8.dp))
    }
}
