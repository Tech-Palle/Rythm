package com.techpalle.rythm.ui.favourites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavouritesScreen(
    songs: List<Song>,
    favouriteIds: Set<Long>,
    onPlay: (List<Song>, Int) -> Unit,
    onToggle: (Long) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.favourites_title)) }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (songs.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Text(stringResource(R.string.favourites_empty_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.favourites_empty_body))
                }
            } else {
                LazyColumn {
                    items(songs, key = { it.id }) { song ->
                        ListItem(
                            headlineContent = { Text(song.title) },
                            supportingContent = { Text(song.artist) },
                            trailingContent = {
                                IconButton(onClick = { onToggle(song.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = stringResource(R.string.remove_from_favourites),
                                    )
                                }
                            },
                            modifier = Modifier.clickable {
                                val index = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                onPlay(songs, index)
                            },
                        )
                    }
                }
            }
        }
    }
}
