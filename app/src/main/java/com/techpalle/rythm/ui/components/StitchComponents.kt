package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType

/** Rounded glass back button used by Stitch detail screens. */
@Composable
fun StitchBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(StitchPalette.glassFill)
            .border(1.dp, StitchPalette.glassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.ArrowBack,
            contentDescription = "Back",
            tint = StitchPalette.primaryText,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Dark detail screen header: back button, Playfair title, optional trailing actions. */
@Composable
fun StitchScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StitchBackButton(onClick = onBack)
        Spacer(Modifier.width(12.dp))
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = StitchType.screenTitle,
                color = StitchPalette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        trailing()
    }
}

/** Hero artwork for album/artist/genre/playlist detail screens. */
@Composable
fun StitchHeroArtwork(
    artworkUri: String?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    square: Boolean = true,
) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SongArtwork(
            artworkUri = artworkUri,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(if (square) 200.dp else 160.dp)
                .clip(
                    if (square) RoundedCornerShape(12.dp) else CircleShape
                )
                .border(1.dp, StitchPalette.glassBorder, if (square) RoundedCornerShape(12.dp) else CircleShape),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = StitchType.detailTitle,
            color = StitchPalette.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = StitchType.body,
                color = StitchPalette.secondaryText,
            )
        }
    }
}

/** Coral Play pill + dark Shuffle pill used on all detail screens. */
@Composable
fun StitchPlayShuffleRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StitchPill(
            label = "Play",
            icon = Icons.Filled.PlayArrow,
            filled = true,
            onClick = onPlay,
            modifier = Modifier.weight(1f),
        )
        StitchPill(
            label = "Shuffle",
            icon = Icons.Filled.Shuffle,
            filled = false,
            onClick = onShuffle,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun StitchPill(
    label: String,
    icon: ImageVector? = null,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(if (filled) StitchPalette.accent else StitchPalette.surface)
            .border(
                1.dp,
                if (filled) Color.Transparent else StitchPalette.glassBorder,
                RoundedCornerShape(9999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (filled) StitchPalette.onAccent else StitchPalette.primaryText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = StitchType.label,
            color = if (filled) StitchPalette.onAccent else StitchPalette.primaryText,
            maxLines = 1,
        )
    }
}

/** Section label with a right-aligned count (e.g. "Songs" / "18"). */
@Composable
fun StitchSectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = StitchType.sectionTitle, color = StitchPalette.primaryText)
        Spacer(Modifier.weight(1f))
        Text(text = count.toString(), style = StitchType.meta, color = StitchPalette.secondaryText)
    }
}

/** Uniform dark song row with optional favourite toggle and overflow menu. */
@Composable
fun StitchSongRow(
    song: Song,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    index: Int? = null,
    showFavourite: Boolean = false,
    isFavourite: Boolean = false,
    onPlay: () -> Unit,
    onFavourite: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    val background = if (isPlaying) StitchPalette.highlightFill else Color.Transparent
    val border = if (isPlaying) StitchPalette.accent else Color.Transparent
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null) {
            Text(
                text = index.toString().padStart(2, '0'),
                style = StitchType.mono,
                color = StitchPalette.secondaryText,
                modifier = Modifier.width(28.dp),
            )
        }
        SongArtwork(
            artworkUri = song.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = StitchType.rowTitle,
                color = if (isPlaying) StitchPalette.accent else StitchPalette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(song.artist)
                    append(" · ")
                    append(formatDuration(song.durationMs))
                },
                style = StitchType.meta,
                color = StitchPalette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showFavourite) {
            Icon(
                imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                tint = if (isFavourite) StitchPalette.accent else StitchPalette.secondaryText,
                modifier = Modifier
                    .size(24.dp)
                    .clickable(onClick = onFavourite),
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            Icons.Filled.MoreVert,
            contentDescription = "More options",
            tint = StitchPalette.secondaryText,
            modifier = Modifier
                .size(22.dp)
                .clickable(onClick = onMore),
        )
    }
}

/** Count + action pills header shared by Favourites / detail screens. */
@Composable
fun StitchCountActions(
    countText: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSort: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = countText, style = StitchType.body, color = StitchPalette.secondaryText)
        Spacer(Modifier.weight(1f))
        StitchPill("Play", Icons.Filled.PlayArrow, true, onPlay, Modifier.width(110.dp))
        Spacer(Modifier.width(8.dp))
        StitchPill("Shuffle", Icons.Filled.Shuffle, false, onShuffle, Modifier.width(120.dp))
        if (onSort != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(StitchPalette.surface)
                    .clickable(onClick = onSort),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Sort",
                    tint = StitchPalette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Small coral circular play FAB overlaid on album/playlist card art. */
@Composable
fun StitchPlayFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(StitchPalette.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = "Play",
            tint = StitchPalette.onAccent,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StitchBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StitchPalette.surface,
        contentColor = StitchPalette.primaryText,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            content = content,
        )
    }
}

@Composable
fun StitchSheetDivider() {
    HorizontalDivider(
        color = StitchPalette.divider,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** A sheet action row (icon + label). */
@Composable
fun StitchActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = StitchPalette.primaryText,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = StitchType.body, color = tint)
    }
}

/** Compact song header shown at the top of the song-options sheet. */
@Composable
fun StitchSheetSongHeader(
    song: Song,
    isFavourite: Boolean,
    onFavourite: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StitchPalette.surfaceHigh)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongArtwork(
            artworkUri = song.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = StitchType.rowTitle, color = StitchPalette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${song.artist} · ${formatDuration(song.durationMs)}",
                style = StitchType.meta,
                color = StitchPalette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = "Favourite",
            tint = if (isFavourite) StitchPalette.accent else StitchPalette.secondaryText,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onFavourite),
        )
    }
}
