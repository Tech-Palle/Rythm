package com.techpalle.rythm.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.components.SongActionDialogs
import com.techpalle.rythm.ui.components.SongRow
import com.techpalle.rythm.ui.player.LocalMiniPlayerInset

/**
 * Search screen: query field in the top bar (autofocused), results grouped
 * by Songs / Albums / Artists / Genres. Songs use the uniform [SongRow] with
 * its full overflow menu; album/artist/genre rows open the Library detail.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextField(
                        value = state.query,
                        onValueChange = { onEvent(SearchEvent.QueryChanged(it)) },
                        placeholder = { Text(stringResource(R.string.search_library)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        trailingIcon = if (state.query.isNotEmpty()) {
                            {
                                IconButton(onClick = { onEvent(SearchEvent.ClearQuery) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.clear),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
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
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            !hasResults -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.no_results, state.query.trim()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = LocalMiniPlayerInset.current),
            ) {
                if (state.songs.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_songs)) }
                    items(state.songs, key = { "song-${it.id}" }) { song ->
                        SongRow(
                            song = song,
                            isCurrentlyPlaying = song.id == currentSongId,
                            isUnavailable = !song.isAvailable,
                            isPlaying = isPlaying,
                            isFavourite = song.id in favouriteIds,
                            onToggleFavourite = { onToggleFavourite(it.id) },
                            showFavouriteIndicator = true,
                            onClick = { onSongClick(song, state.songs) },
                            onPlayNext = onPlayNext,
                            onGoToAlbum = onGoToAlbum,
                            onGoToArtist = onGoToArtist,
                            onAddToPlaylist = onAddToPlaylist,
                            onDetails = { detailsSong = it },
                            onShare = onShare,
                            onDelete = { deleteCandidate = it },
                        )
                    }
                }
                if (state.albums.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_albums)) }
                    items(state.albums, key = { "album-${it.id}" }) { album ->
                        AlbumSearchRow(album = album, onClick = { onGoToAlbum(album) })
                    }
                }
                if (state.artists.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_artists)) }
                    items(state.artists, key = { "artist-${it.id}" }) { artist ->
                        ArtistSearchRow(artist = artist, onClick = { onGoToArtist(artist) })
                    }
                }
                if (state.genres.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_genres)) }
                    items(state.genres, key = { "genre-${it.id}" }) { genre ->
                        GenreSearchRow(genre = genre, onClick = { onGoToGenre(genre) })
                    }
                }
            }
        }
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
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun AlbumSearchRow(album: Album, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(album.title) },
        supportingContent = {
            Text(
                album.artist + " · " +
                    stringResource(R.string.songs_count, album.songCount),
            )
        },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = album.artworkUri,
                    contentDescription = stringResource(R.string.album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ArtistSearchRow(artist: Artist, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(artist.name) },
        supportingContent = {
            Text(stringResource(R.string.songs_count, artist.songCount))
        },
        leadingContent = {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(8.dp),
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun GenreSearchRow(genre: Genre, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(genre.name) },
        supportingContent = {
            Text(stringResource(R.string.songs_count, genre.songCount))
        },
        leadingContent = {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .padding(8.dp),
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
