package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import kotlin.math.roundToInt
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.RythmTheme
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.favouriteTint

/**
 * Uniform song row used everywhere songs appear (Songs, album/artist/genre
 * details, playlists, favourites, search).
 *
 * Layout: 52 dp rounded thumbnail, then line 1 title (one line, ellipsis),
 * line 2 "Artist · 3:45" where the artist ellipsizes first and the duration
 * is never truncated. Fixed row height. Trailing 48 dp overflow button.
 * No favourite heart and no plus button in the row.
 */
@Composable
fun SongRow(
    song: Song,
    isCurrentlyPlaying: Boolean = false,
    isUnavailable: Boolean = false,
    isPlaying: Boolean = false,
    onClick: () -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onGoToAlbum: (Album) -> Unit = {},
    onGoToArtist: (Artist) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onDetails: (Song) -> Unit = {},
    onShare: (Song) -> Unit = {},
    onDelete: (Song) -> Unit = {},
    onRemoveFromPlaylist: ((PlaylistSong) -> Unit)? = null,
    isFavourite: Boolean = false,
    onToggleFavourite: ((Song) -> Unit)? = null,
    showFavouriteIndicator: Boolean = false,
    playlistSong: PlaylistSong? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onDragReorder: ((Int) -> Unit)? = null,
    /** Compact rows use a 44dp thumbnail and a 72dp height (Library design). */
    dense: Boolean = false,
    showArtworkWhenPlaying: Boolean = false,
    highlightFill: Color? = null,
    highlightBorder: Color? = null,
    titleColorOverride: Color? = null,
    modifier: Modifier = Modifier,
) {
    val titleColor: Color = titleColorOverride ?: when {
        isUnavailable -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        isCurrentlyPlaying -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val rowShape = RoundedCornerShape(12.dp)
    val artworkSize = if (dense) 44.dp else 52.dp
    val artworkCorner = if (dense) 6.dp else 8.dp
    val textGap = if (dense) 8.dp else 12.dp
    val secondaryColor: Color = if (isUnavailable) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    var dragOffset by remember { mutableFloatStateOf(0f) }
    val reorderModifier = onDragReorder?.let { callback ->
        Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = {},
                onDragEnd = {
                    val steps = (dragOffset / 64f).roundToInt()
                    dragOffset = 0f
                    if (steps != 0) callback(steps)
                },
                onDragCancel = { dragOffset = 0f },
                onVerticalDrag = { change, amount ->
                    change.consume()
                    dragOffset += amount
                },
            )
        }
    } ?: Modifier

    Row(
        modifier = modifier
            .height(if (dense) 64.dp else 64.dp)
            .then(
                if (highlightFill != null) {
                    Modifier
                        .background(highlightFill, rowShape)
                        .border(1.dp, highlightBorder ?: Color.Transparent, rowShape)
                } else {
                    Modifier
                },
            )
            .clickable { onClick() }
            .padding(horizontal = if (dense) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isCurrentlyPlaying && !(showArtworkWhenPlaying && song.artworkUri != null)) {
            Box(
                modifier = Modifier
                    .size(artworkSize)
                    .clip(RoundedCornerShape(artworkCorner))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                EqualizerIndicator(isPlaying = isPlaying)
            }
            Spacer(Modifier.width(textGap))
        } else if (song.artworkUri != null) {
            AsyncImage(
                model = song.artworkUri,
                contentDescription = null,
                modifier = Modifier
                    .size(artworkSize)
                    .clip(RoundedCornerShape(artworkCorner)),
            )
            Spacer(Modifier.width(textGap))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                maxLines = 1,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                overflow = TextOverflow.Ellipsis,
                color = titleColor,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.artist,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    color = secondaryColor,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "·",
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = secondaryColor,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatDuration(song.durationMs),
                    fontFamily = SpaceMonoFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = secondaryColor,
                    maxLines = 1,
                )
                if (showFavouriteIndicator && isFavourite) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = favouriteTint(),
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (onDragReorder != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .then(reorderModifier)
                    .clickable { },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = stringResource(R.string.reorder_row, song.title),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        SongRowOverflow(
            song = song,
            onPlayNext = onPlayNext,
            onGoToAlbum = onGoToAlbum,
            onGoToArtist = onGoToArtist,
            onAddToPlaylist = onAddToPlaylist,
            onDetails = onDetails,
            onShare = onShare,
            onDelete = onDelete,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            isFavourite = isFavourite,
            onToggleFavourite = onToggleFavourite,
            playlistSong = playlistSong,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
        )
    }
}

@Composable
private fun SongRowOverflow(
    song: Song,
    onPlayNext: (Song) -> Unit,
    onGoToAlbum: (Album) -> Unit,
    onGoToArtist: (Artist) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDetails: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onRemoveFromPlaylist: ((PlaylistSong) -> Unit)?,
    isFavourite: Boolean,
    onToggleFavourite: ((Song) -> Unit)?,
    playlistSong: PlaylistSong?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }

    fun dismissAnd(action: () -> Unit) {
        expanded = false
        action()
    }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.overflow_menu),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                onClick = { dismissAnd { onPlayNext(song) } },
                text = { Text(stringResource(R.string.play_next)) },
            )
            DropdownMenuItem(
                onClick = {
                    dismissAnd {
                        onGoToAlbum(
                            Album(
                                id = song.albumId,
                                title = song.album,
                                artist = song.artist,
                                songCount = 0,
                                artworkUri = song.artworkUri,
                            ),
                        )
                    }
                },
                text = { Text(stringResource(R.string.go_to_album)) },
            )
            DropdownMenuItem(
                onClick = {
                    dismissAnd {
                        onGoToArtist(
                            Artist(
                                id = song.artistId,
                                name = song.artist,
                                albumCount = 0,
                                songCount = 0,
                            ),
                        )
                    }
                },
                text = { Text(stringResource(R.string.go_to_artist)) },
            )
            DropdownMenuItem(
                onClick = { dismissAnd { onAddToPlaylist(song) } },
                text = { Text(stringResource(R.string.add_to_playlist)) },
            )
            if (onToggleFavourite != null) {
                DropdownMenuItem(
                    onClick = { dismissAnd { onToggleFavourite(song) } },
                    text = {
                        Text(
                            stringResource(
                                if (isFavourite) R.string.remove_from_favourites
                                else R.string.add_to_favourites,
                            ),
                        )
                    },
                )
            }
            DropdownMenuItem(
                onClick = { dismissAnd { onDetails(song) } },
                text = { Text(stringResource(R.string.details)) },
            )
            DropdownMenuItem(
                onClick = { dismissAnd { onShare(song) } },
                text = { Text(stringResource(R.string.share)) },
            )
            HorizontalDivider()
            if (onRemoveFromPlaylist != null) {
                DropdownMenuItem(
                    onClick = {
                        dismissAnd {
                            onRemoveFromPlaylist(
                                playlistSong ?: PlaylistSong(
                                    itemId = 0,
                                    songId = song.id,
                                    position = 0,
                                    title = song.title,
                                    artist = song.artist,
                                    durationMs = song.durationMs,
                                    displayName = song.displayName,
                                    available = true,
                                ),
                            )
                        }
                    },
                    text = { Text(stringResource(R.string.remove_from_playlist)) },
                )
            }
            if (onMoveUp != null) {
                DropdownMenuItem(
                    onClick = { dismissAnd(onMoveUp) },
                    text = { Text(stringResource(R.string.move_up)) },
                )
            }
            if (onMoveDown != null) {
                DropdownMenuItem(
                    onClick = { dismissAnd(onMoveDown) },
                    text = { Text(stringResource(R.string.move_down)) },
                )
            }
            DropdownMenuItem(
                onClick = { dismissAnd { onDelete(song) } },
                text = { Text(stringResource(R.string.delete)) },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

private fun sampleSong(
    title: String = "Sample song",
    artist: String = "Sample artist",
    album: String = "Sample album",
    durationMs: Long = 225_000L,
) = Song(
    id = 1,
    title = title,
    artist = artist,
    artistId = 1,
    album = album,
    albumId = 1,
    genre = "Rock",
    durationMs = durationMs,
    track = 1,
    year = 2020,
    dateAdded = 0,
    mimeType = "audio/mpeg",
    displayName = "$title.mp3",
    artworkUri = null,
)

@Preview(showBackground = true)
@Composable
private fun SongRowShortTitlePreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(song = sampleSong(title = "Short"))
    }
}

@Preview(showBackground = true)
@Composable
private fun SongRowVeryLongTitlePreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(
            song = sampleSong(
                title = "A very long title that goes on and on and should be ellipsized to one line",
                artist = "An equally very long artist name that must also collapse gracefully",
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SongRowMissingArtistPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(song = sampleSong(artist = ""))
    }
}

@Preview(showBackground = true)
@Composable
private fun SongRowCurrentlyPlayingPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(song = sampleSong(), isCurrentlyPlaying = true, isPlaying = true)
    }
}

@Preview(showBackground = true)
@Composable
private fun SongRowUnavailablePreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(song = sampleSong(), isUnavailable = true)
    }
}

@Preview(showBackground = true, fontScale = 1.4f)
@Composable
private fun SongRowLargeFontPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongRow(song = sampleSong())
    }
}
