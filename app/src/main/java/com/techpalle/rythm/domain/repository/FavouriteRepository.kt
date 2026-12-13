package com.techpalle.rythm.domain.repository

import com.techpalle.rythm.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface FavouriteRepository {
    val favouriteIds: StateFlow<Set<Long>>

    /** songId -> when it was favourited (epoch millis). */
    val favourites: StateFlow<Map<Long, Long>>

    /**
     * Favourited songs resolved against the live library, newest first.
     * Entries whose files are missing stay in [favourites]/[favouriteIds]
     * (relinking may find them again) but are omitted here.
     */
    val favouriteSongs: StateFlow<List<Song>>
    suspend fun toggle(songId: Long)
    suspend fun add(songId: Long)
    suspend fun remove(songId: Long)
}
