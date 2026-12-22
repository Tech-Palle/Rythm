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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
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
import com.techpalle.rythm.ui.library.SortChoice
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
 * Stitch sort bottom sheet for Playlists and Playlist songs. Selection is
 * staged by [StagedSortSheet]; host callbacks fire only on Apply. The
 * signature is kept unchanged so the existing PlaylistScreen call sites and
 * DataStore persistence continue to work.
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
    StagedSortSheet(
        title = title,
        countText = countText,
        options = options.map { SortSheetOption(it.key, it.label, it.icon) },
        applied = SortChoice(selectedKey, ascending),
        onApply = { choice ->
            if (choice.key != selectedKey) onSelect(choice.key)
            if (choice.ascending != ascending) onAscendingChange(choice.ascending)
            onApply()
        },
        onDismiss = onCancel,
    )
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
    onAddToQueue: () -> Unit = {},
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
            icon = Icons.Filled.PlaylistAdd,
            label = stringResource(R.string.add_to_queue),
            onClick = onAddToQueue,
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
                icon = Icons.Filled.ArrowUpward,
                label = stringResource(R.string.move_up),
                onClick = onMoveUp,
            )
        }
        if (onMoveDown != null) {
            StitchActionRow(
                icon = Icons.Filled.ArrowDownward,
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
