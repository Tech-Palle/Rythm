package com.techpalle.rythm.domain.repository

import kotlinx.coroutines.flow.StateFlow

interface FavouriteRepository {
    val favouriteIds: StateFlow<Set<Long>>

    /** songId -> when it was favourited (epoch millis). */
    val favourites: StateFlow<Map<Long, Long>>
    suspend fun toggle(songId: Long)
    suspend fun remove(songId: Long)
}
