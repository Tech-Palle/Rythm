package com.techpalle.rythm.ui.playlists

import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song

/**
 * Artwork URLs for a playlist's own collage, in playlist order.
 *
 * Only available items are considered, and songs are resolved by their stored
 * song IDs rather than from the global library order. An empty result means the
 * caller must show the default playlist artwork instead of a collage.
 */
internal fun playlistCollageUris(
    items: List<PlaylistSong>,
    findSong: (Long) -> Song?,
): List<String?> = items
    .filter { it.available }
    .take(4)
    .map { item -> findSong(item.songId)?.artworkUri }
