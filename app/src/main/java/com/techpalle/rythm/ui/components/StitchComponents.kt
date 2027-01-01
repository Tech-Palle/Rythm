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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/** Rounded glass back button used by Stitch detail screens. */
@Composable
fun StitchBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(screenPalette().glassFill)
            .border(1.dp, screenPalette().glassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = screenPalette().primaryText,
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
                color = screenPalette().primaryText,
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
                .border(1.dp, screenPalette().glassBorder, if (square) RoundedCornerShape(12.dp) else CircleShape),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = StitchType.detailTitle,
            color = screenPalette().primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = StitchType.body,
                color = screenPalette().secondaryText,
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
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StitchPill(
            label = stringResource(R.string.play),
            icon = Icons.Filled.PlayArrow,
            filled = true,
            onClick = onPlay,
            modifier = Modifier.weight(1f),
            enabled = enabled,
        )
        StitchPill(
            label = stringResource(R.string.shuffle),
            icon = Icons.Filled.Shuffle,
            filled = false,
            onClick = onShuffle,
            modifier = Modifier.weight(1f),
            enabled = enabled,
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
    enabled: Boolean = true,
) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(
                when {
                    !enabled -> screenPalette().surfaceHigh.copy(alpha = 0.45f)
                    filled -> screenPalette().accent
                    else -> screenPalette().surface
                },
            )
            .border(
                1.dp,
                if (filled && enabled) Color.Transparent else screenPalette().glassBorder,
                RoundedCornerShape(9999.dp),
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val foreground = when {
            !enabled -> screenPalette().mutedText
            filled -> screenPalette().onAccent
            else -> screenPalette().primaryText
        }
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = StitchType.label,
            color = foreground,
            maxLines = 1,
        )
    }
}

/** Section label with a right-aligned count (e.g. "Songs" / "18"). */
@Composable
fun StitchSectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = StitchType.sectionTitle, color = screenPalette().primaryText)
        if (count != null) {
            Spacer(Modifier.weight(1f))
            Text(text = count.toString(), style = StitchType.meta, color = screenPalette().secondaryText)
        }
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
    /** Drag handle is supplied only by screens in an editable/custom sort mode. */
    dragHandle: (@Composable () -> Unit)? = null,
    /** Optional replacement for the default overflow button (shared options sheet). */
    moreButton: (@Composable () -> Unit)? = null,
    /** Horizontal inset of the row card from the screen edge. */
    horizontalInset: Dp = 16.dp,
    /** Typography for the artist · duration line. */
    metaStyle: TextStyle = StitchType.meta,
    onPlay: () -> Unit,
    onFavourite: () -> Unit = {},
    onMore: () -> Unit = {},
    /** True when this row is the current media item (highlight stays when paused). */
    isCurrent: Boolean = isPlaying,
) {
    val background = if (isCurrent) screenPalette().highlightFill else Color.Transparent
    val border = if (isCurrent) screenPalette().accent else Color.Transparent
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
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
                color = screenPalette().secondaryText,
                modifier = Modifier.width(28.dp),
            )
        }
        if (dragHandle != null) {
            dragHandle()
            Spacer(Modifier.width(4.dp))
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
                color = if (isCurrent) screenPalette().accent else screenPalette().primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(song.artist)
                    append(" · ")
                    append(formatDuration(song.durationMs))
                },
                style = metaStyle,
                color = screenPalette().secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showFavourite) {
            Icon(
                imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                tint = if (isFavourite) screenPalette().accent else screenPalette().secondaryText,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onFavourite),
            )
            Spacer(Modifier.width(8.dp))
        }
        if (moreButton != null) {
            moreButton()
        } else {
            // 48dp touch target; tint follows the Stitch token for these fixed-dark
            // screens, the equivalent of onSurfaceVariant in the Material palette.
            IconButton(onClick = onMore, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.overflow_menu),
                    tint = screenPalette().primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Favourites-style header: count summary on the left with the circular sort button on
 * the right, then equally weighted Play/Shuffle pills beneath.
 */
@Composable
fun StitchCountActions(
    countText: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSort: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = countText,
                style = StitchType.mono,
                color = screenPalette().secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onSort != null) {
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(screenPalette().surface)
                        .border(1.dp, screenPalette().glassBorder, RoundedCornerShape(999.dp))
                        .clickable(onClick = onSort),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.sort),
                        tint = screenPalette().primaryText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        StitchPlayShuffleRow(
            onPlay = onPlay,
            onShuffle = onShuffle,
            enabled = enabled,
        )
    }
}

/** Small coral circular play FAB overlaid on album/playlist card art. */
@Composable
fun StitchPlayFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // 48dp touch target, 40dp visual. Click is self-contained so it does not
    // bubble to a parent card clickable.
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) screenPalette().accent
                    else screenPalette().accent.copy(alpha = 0.35f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.play),
                tint = if (enabled) screenPalette().onAccent else screenPalette().onAccent.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StitchBottomSheet(
    onDismiss: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
    topBorderColor: Color = Color.Transparent,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    dragHandleColor: Color? = null,
    scrimColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shape,
        containerColor = screenPalette().surface,
        contentColor = screenPalette().primaryText,
        scrimColor = scrimColor ?: androidx.compose.material3.BottomSheetDefaults.ScrimColor,
        dragHandle = if (dragHandleColor != null) {
            {
                Box(Modifier.padding(top = 16.dp)) {
                    Box(
                        Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .background(dragHandleColor, CircleShape),
                    )
                }
            }
        } else {
            { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
        },
        modifier = if (topBorderColor != Color.Transparent) {
            Modifier.border(1.dp, topBorderColor, shape)
        } else {
            Modifier
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .bottomOverscrollStretch()
                .padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

@Composable
fun StitchSheetDivider() {
    HorizontalDivider(
        color = screenPalette().divider,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** A sheet action row (icon + label). */
@Composable
fun StitchActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
) {
    val palette = screenPalette()
    val resolvedTint = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.45f)
        tint == Color.Unspecified -> palette.primaryText
        else -> tint
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = resolvedTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = StitchType.body, color = resolvedTint)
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
            .background(screenPalette().surfaceHigh)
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
            Text(song.title, style = StitchType.rowTitle, color = screenPalette().primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${song.artist} · ${formatDuration(song.durationMs)}",
                style = StitchType.meta,
                color = screenPalette().secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = "Favourite",
            tint = if (isFavourite) screenPalette().accent else screenPalette().secondaryText,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(onClick = onFavourite),
        )
    }
}
