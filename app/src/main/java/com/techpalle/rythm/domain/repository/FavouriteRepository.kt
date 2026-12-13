package com.techpalle.rythm.domain.repository

import kotlinx.coroutines.flow.StateFlow

interface FavouriteRepository {
    val favouriteIds: StateFlow<Set<Long>>
    suspend fun toggle(songId: Long)
    suspend fun remove(songId: Long)
}
