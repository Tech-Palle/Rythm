package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * One-tap membership sheet: a tick means the song is in that playlist (or Favourites).
 * Tapping a row adds or removes it immediately and the row count follows the live database.
 * There is no Apply/Cancel for membership; back or swipe dismisses the sheet.
 */
@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    alreadyInPlaylistIds: Set<Long>,
    isFavourite: Boolean = false,
    favouriteCount: Int = 0,
    onDismiss: () -> Unit,
    onTogglePlaylist: (playlist: Playlist, add: Boolean) -> Unit,
    onToggleFavourite: (add: Boolean) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    val palette = screenPalette()
    var creating by rememberSaveable(song.id) { mutableStateOf(false) }
    var name by rememberSaveable(song.id) { mutableStateOf("") }
    val canCreate = name.trim().isNotEmpty()

    StitchBottomSheet(onDismiss = onDismiss) {
        Text(
            text = stringResource(R.string.add_to_playlist),
            style = StitchType.screenTitle,
            color = palette.primaryText,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.add_to_playlist_song, song.title, song.artist),
            style = StitchType.body,
            color = palette.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Exactly one dividing line directly below the heading.
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(Modifier.height(8.dp))

        // Favourites is always shown by default.
        SelectionRow(
            label = stringResource(R.string.favourites_title),
            subtitle = stringResource(
                if (favouriteCount == 1) R.string.song_count_one else R.string.song_count_other,
                favouriteCount,
            ),
            selected = isFavourite,
            icon = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            onToggle = { onToggleFavourite(!isFavourite) },
        )
        Spacer(Modifier.height(8.dp))

        // Inline new-playlist form with a dedicated clear/Cancel icon and a filled Create button.
        if (creating) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceHigh)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.create_playlist), style = StitchType.body, color = palette.primaryText)
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.secondaryText,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { creating = false; name = "" }
                            .padding(10.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.playlist_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.glassBorder,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (canCreate) palette.accent else palette.surface)
                            .clickable(enabled = canCreate, role = Role.Button) {
                                onCreateAndAdd(name.trim())
                            }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.create),
                            style = StitchType.body,
                            color = if (canCreate) palette.onAccent else palette.mutedText,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { creating = true }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = palette.accent)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(R.string.create_playlist), style = StitchType.body, color = palette.primaryText)
            }
        }

        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).bottomOverscrollStretch(),
        ) {
            if (playlists.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.playlist_empty),
                        style = StitchType.body,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    )
                }
            } else {
                items(playlists, key = { it.id }) { playlist ->
                    SelectionRow(
                        label = playlist.name,
                        subtitle = stringResource(
                            if (playlist.songCount == 1) R.string.song_count_one else R.string.song_count_other,
                            playlist.songCount,
                        ),
                        selected = playlist.id in alreadyInPlaylistIds,
                        icon = Icons.Filled.QueueMusic,
                        onToggle = { onTogglePlaylist(playlist, playlist.id !in alreadyInPlaylistIds) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    icon: ImageVector,
    onToggle: () -> Unit,
) {
    val palette = screenPalette()
    val selectedLabel = stringResource(R.string.sort_selected)
    val notSelectedLabel = stringResource(R.string.sort_not_selected)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                role = Role.Checkbox,
                onClickLabel = if (selected) notSelectedLabel else selectedLabel,
                onClick = onToggle,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.secondaryText,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = StitchType.body, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = StitchType.meta, color = palette.secondaryText, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) palette.accent else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.Check else Icons.Filled.Add,
                contentDescription = null,
                tint = if (selected) palette.onAccent else palette.secondaryText,
                modifier = Modifier.size(if (selected) 16.dp else 20.dp),
            )
        }
    }
}
