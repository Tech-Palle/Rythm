package com.techpalle.rythm.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.HomeAlbum
import com.techpalle.rythm.domain.HomeData
import com.techpalle.rythm.domain.HomeRecentSong
import com.techpalle.rythm.domain.HomeTrack
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.components.LocalAddToQueue
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.StitchSongOptionsSheet
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.theme.HomeShapes
import com.techpalle.rythm.ui.theme.HomeType
import com.techpalle.rythm.ui.theme.homePalette

/** Destinations behind the For You "show all" arrows and mix cards. */
enum class HomeListKind(val titleRes: Int, val emptyRes: Int) {
    REDISCOVER(R.string.home_rediscover, R.string.home_rediscover_empty),
    MOST_PLAYED(R.string.home_most_played, R.string.home_most_played_empty),
    RECENTS(R.string.home_recents, R.string.home_recents_empty),
    TOP_TRACKS(R.string.home_top_tracks, R.string.home_top_tracks_empty),
    TOP_ALBUMS(R.string.home_top_albums, R.string.home_top_albums_empty),
    RECENTLY_ADDED(R.string.home_recently_added, R.string.home_recently_added_empty),
    RECENT_ARTISTS(R.string.home_recent_artists, R.string.home_recent_artists_empty),
}

/**
 * Callbacks for every action on the For You home and its show-all lists.
 * Built by the host (LibraryScreen / RythmNavHost) so the home composables stay
 * stateless with respect to playback, navigation and dialogs.
 */
data class HomeActions(
    val onPlayList: (List<Song>, QueueSource) -> Unit,
    val onPlayFrom: (Song, List<Song>, QueueSource) -> Unit,
    val onOpenList: (HomeListKind) -> Unit,
    val onOpenFavourites: () -> Unit,
    val onOpenAlbum: (Long) -> Unit,
    val onOpenArtist: (Long) -> Unit,
    val onPlayNext: (Song) -> Unit,
    val onAddToPlaylist: (Song) -> Unit,
    val onDetails: (Song) -> Unit,
    val onShare: (Song) -> Unit,
    val onDelete: (Song) -> Unit,
    val onToggleFavourite: (Song) -> Unit,
    val favouriteIds: Set<Long>,
    val currentSongId: Long?,
    val isPlaying: Boolean,
)

/** Shared overflow sheet for home song rows (same sheet as every other surface). */
@Composable
internal fun HomeSongOptionsSheet(
    song: Song,
    actions: HomeActions,
    onDismiss: () -> Unit,
) {
    val addToQueue = LocalAddToQueue.current
    fun dismissAnd(action: () -> Unit) {
        onDismiss()
        action()
    }
    StitchSongOptionsSheet(
        song = song,
        isFavourite = song.id in actions.favouriteIds,
        onDismiss = onDismiss,
        onToggleFavourite = { dismissAnd { actions.onToggleFavourite(song) } },
        onPlayNext = { dismissAnd { actions.onPlayNext(song) } },
        onAddToQueue = { dismissAnd { addToQueue(song) } },
        onGoToAlbum = { dismissAnd { actions.onOpenAlbum(song.albumId) } },
        onGoToArtist = { dismissAnd { actions.onOpenArtist(song.artistId) } },
        onAddToPlaylist = { dismissAnd { actions.onAddToPlaylist(song) } },
        onDetails = { dismissAnd { actions.onDetails(song) } },
        onShare = { dismissAnd { actions.onShare(song) } },
        onDelete = { dismissAnd { actions.onDelete(song) } },
    )
}

/**
 * The For You page: Rediscover hero, Most played / Favourites bento row,
 * Recents wide card, Top tracks, Top albums, Recently added, Recent artists.
 * Pure rendering of [HomeData]; all live data comes from HomeRepository.
 */
@Composable
fun HomeForYou(
    home: HomeData,
    listState: LazyListState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    var sheetSong by remember { mutableStateOf<Song?>(null) }
    // "Just now / 5 min ago" label for Recents; refreshed whenever the latest
    // played timestamp changes, no per-second ticking needed.
    val referenceNow = home.recents.firstOrNull()?.lastPlayedAt?.let { System.currentTimeMillis() } ?: 0L

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .bottomOverscrollStretch(),
        contentPadding = PaddingValues(top = 16.dp, bottom = listBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "mixes") {
            HomeMixes(
                home = home,
                actions = actions,
                referenceNow = referenceNow,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        if (home.recents.isEmpty()) {
            item(key = "onboarding") {
                HomeOnboarding(modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
        if (home.topTracks.isNotEmpty()) {
            item(key = "top_tracks") {
                HomeTopTracksSection(
                    home = home,
                    actions = actions,
                    onMore = { sheetSong = it },
                )
            }
        }
        if (home.topAlbums.isNotEmpty()) {
            item(key = "top_albums") {
                HomeTopAlbumsSection(home = home, actions = actions)
            }
        }
        if (home.recentlyAdded.isNotEmpty()) {
            item(key = "recently_added") {
                HomeRecentlyAddedSection(
                    home = home,
                    actions = actions,
                    onMore = { sheetSong = it },
                )
            }
        }
        if (home.recentArtists.isNotEmpty()) {
            item(key = "recent_artists") {
                HomeRecentArtistsSection(home = home, actions = actions)
            }
        }
    }

    sheetSong?.let { song ->
        HomeSongOptionsSheet(song = song, actions = actions, onDismiss = { sheetSong = null })
    }
}

// ---------------------------------------------------------------------------
// Smart mixes (Rediscover / Most played / Favourites / Recents)
// ---------------------------------------------------------------------------

@Composable
private fun HomeMixes(
    home: HomeData,
    actions: HomeActions,
    referenceNow: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RediscoverHero(home = home, actions = actions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MostPlayedCard(home = home, actions = actions, modifier = Modifier.weight(1f))
            FavouritesCard(home = home, actions = actions, modifier = Modifier.weight(1f))
        }
        RecentsCard(home = home, actions = actions, referenceNow = referenceNow)
    }
}

@Composable
private fun RediscoverHero(home: HomeData, actions: HomeActions) {
    val palette = homePalette()
    val playLabel = stringResource(R.string.home_play_rediscover)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 156.dp)
            .clip(HomeShapes.hero)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.hero)
            .clickable(role = Role.Button) { actions.onOpenList(HomeListKind.REDISCOVER) }
            .padding(16.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.home_rediscover),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.75f,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to palette.surface.copy(alpha = 0.20f),
                        0.55f to palette.surface.copy(alpha = 0.75f),
                        1f to palette.surface,
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(HomeShapes.pill)
                        .background(palette.badgeFill)
                        .border(1.dp, palette.borderStrong, HomeShapes.pill)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_forgotten_gems),
                        style = HomeType.monoSmall,
                        color = palette.text,
                        maxLines = 1,
                    )
                }
                Text(
                    text = stringResource(R.string.home_rediscover),
                    style = HomeType.heroTitle,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.home_rediscover_subtitle, home.rediscover.size),
                    style = HomeType.body,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HomePlayButton(
                size = 48.dp,
                iconSize = 24.dp,
                contentDescription = playLabel,
                enabled = home.rediscover.isNotEmpty(),
                onClick = { actions.onPlayList(home.rediscover, QueueSource.HOME) },
            )
        }
    }
}

@Composable
private fun MostPlayedCard(home: HomeData, actions: HomeActions, modifier: Modifier = Modifier) {
    val palette = homePalette()
    val playLabel = stringResource(R.string.home_play_most_played)
    HomeBentoCard(
        imageRes = R.drawable.home_most_played,
        contentDescription = null,
        icon = Icons.Filled.LocalFireDepartment,
        playContentDescription = playLabel,
        playEnabled = home.mostPlayed.isNotEmpty(),
        onPlay = { actions.onPlayList(home.mostPlayed.map { it.song }, QueueSource.HOME) },
        onClick = { actions.onOpenList(HomeListKind.MOST_PLAYED) },
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.home_most_played),
            style = HomeType.cardTitle,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.home_most_played_meta, home.mostPlayedTotalPlays),
            style = HomeType.monoSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FavouritesCard(home: HomeData, actions: HomeActions, modifier: Modifier = Modifier) {
    val palette = homePalette()
    val playLabel = stringResource(R.string.home_play_favourites)
    HomeBentoCard(
        imageRes = R.drawable.home_favourites_card,
        contentDescription = null,
        icon = Icons.Filled.Favorite,
        playContentDescription = playLabel,
        playEnabled = home.favourites.isNotEmpty(),
        onPlay = { actions.onPlayList(home.favourites, QueueSource.FAVOURITES) },
        onClick = actions.onOpenFavourites,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.home_favourites),
            style = HomeType.cardTitle,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.home_favourites_meta, home.favourites.size),
            style = HomeType.monoSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Editorial image card used by Most played and Favourites: artwork under a
 * vertical surface gradient, icon well + play button on top, title + meta below.
 */
@Composable
private fun HomeBentoCard(
    imageRes: Int,
    contentDescription: String?,
    icon: ImageVector,
    playContentDescription: String,
    playEnabled: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit,
) {
    val palette = homePalette()
    Box(
        modifier = modifier
            .heightIn(min = 168.dp)
            .clip(HomeShapes.hero)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.hero)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alpha = 0.80f,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to palette.surface.copy(alpha = 0.25f),
                        0.45f to palette.surface.copy(alpha = 0.65f),
                        1f to palette.surface,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 168.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.iconWellFill)
                        .border(1.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                HomePlayButton(
                    size = 32.dp,
                    iconSize = 18.dp,
                    contentDescription = playContentDescription,
                    enabled = playEnabled,
                    onClick = onPlay,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                footer()
            }
        }
    }
}

@Composable
private fun RecentsCard(home: HomeData, actions: HomeActions, referenceNow: Long) {
    val palette = homePalette()
    val playLabel = stringResource(R.string.home_play_recents)
    val lastPlayedAt = home.recents.firstOrNull()?.lastPlayedAt
    val meta = if (lastPlayedAt != null) {
        stringResource(R.string.home_recents_meta, home.recentsTotal, relativePlayedTime(lastPlayedAt, referenceNow))
    } else {
        stringResource(R.string.home_recents_meta_empty, home.recentsTotal)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clip(HomeShapes.hero)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.hero)
            .clickable(role = Role.Button) { actions.onOpenList(HomeListKind.RECENTS) },
    ) {
        Image(
            painter = painterResource(R.drawable.home_recents_card),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.80f,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to palette.surface,
                        0.5f to palette.surface.copy(alpha = 0.75f),
                        1f to palette.surface.copy(alpha = 0.25f),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.iconWellFill)
                    .border(1.dp, palette.borderStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_recents),
                    style = HomeType.cardTitle,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = HomeType.monoSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HomePlayButton(
                size = 40.dp,
                iconSize = 20.dp,
                contentDescription = playLabel,
                enabled = home.recents.isNotEmpty(),
                onClick = { actions.onPlayList(home.recents.map { it.song }, QueueSource.HOME) },
            )
        }
    }
}

@Composable
private fun HomePlayButton(
    size: Dp,
    iconSize: Dp,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = homePalette()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) palette.primary else palette.primary.copy(alpha = 0.35f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = contentDescription,
            tint = palette.onPrimary.copy(alpha = if (enabled) 1f else 0.6f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun HomeOnboarding(modifier: Modifier = Modifier) {
    val palette = homePalette()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(HomeShapes.hero)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.hero)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.home_empty_title),
            style = HomeType.cardTitle,
            color = palette.text,
        )
        Text(
            text = stringResource(R.string.home_empty_body),
            style = HomeType.body,
            color = palette.textSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// Top tracks
// ---------------------------------------------------------------------------

@Composable
private fun HomeTopTracksSection(
    home: HomeData,
    actions: HomeActions,
    onMore: (Song) -> Unit,
) {
    val palette = homePalette()
    val queue = remember(home.topTracks) { home.topTracks.map { it.song } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeSectionHeader(
            title = stringResource(R.string.home_top_tracks),
            count = home.topTracks.size,
            onClick = { actions.onOpenList(HomeListKind.TOP_TRACKS) },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HomeShapes.topTracks)
                .background(palette.card)
                .border(1.dp, palette.borderStrong, HomeShapes.topTracks),
        ) {
            home.topTracksPreview.forEachIndexed { index, track ->
                if (index > 0) {
                    HorizontalDivider(color = palette.rowDivider, thickness = 1.dp)
                }
                TopTrackRow(
                    index = index,
                    track = track,
                    isCurrent = track.song.id == actions.currentSongId,
                    onClick = { actions.onPlayFrom(track.song, queue, QueueSource.HOME) },
                    onMore = { onMore(track.song) },
                )
            }
        }
    }
}

@Composable
private fun TopTrackRow(
    index: Int,
    track: HomeTrack,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val palette = homePalette()
    val highlighted = index == 0 || isCurrent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = (index + 1).toString().padStart(2, '0'),
            style = HomeType.monoSmall,
            color = if (highlighted) palette.primary else palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(20.dp),
        )
        SongArtwork(
            artworkUri = track.song.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(HomeShapes.artwork)
                .border(1.dp, if (highlighted) palette.artworkBorderActive else palette.artworkBorderSoft, HomeShapes.artwork),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.song.title,
                style = HomeType.cardTitle,
                color = if (highlighted) palette.primary else palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${track.song.artist} · ${playsLabel(track.playCount)}",
                style = HomeType.label,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RowMoreButton(songTitle = track.song.title, onClick = onMore)
    }
}

// ---------------------------------------------------------------------------
// Top albums
// ---------------------------------------------------------------------------

@Composable
private fun HomeTopAlbumsSection(home: HomeData, actions: HomeActions) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeSectionHeader(
            title = stringResource(R.string.home_top_albums),
            count = home.topAlbums.size,
            onClick = { actions.onOpenList(HomeListKind.TOP_ALBUMS) },
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(home.topAlbums, key = { it.album.id }) { item ->
                TopAlbumCell(item = item, onClick = { actions.onOpenAlbum(item.album.id) })
            }
        }
    }
}

@Composable
private fun TopAlbumCell(item: HomeAlbum, onClick: () -> Unit) {
    val palette = homePalette()
    Column(
        modifier = Modifier
            .width(144.dp)
            .clip(HomeShapes.cell)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.cell)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SongArtwork(
            artworkUri = item.album.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(HomeShapes.artwork)
                .border(1.dp, palette.borderSoft, HomeShapes.artwork),
        )
        Column {
            Text(
                text = item.album.title,
                style = HomeType.cardTitle,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.album.artist,
                style = HomeType.label,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Recently added (horizontal groups of 3 stacked cells)
// ---------------------------------------------------------------------------

@Composable
private fun HomeRecentlyAddedSection(
    home: HomeData,
    actions: HomeActions,
    onMore: (Song) -> Unit,
) {
    val queue = remember(home.recentlyAdded) { home.recentlyAdded.map { it.song } }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeSectionHeader(
            title = stringResource(R.string.home_recently_added),
            count = home.recentlyAdded.size,
            onClick = { actions.onOpenList(HomeListKind.RECENTLY_ADDED) },
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        val groups = remember(home.recentlyAdded) { home.recentlyAdded.chunked(3) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(groups, key = { group -> group.first().song.id }) { group ->
                Column(
                    modifier = Modifier.width(310.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    group.forEachIndexed { index, item ->
                        RecentCell(
                            item = item,
                            shape = recentCellShape(group.size, index),
                            onClick = { actions.onPlayFrom(item.song, queue, QueueSource.HOME) },
                            onMore = { onMore(item.song) },
                        )
                    }
                }
            }
        }
    }
}

private fun recentCellShape(groupSize: Int, index: Int): RoundedCornerShape = when {
    groupSize <= 1 -> HomeShapes.recentSingle
    index == 0 -> HomeShapes.recentTop
    index == groupSize - 1 -> HomeShapes.recentBottom
    else -> HomeShapes.recentMiddle
}

@Composable
private fun RecentCell(
    item: HomeRecentSong,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val palette = homePalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SongArtwork(
            artworkUri = item.song.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(HomeShapes.artwork)
                .border(
                    1.dp,
                    if (item.isNew) palette.artworkBorderActive else palette.artworkBorderSoft,
                    HomeShapes.artwork,
                ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.song.title,
                    style = HomeType.cardTitle,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isNew) {
                    Text(
                        text = stringResource(R.string.home_new_badge),
                        style = HomeType.monoSmall,
                        color = palette.primary,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(HomeShapes.badge)
                            .background(palette.newBadgeFill)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "${item.song.artist} · ${formatDuration(item.song.durationMs)}",
                style = HomeType.label,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RowMoreButton(songTitle = item.song.title, onClick = onMore)
    }
}

// ---------------------------------------------------------------------------
// Recent artists
// ---------------------------------------------------------------------------

@Composable
private fun HomeRecentArtistsSection(home: HomeData, actions: HomeActions) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeSectionHeader(
            title = stringResource(R.string.home_recent_artists),
            count = home.recentArtists.size,
            onClick = { actions.onOpenList(HomeListKind.RECENT_ARTISTS) },
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(home.recentArtists, key = { _, artist -> artist.id }) { index, artist ->
                RecentArtistCell(
                    artist = artist,
                    highlighted = index == 0,
                    onClick = { actions.onOpenArtist(artist.id) },
                )
            }
        }
    }
}

@Composable
private fun RecentArtistCell(artist: Artist, highlighted: Boolean, onClick: () -> Unit) {
    val palette = homePalette()
    Column(
        modifier = Modifier
            .width(112.dp)
            .clip(HomeShapes.cell)
            .background(palette.card)
            .border(1.dp, palette.borderStrong, HomeShapes.cell)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SongArtwork(
            artworkUri = artist.artworkUri,
            contentDescription = null,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .border(
                    width = if (highlighted) 2.dp else 1.dp,
                    color = if (highlighted) palette.artistRingActive else palette.borderStrong,
                    shape = CircleShape,
                ),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = artist.name,
                style = HomeType.cardTitle,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    if (artist.songCount == 1) R.string.home_track_count_one else R.string.home_track_count,
                    artist.songCount,
                ),
                style = HomeType.label,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun HomeSectionHeader(
    title: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = homePalette()
    val showAllLabel = stringResource(R.string.home_show_all, title)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = showAllLabel, onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = HomeType.sectionTitle,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = count.toString(),
                style = HomeType.monoSmall,
                color = palette.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(palette.card)
                .border(1.dp, palette.borderMedium, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = showAllLabel,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun RowMoreButton(songTitle: String, onClick: () -> Unit) {
    val palette = homePalette()
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = stringResource(R.string.home_more_options, songTitle),
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun playsLabel(count: Int): String =
    if (count == 1) {
        stringResource(R.string.home_plays_count_one, count)
    } else {
        stringResource(R.string.home_plays_count, count)
    }

@Composable
private fun relativePlayedTime(lastPlayedAt: Long, now: Long): String {
    val diffMs = (now - lastPlayedAt).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 1L -> stringResource(R.string.home_just_now)
        minutes < 60L -> stringResource(R.string.home_minutes_ago, minutes.toInt())
        minutes < 24L * 60L -> stringResource(R.string.home_hours_ago, (minutes / 60L).toInt())
        else -> stringResource(R.string.home_days_ago, (minutes / (24L * 60L)).toInt())
    }
}
