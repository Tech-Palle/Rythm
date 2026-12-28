package com.techpalle.rythm.data

import com.techpalle.rythm.data.local.PlaylistDao
import com.techpalle.rythm.data.local.PlaylistEntity
import com.techpalle.rythm.data.local.PlaylistItemEntity
import com.techpalle.rythm.domain.model.Playlist
import com.techpalle.rythm.domain.model.PlaylistSong
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.AddSongsResult
import com.techpalle.rythm.domain.repository.MusicRepository
import com.techpalle.rythm.domain.repository.PlaylistRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val DURATION_TOLERANCE_MS = 1_000L

class PlaylistRepositoryImpl(
    private val dao: PlaylistDao,
    private val musicRepository: MusicRepository,
) : PlaylistRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    override val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _itemsByPlaylist = MutableStateFlow<Map<Long, List<PlaylistSong>>>(emptyMap())

    private var lastDeleted: Pair<PlaylistEntity, List<PlaylistItemEntity>>? = null

    init {
        scope.launch {
            combine(
                dao.observeAll(),
                dao.observeAllItems(),
                musicRepository.songs,
            ) { entities, items, songs ->
                val resolved = items.groupBy { it.playlistId }
                    .mapValues { (_, list) -> list.map { it.toPlaylistSong(songs) } }
                _itemsByPlaylist.value = resolved

                entities.map { entity ->
                    val playlistSongs = resolved[entity.id].orEmpty()
                    Playlist(
                        id = entity.id,
                        name = entity.name,
                        createdAt = entity.createdAt,
                        updatedAt = entity.updatedAt,
                        songCount = playlistSongs.size,
                        totalDurationMs = playlistSongs.filter { it.available }
                            .sumOf { it.durationMs },
                        artworkUri = entity.artworkUri,
                        description = entity.description,
                    )
                }
            }.collect { _playlists.value = it }
        }
    }

    override fun songs(playlistId: Long): StateFlow<List<PlaylistSong>> =
        _itemsByPlaylist
            .map { it[playlistId].orEmpty() }
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                _itemsByPlaylist.value[playlistId].orEmpty(),
            )

    override suspend fun playlistIdsContaining(songId: Long): Set<Long> =
        withContext(Dispatchers.IO) { dao.playlistIdsForSong(songId).toSet() }

    override suspend fun itemIdInPlaylist(playlistId: Long, songId: Long): Long? =
        withContext(Dispatchers.IO) { dao.itemIdInPlaylist(playlistId, songId) }

    override suspend fun create(name: String): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.insert(
            PlaylistEntity(name = name.trim(), createdAt = now, updatedAt = now),
        )
    }

    override suspend fun rename(id: Long, name: String) = withContext(Dispatchers.IO) {
        dao.getById(id)?.let { dao.update(it.copy(name = name.trim(), updatedAt = System.currentTimeMillis())) }
        Unit
    }

    override suspend fun updateDetails(id: Long, name: String, description: String) =
        withContext(Dispatchers.IO) {
            dao.getById(id)?.let {
                dao.update(
                    it.copy(
                        name = name.trim(),
                        description = description,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            Unit
        }

    override suspend fun setArtwork(id: Long, uri: String) = withContext(Dispatchers.IO) {
        dao.getById(id)?.let {
            dao.update(it.copy(artworkUri = uri, updatedAt = System.currentTimeMillis()))
        }
        Unit
    }

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext
        lastDeleted = entity to dao.items(id)
        dao.delete(entity)
    }

    override suspend fun undoLastDelete() = withContext(Dispatchers.IO) {
        val deleted = lastDeleted ?: return@withContext
        lastDeleted = null
        val newId = dao.insert(deleted.first.copy(id = 0))
        if (deleted.second.isNotEmpty()) {
            dao.insertItems(deleted.second.map { it.copy(id = 0, playlistId = newId) })
        }
    }

    override suspend fun addSongs(playlistId: Long, songs: List<Song>): AddSongsResult =
        withContext(Dispatchers.IO) {
            val existingItems = dao.items(playlistId)
            val existingIds = existingItems.map { it.songId }.toSet()
            val unique = songs.distinctBy { it.id }.filter { it.id !in existingIds }

            if (unique.isNotEmpty()) {
                val nextPosition = (existingItems.maxOfOrNull { it.position } ?: -1) + 1
                val now = System.currentTimeMillis()
                dao.insertItems(
                    unique.mapIndexed { index, song ->
                        PlaylistItemEntity(
                            playlistId = playlistId,
                            songId = song.id,
                            position = nextPosition + index,
                            addedAt = now,
                            snapshotTitle = song.title,
                            snapshotArtist = song.artist,
                            snapshotDurationMs = song.durationMs,
                            snapshotDisplayName = song.displayName,
                        )
                    },
                )
                dao.getById(playlistId)?.let {
                    dao.update(it.copy(updatedAt = System.currentTimeMillis()))
                }
            }
            AddSongsResult(added = unique.size, skipped = songs.size - unique.size)
        }

    override suspend fun removeItem(playlistId: Long, itemId: Long) = withContext(Dispatchers.IO) {
        dao.deleteItem(itemId)
        val remaining = dao.items(playlistId).map { it.id }
        dao.reorder(playlistId, remaining)
        dao.getById(playlistId)?.let {
            dao.update(it.copy(updatedAt = System.currentTimeMillis()))
        }
        Unit
    }

    /** Used after a song file is deleted: drop it from every playlist and reindex. */
    override suspend fun removeSongEverywhere(songId: Long) = withContext(Dispatchers.IO) {
        val playlistIds = dao.playlistIdsContaining(songId)
        dao.deleteItemsBySong(songId)
        playlistIds.forEach { playlistId ->
            dao.reorder(playlistId, dao.items(playlistId).map { it.id })
            dao.getById(playlistId)?.let {
                dao.update(it.copy(updatedAt = System.currentTimeMillis()))
            }
        }
        Unit
    }

    override suspend fun clear(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.clearItems(playlistId)
        dao.getById(playlistId)?.let {
            dao.update(it.copy(updatedAt = System.currentTimeMillis()))
        }
        Unit
    }

    override suspend fun reorder(playlistId: Long, orderedItemIds: List<Long>) =
        withContext(Dispatchers.IO) {
            dao.reorder(playlistId, orderedItemIds)
            dao.getById(playlistId)?.let {
                dao.update(it.copy(updatedAt = System.currentTimeMillis()))
            }
            Unit
        }

    override suspend fun replaceItems(playlistId: Long, items: List<PlaylistSong>) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            dao.replaceItems(
                playlistId,
                items.mapIndexed { index, item ->
                    PlaylistItemEntity(
                        playlistId = playlistId,
                        songId = item.songId,
                        position = index,
                        addedAt = now,
                        snapshotTitle = item.title,
                        snapshotArtist = item.artist,
                        snapshotDurationMs = item.durationMs,
                        snapshotDisplayName = item.displayName,
                    )
                },
            )
            dao.getById(playlistId)?.let {
                dao.update(it.copy(updatedAt = System.currentTimeMillis()))
            }
            Unit
        }

    /**
     * Missing songs are never deleted. Try to relink by display name, then by
     * title + artist + duration within a one-second tolerance. Otherwise the
     * item is surfaced as unavailable so the UI can dim it and playback skips it.
     */
    private fun PlaylistItemEntity.toPlaylistSong(songs: List<Song>): PlaylistSong {
        val match = songs.firstOrNull { it.id == songId }
            ?: songs.firstOrNull { it.displayName.equals(snapshotDisplayName, ignoreCase = true) }
            ?: songs.firstOrNull {
                it.title.equals(snapshotTitle, ignoreCase = true) &&
                    it.artist.equals(snapshotArtist, ignoreCase = true) &&
                    abs(it.durationMs - snapshotDurationMs) <= DURATION_TOLERANCE_MS
            }

        return PlaylistSong(
            itemId = id,
            songId = match?.id ?: songId,
            position = position,
            title = match?.title ?: snapshotTitle,
            artist = match?.artist ?: snapshotArtist,
            durationMs = match?.durationMs ?: snapshotDurationMs,
            displayName = snapshotDisplayName,
            available = match != null,
        )
    }
}
