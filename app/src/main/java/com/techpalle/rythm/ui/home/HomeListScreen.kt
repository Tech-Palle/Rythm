package com.techpalle.rythm.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.HomeAlbum
import com.techpalle.rythm.domain.HomeData
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.playback.QueueSource
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.StitchScreenHeader
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.motion.MotionLogic
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * Lightweight "show all" destination for a For You section. Renders the same
 * live [HomeData] snapshot the home page observes, so counts and rows stay in
 * sync while the list is open.
 */
@Composable
fun HomeListScreen(
    kind: HomeListKind,
    home: HomeData,
    actions: HomeActions,
    onBack: () -> Unit,
) {
    val palette = screenPalette()
    var sheetSong by remember { mutableStateOf<Song?>(null) }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    val localActions = actions.copy(
        onDetails = { detailsSong = it },
        onDelete = { deleteCandidate = it },
    )
    val songs = remember(kind, home) { songsFor(kind, home) }
    val count = when (kind) {
        HomeListKind.TOP_ALBUMS -> home.topAlbums.size
        HomeListKind.RECENT_ARTISTS -> home.recentArtists.size
        else -> songs.size
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        StitchScreenHeader(
            title = stringResource(kind.titleRes),
            onBack = onBack,
            trailing = {
                Text(
                    text = count.toString(),
                    style = StitchType.mono,
                    color = palette.secondaryText,
                )
            },
        )
        when (kind) {
            HomeListKind.TOP_ALBUMS -> AlbumList(
                albums = home.topAlbums,
                onOpenAlbum = localActions.onOpenAlbum,
            )
            HomeListKind.RECENT_ARTISTS -> ArtistList(
                artists = home.recentArtists,
                onOpenArtist = localActions.onOpenArtist,
            )
            else -> SongList(
                songs = songs,
                actions = localActions,
                source = sourceFor(kind),
                emptyText = stringResource(kind.emptyRes),
                onMore = { sheetSong = it },
            )
        }
    }

    sheetSong?.let { song ->
        HomeSongOptionsSheet(
            song = song,
            actions = localActions,
            onDismiss = { sheetSong = null },
        )
    }
    SongActionDialogs(
        detailsSong = detailsSong,
        deleteCandidate = deleteCandidate,
        onDismissDetails = { detailsSong = null },
        onDismissDelete = { deleteCandidate = null },
        onConfirmDelete = { song ->
            deleteCandidate = null
            // Call the host action (not the local copy, which only opens the dialog).
            actions.onDelete(song)
        },
    )
}

private fun songsFor(kind: HomeListKind, home: HomeData): List<Song> = when (kind) {
    HomeListKind.REDISCOVER -> home.rediscover
    HomeListKind.MOST_PLAYED -> home.mostPlayed.map { it.song }
    HomeListKind.RECENTS -> home.recents.map { it.song }
    HomeListKind.TOP_TRACKS -> home.topTracks.map { it.song }
    HomeListKind.RECENTLY_ADDED -> home.recentlyAdded.map { it.song }
    HomeListKind.TOP_ALBUMS, HomeListKind.RECENT_ARTISTS -> emptyList()
}

private fun sourceFor(kind: HomeListKind): QueueSource = when (kind) {
    HomeListKind.MOST_PLAYED,
    HomeListKind.REDISCOVER,
    HomeListKind.RECENTS,
    HomeListKind.TOP_TRACKS,
    HomeListKind.RECENTLY_ADDED,
    HomeListKind.TOP_ALBUMS,
    HomeListKind.RECENT_ARTISTS,
    -> QueueSource.HOME
}

@Composable
private fun SongList(
    songs: List<Song>,
    actions: HomeActions,
    source: QueueSource,
    emptyText: String,
    onMore: (Song) -> Unit,
) {
    if (songs.isEmpty()) {
        HomeListEmpty(text = emptyText)
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .bottomOverscrollStretch(),
        contentPadding = PaddingValues(top = 8.dp, bottom = listBottomPadding()),
    ) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            StitchSongRow(
                song = song,
                isPlaying = actions.isPlaying,
                isCurrent = MotionLogic.isHighlighted(
                    song.id.toString(),
                    actions.currentSongId?.toString(),
                    actions.isPlaying,
                ),
                index = index + 1,
                showFavourite = true,
                isFavourite = song.id in actions.favouriteIds,
                onPlay = { actions.onPlayFrom(song, songs, source) },
                onFavourite = { actions.onToggleFavourite(song) },
                onMore = { onMore(song) },
            )
        }
    }
}

@Composable
private fun AlbumList(albums: List<HomeAlbum>, onOpenAlbum: (Long) -> Unit) {
    if (albums.isEmpty()) {
        HomeListEmpty(text = stringResource(R.string.home_top_albums_empty))
        return
    }
    val palette = screenPalette()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .bottomOverscrollStretch(),
        contentPadding = PaddingValues(top = 8.dp, bottom = listBottomPadding()),
    ) {
        items(albums, key = { it.album.id }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onOpenAlbum(item.album.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongArtwork(
                    artworkUri = item.album.artworkUri,
                    contentDescription = null,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.album.title,
                        style = StitchType.rowTitle,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.album.artist,
                        style = StitchType.meta,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (item.playCount == 1) {
                        stringResource(R.string.home_plays_count_one, item.playCount)
                    } else {
                        stringResource(R.string.home_plays_count, item.playCount)
                    },
                    style = StitchType.mono,
                    color = palette.secondaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ArtistList(artists: List<Artist>, onOpenArtist: (Long) -> Unit) {
    if (artists.isEmpty()) {
        HomeListEmpty(text = stringResource(R.string.home_recent_artists_empty))
        return
    }
    val palette = screenPalette()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .bottomOverscrollStretch(),
        contentPadding = PaddingValues(top = 8.dp, bottom = listBottomPadding()),
    ) {
        items(artists, key = { it.id }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onOpenArtist(artist.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongArtwork(
                    artworkUri = artist.artworkUri,
                    contentDescription = null,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(1.dp, palette.glassBorder, CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = StitchType.rowTitle,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (artist.songCount == 1) R.string.home_track_count_one else R.string.home_track_count,
                            artist.songCount,
                        ),
                        style = StitchType.meta,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeListEmpty(text: String) {
    val palette = screenPalette()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = StitchType.body,
            color = palette.secondaryText,
        )
    }
}
