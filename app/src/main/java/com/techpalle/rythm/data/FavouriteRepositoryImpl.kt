package com.techpalle.rythm.data

import com.techpalle.rythm.data.local.FavoriteDao
import com.techpalle.rythm.data.local.FavoriteEntity
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.FavouriteRepository
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FavouriteRepositoryImpl(
    private val dao: FavoriteDao,
    private val musicRepository: MusicRepository,
) : FavouriteRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _favouriteIds = MutableStateFlow<Set<Long>>(emptySet())
    override val favouriteIds: StateFlow<Set<Long>> = _favouriteIds.asStateFlow()

    private val _favourites = MutableStateFlow<Map<Long, Long>>(emptyMap())
    override val favourites: StateFlow<Map<Long, Long>> = _favourites.asStateFlow()

    private val _favouriteSongs = MutableStateFlow<List<Song>>(emptyList())
    override val favouriteSongs: StateFlow<List<Song>> = _favouriteSongs.asStateFlow()

    init {
        scope.launch {
            dao.observeSongIds().collect { ids -> _favouriteIds.value = ids.toSet() }
        }
        scope.launch {
            dao.observeAll().collect { entities ->
                _favourites.value = entities.associate { it.songId to it.addedAt }
            }
        }
        scope.launch {
            combine(dao.observeAll(), musicRepository.songs) { entities, songs ->
                val byId = songs.associateBy { it.id }
                entities.mapNotNull { byId[it.songId] }
            }.collect { _favouriteSongs.value = it }
        }
    }

    override suspend fun toggle(songId: Long) = withContext(Dispatchers.IO) {
        if (dao.isFavorite(songId)) {
            dao.remove(songId)
        } else {
            dao.upsert(FavoriteEntity(songId, System.currentTimeMillis()))
        }
    }

    override suspend fun add(songId: Long) = withContext(Dispatchers.IO) {
        if (!dao.isFavorite(songId)) {
            dao.upsert(FavoriteEntity(songId, System.currentTimeMillis()))
        }
        Unit
    }

    override suspend fun remove(songId: Long) = withContext(Dispatchers.IO) {
        dao.remove(songId)
    }
}
