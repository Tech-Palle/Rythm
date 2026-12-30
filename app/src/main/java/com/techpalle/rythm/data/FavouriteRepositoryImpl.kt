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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Favourites on top of DB v4's dual identity:
 *
 *  - `FavoriteEntity.songId` is the legacy MediaStore id (primary key);
 *  - `FavoriteEntity.songIdNew` (`song_id`) is the internal `song.id`.
 *
 * Reads resolve the internal id from `song_id` first, then fall back to
 * matching the legacy id against the library's current MediaStore ids — so
 * favourites saved by older releases keep resolving even before the background
 * backfill runs. New favourites are written with both ids. Unmatched legacy
 * rows stay in the table (never deleted) and simply resolve to no song.
 */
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
            combine(dao.observeAll(), musicRepository.songs) { entities, songs ->
                val songsById = songs.associateBy { it.id }
                val songsByMediaId = songs.groupBy { it.mediaStoreId }
                val resolved = entities.mapNotNull { entity ->
                    val song = resolve(entity, songsById, songsByMediaId) ?: return@mapNotNull null
                    song to entity.addedAt
                }
                val ids = LinkedHashSet<Long>(resolved.size)
                val map = LinkedHashMap<Long, Long>(resolved.size)
                val ordered = resolved.sortedWith(
                    compareByDescending<Pair<Song, Long>> { it.second }
                        .thenByDescending { it.first.id },
                )
                for ((song, addedAt) in resolved) {
                    ids += song.id
                    // Keep the newest timestamp when legacy and new rows resolve to the same song.
                    val existing = map[song.id]
                    if (existing == null || addedAt > existing) map[song.id] = addedAt
                }
                Snapshot(ids, map, ordered.map { it.first }.distinctBy { it.id })
            }.collect { snapshot ->
                _favouriteIds.value = snapshot.ids
                _favourites.value = snapshot.addedAtById
                _favouriteSongs.value = snapshot.songs
            }
        }
    }

    private data class Snapshot(
        val ids: Set<Long>,
        val addedAtById: Map<Long, Long>,
        val songs: List<Song>,
    )

    private fun resolve(
        entity: FavoriteEntity,
        songsById: Map<Long, Song>,
        songsByMediaId: Map<Long, List<Song>>,
    ): Song? {
        entity.songIdNew?.let { id -> songsById[id]?.let { return it } }
        return songsByMediaId[entity.songId]?.firstOrNull()
    }

    /** True when [entity] refers to the internal song [songId] (new column or legacy fallback). */
    private fun FavoriteEntity.refersTo(
        songId: Long,
        songsById: Map<Long, Song>,
        songsByMediaId: Map<Long, List<Song>>,
    ): Boolean = resolve(this, songsById, songsByMediaId)?.id == songId

    private fun contexts(): Pair<Map<Long, Song>, Map<Long, List<Song>>> {
        val songs = musicRepository.songs.value
        return songs.associateBy { it.id } to songs.groupBy { it.mediaStoreId }
    }

    override suspend fun toggle(songId: Long) = withContext(Dispatchers.IO) {
        val entities = dao.observeAll().first()
        val (byId, byMedia) = contexts()
        val existing = entities.firstOrNull { it.refersTo(songId, byId, byMedia) }
        if (existing != null) {
            dao.remove(existing.songId)
        } else {
            dao.upsert(newFavorite(songId, byId))
        }
    }

    override suspend fun add(songId: Long) = withContext(Dispatchers.IO) {
        val entities = dao.observeAll().first()
        val (byId, byMedia) = contexts()
        if (entities.none { it.refersTo(songId, byId, byMedia) }) {
            dao.upsert(newFavorite(songId, byId))
        }
        Unit
    }

    override suspend fun remove(songId: Long) = withContext(Dispatchers.IO) {
        val entities = dao.observeAll().first()
        val (byId, byMedia) = contexts()
        entities.filter { it.refersTo(songId, byId, byMedia) }
            .forEach { dao.remove(it.songId) }
    }

    private fun newFavorite(songId: Long, songsById: Map<Long, Song>): FavoriteEntity {
        val song = songsById[songId]
        return FavoriteEntity(
            songId = song?.mediaStoreId ?: songId,
            addedAt = System.currentTimeMillis(),
            songIdNew = song?.id,
        )
    }
}
