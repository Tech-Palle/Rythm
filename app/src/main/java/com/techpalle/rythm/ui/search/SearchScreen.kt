package com.techpalle.rythm.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongArtwork
import com.techpalle.rythm.ui.components.StitchSongOptionsSheet
import com.techpalle.rythm.ui.components.LocalAddToQueue
import com.techpalle.rythm.ui.components.StitchSongRow
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * Search screen in the theme-aware Stitch style: an autofocused query pill in a
 * themed header, results grouped by Songs / Albums / Artists / Genres.
 * All interactions (query events, grouping, navigation, song overflow and
 * the details/delete dialogs, mini-player inset) are preserved.
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    onEvent: (SearchEvent) -> Unit,
    onBack: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onGoToAlbum: (Album) -> Unit,
    onGoToArtist: (Artist) -> Unit,
    onGoToGenre: (Genre) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    currentSongId: Long? = null,
    isPlaying: Boolean = false,
    favouriteIds: Set<Long> = emptySet(),
    onToggleFavourite: (Long) -> Unit = {},
) {
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    var optionsSong by remember { mutableStateOf<Song?>(null) }
    val focusRequester = remember { FocusRequester() }
    val palette = screenPalette()
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(palette.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = palette.primaryText,
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = { onEvent(SearchEvent.QueryChanged(it)) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        singleLine = true,
                        textStyle = StitchType.body.copy(color = palette.primaryText),
                        cursorBrush = SolidColor(palette.accent),
                        decorationBox = { innerTextField ->
                            if (state.query.isEmpty()) {
                                Text(
                                    stringResource(R.string.search_library),
                                    style = StitchType.body,
                                    color = palette.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        },
                    )
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onEvent(SearchEvent.ClearQuery) }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.clear),
                                tint = palette.secondaryText,
                            )
                        }
                    }
                }
                HorizontalDivider(color = palette.divider, thickness = 1.dp)
            }
        },
    ) { padding ->
        val hasResults = state.songs.isNotEmpty() || state.albums.isNotEmpty() ||
            state.artists.isNotEmpty() || state.genres.isNotEmpty()

        when {
            state.query.isBlank() -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.search_library),
                    style = StitchType.body,
                    color = palette.secondaryText,
                )
            }
            !hasResults -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.no_results, state.query.trim()),
                    style = StitchType.body,
                    color = palette.secondaryText,
                )
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding).bottomOverscrollStretch(),
                contentPadding = PaddingValues(bottom = listBottomPadding()),
            ) {
                if (state.songs.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_songs), state.songs.size) }
                    items(state.songs, key = { "song-${it.id}" }) { song ->
                        StitchSongRow(
                            song = song,
                            isPlaying = song.id == currentSongId,
                            isFavourite = song.id in favouriteIds,
                            onPlay = { onSongClick(song, state.songs) },
                            onMore = { optionsSong = song },
                        )
                    }
                }
                if (state.albums.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_albums), state.albums.size) }
                    items(state.albums, key = { "album-${it.id}" }) { album ->
                        AlbumSearchRow(album = album, onClick = { onGoToAlbum(album) })
                    }
                }
                if (state.artists.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_artists), state.artists.size) }
                    items(state.artists, key = { "artist-${it.id}" }) { artist ->
                        ArtistSearchRow(artist = artist, onClick = { onGoToArtist(artist) })
                    }
                }
                if (state.genres.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_genres), state.genres.size) }
                    items(state.genres, key = { "genre-${it.id}" }) { genre ->
                        GenreSearchRow(genre = genre, onClick = { onGoToGenre(genre) })
                    }
                }
            }
        }
    }

    val addToQueue = LocalAddToQueue.current
    optionsSong?.let { song ->
        StitchSongOptionsSheet(
            song = song,
            isFavourite = song.id in favouriteIds,
            onToggleFavourite = { onToggleFavourite(song.id) },
            onPlayNext = { onPlayNext(song) },
            onAddToQueue = { addToQueue(song) },
            onGoToAlbum = {
                onGoToAlbum(
                    Album(
                        id = song.albumId,
                        title = song.album,
                        artist = song.artist,
                        songCount = 0,
                        artworkUri = song.artworkUri,
                    ),
                )
            },
            onGoToArtist = {
                onGoToArtist(
                    Artist(
                        id = song.artistId,
                        name = song.artist,
                        albumCount = 0,
                        songCount = 0,
                    ),
                )
            },
            onAddToPlaylist = { onAddToPlaylist(song) },
            onDetails = {
                detailsSong = song
                optionsSong = null
            },
            onShare = { onShare(song) },
            onDelete = {
                deleteCandidate = song
                optionsSong = null
            },
            onDismiss = { optionsSong = null },
        )
    }

    SongActionDialogs(
        detailsSong = detailsSong,
        deleteCandidate = deleteCandidate,
        onDismissDetails = { detailsSong = null },
        onDismissDelete = { deleteCandidate = null },
        onConfirmDelete = { song ->
            deleteCandidate = null
            onDelete(song)
        },
    )
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    val palette = screenPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = StitchType.sectionTitle, color = palette.primaryText)
        Spacer(Modifier.weight(1f))
        Text(
            text = "$count results",
            style = StitchType.meta,
            color = palette.secondaryText,
        )
    }
}

@Composable
private fun AlbumSearchRow(album: Album, onClick: () -> Unit) {
    val palette = screenPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongArtwork(
            artworkUri = album.artworkUri,
            contentDescription = stringResource(R.string.album_art),
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = StitchType.rowTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.artist + " · " +
                    stringResource(R.string.songs_count, album.songCount),
                style = StitchType.meta,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ArtistSearchRow(artist: Artist, onClick: () -> Unit) {
    val palette = screenPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(24.dp),
            )
        }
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
                text = stringResource(R.string.songs_count, artist.songCount),
                style = StitchType.meta,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun GenreSearchRow(genre: Genre, onClick: () -> Unit) {
    val palette = screenPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = genre.name,
                style = StitchType.rowTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.songs_count, genre.songCount),
                style = StitchType.meta,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}
