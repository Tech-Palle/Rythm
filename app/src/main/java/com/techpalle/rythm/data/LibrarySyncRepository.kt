package com.techpalle.rythm.data

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.room.withTransaction
import com.techpalle.rythm.data.local.AlbumEntity
import com.techpalle.rythm.data.local.ArtistEntity
import com.techpalle.rythm.data.local.FolderEntity
import com.techpalle.rythm.data.local.GenreEntity
import com.techpalle.rythm.data.local.RythmDatabase
import com.techpalle.rythm.data.local.SongEntity
import com.techpalle.rythm.data.local.SongGenreEntity
import com.techpalle.rythm.data.local.SyncStateEntity
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.library.GenreSplitter
import com.techpalle.rythm.domain.library.StableKey
import com.techpalle.rythm.domain.library.TextSortKey
import com.techpalle.rythm.domain.library.VisibleRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of one library sync, also persisted in `sync_state`. */
data class SyncSummary(
    val scanned: Int = 0,
    val inserted: Int = 0,
    val updated: Int = 0,
    val relinked: Int = 0,
    val missing: Int = 0,
    val fullRescan: Boolean = false,
    val unmatchedFavorites: Int = 0,
    val unmatchedPlaylistItems: Int = 0,
)

/**
 * Mirrors MediaStore into the Room `song`/`artist`/`album`/`folder`/`genre`
 * tables. Every run is an idempotent full diff:
 *
 *  - generation unchanged: incremental upsert by (volume, MediaStore id);
 *  - generation changed: the same diff runs as a full rescan, so deletions
 *    are always detected by comparing current MediaStore ids (MediaStore
 *    generation queries never report deletions themselves).
 *  - moved/renamed files: matched by `stable_key`, then only if exactly one
 *    existing song matches on size + duration + normalized title.
 *  - rows missing from the scan are kept and flagged unavailable (never deleted).
 *  - the whole merge is one SQLite transaction with `sync_state` phase markers,
 *    so a process kill mid-sync leaves the mirror consistent and the next
 *    launch simply runs the sync again.
 */
class LibrarySyncRepository(
    private val context: Context,
    private val database: RythmDatabase,
    private val scanner: MediaStoreScanner = MediaStoreScanner(context),
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val libraryDao get() = database.libraryDao()
    private val syncDao get() = database.syncStateDao()

    suspend fun mediaStoreGeneration(): Long = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.getVersion(context).toLongOrNull() ?: 0L
        }
    }.getOrDefault(0L)

    /** Runs the full diff + visibility + legacy-id backfill. */
    suspend fun sync(settings: LibraryFilterSettings): SyncSummary = withContext(ioDispatcher) {
        val generation = mediaStoreGeneration()
        val scanned = scanner.scan()
        val now = clock()
        val normalized = settings.normalized()

        database.withTransaction {
            syncDao.put(SyncStateEntity(KEY_PHASE, PHASE_MERGING))
            val previousGeneration = syncDao.get(KEY_GENERATION)?.toLongOrNull()
            val fullRescan = previousGeneration != null && previousGeneration != generation

            val existingSongs = libraryDao.allSongs()
            val folders = libraryDao.allFolders().toMutableList()
            val artists = libraryDao.allArtists().toMutableList()
            val albums = libraryDao.allAlbums().toMutableList()
            val genres = libraryDao.allGenres().toMutableList()
            val existingGenres = libraryDao.allSongGenres().groupBy({ it.songId }, { it.genreId })

            val folderByPath = folders.associateBy { it.relativePath }.toMutableMap()
            val artistByName = artists.associateBy { it.nameSort }.toMutableMap()
            val genreByName = genres.associateBy { it.nameSort }.toMutableMap()
            val albumByKey = albums.associateBy { albumKey(it.title, it.albumArtistId, it.year) }.toMutableMap()
            val existingByMediaKey = existingSongs.associateBy { it.volumeName to it.mediaStoreId }.toMutableMap()
            val existingByStableKey = existingSongs.groupBy { it.stableKey }
            val existingById = existingSongs.associateBy { it.id }
            val scannedMediaKeys = scanned.mapTo(HashSet()) { it.volumeName to it.mediaStoreId }

            val newFolders = mutableListOf<FolderEntity>()
            val newArtists = mutableListOf<ArtistEntity>()
            val newAlbums = mutableListOf<AlbumEntity>()
            val newGenres = mutableListOf<GenreEntity>()

            val touchedSongs = LinkedHashMap<Long, SongEntity>()
            val genreRows = mutableListOf<SongGenreEntity>()
            val clearedGenreSongIds = mutableListOf<Long>()
            val usedExistingIds = HashSet<Long>()
            var inserted = 0
            var updated = 0
            var relinked = 0

            for (track in scanned) {
                val stableKey = StableKey.of(
                    relativePath = track.relativePath,
                    displayName = track.displayName,
                    sizeBytes = track.sizeBytes,
                    durationMs = track.durationMs,
                )
                val mediaKey = track.volumeName to track.mediaStoreId

                // 1) Same MediaStore identity.
                var match = existingByMediaKey[mediaKey]?.takeIf { it.id !in usedExistingIds }
                var wasRelinked = false

                // 2) Same stable identity (path + name + size + duration).
                if (match == null) {
                    val candidates = existingByStableKey[stableKey]
                        ?.filter {
                            it.id !in usedExistingIds &&
                                (it.volumeName to it.mediaStoreId) !in scannedMediaKeys
                        }
                        .orEmpty()
                    if (candidates.size == 1) {
                        match = candidates.first()
                        wasRelinked = true
                    }
                }

                // 3) Moved/renamed fallback: same size, duration and normalized
                //    title, and only when EXACTLY ONE existing song fits.
                if (match == null) {
                    val titleKey = TextSortKey.sortKey(track.title)
                    val candidates = existingSongs.filter { existing ->
                        existing.id !in usedExistingIds &&
                            (existing.volumeName to existing.mediaStoreId) !in scannedMediaKeys &&
                            existing.sizeBytes == track.sizeBytes &&
                            existing.durationMs == track.durationMs &&
                            TextSortKey.sortKey(existing.title) == titleKey
                    }
                    if (candidates.size == 1) {
                        match = candidates.first()
                        wasRelinked = true
                    }
                }

                // --- Resolve folder / artist / album / genre parents ---
                val folder = folderByPath.getOrPut(track.relativePath) {
                    val created = FolderEntity(
                        relativePath = track.relativePath,
                        name = track.relativePath.substringAfterLast('/').ifEmpty { track.relativePath },
                    )
                    val id = runCatching { libraryDao.insertFolder(created) }.getOrDefault(-1L)
                    val resolved = if (id > 0) {
                        created.copy(id = id).also { newFolders += it }
                    } else {
                        libraryDao.folderByPath(track.relativePath) ?: created
                    }
                    resolved
                }

                val artistKey = TextSortKey.identityKey(track.artist)
                val artist = artistByName.getOrPut(artistKey) {
                    val created = ArtistEntity(
                        name = track.artist,
                        nameSort = artistKey,
                        nameLetter = TextSortKey.letter(track.artist),
                    )
                    val id = runCatching { libraryDao.insertArtist(created) }.getOrDefault(-1L)
                    val resolved = if (id > 0) {
                        created.copy(id = id).also { newArtists += it }
                    } else {
                        libraryDao.artistByNameSort(artistKey) ?: created
                    }
                    resolved
                }

                val albumTitle = track.album
                val albumYear = track.year
                val key = albumKey(albumTitle, artist.id, albumYear)
                val album = albumByKey.getOrPut(key) {
                    val created = AlbumEntity(
                        title = albumTitle,
                        titleSort = TextSortKey.sortKey(albumTitle),
                        titleLetter = TextSortKey.letter(albumTitle),
                        albumArtistId = artist.id,
                        year = albumYear,
                        mediaStoreAlbumId = track.mediaStoreAlbumId.takeIf { it > 0 },
                    )
                    val id = runCatching {
                        libraryDao.insertAlbum(created)
                    }.getOrDefault(-1L)
                    val resolved = if (id > 0) {
                        created.copy(id = id).also { newAlbums += it }
                    } else {
                        albumByKey.values.firstOrNull { it.title == albumTitle && it.albumArtistId == artist.id && it.year == albumYear }
                            ?: created
                    }
                    resolved
                }

                val baseSong = match
                val songId: Long
                if (baseSong == null) {
                    val entity = SongEntity(
                        mediaStoreId = track.mediaStoreId,
                        volumeName = track.volumeName,
                        stableKey = stableKey,
                        relativePath = track.relativePath,
                        displayName = track.displayName,
                        folderId = folder.id,
                        title = track.title,
                        titleSort = TextSortKey.sortKey(track.title),
                        titleLetter = TextSortKey.letter(track.title),
                        artistId = artist.id,
                        albumId = album.id,
                        albumArtistId = artist.id,
                        artistName = track.artist,
                        albumTitle = albumTitle,
                        trackNo = track.trackNo,
                        discNo = track.discNo,
                        year = albumYear,
                        durationMs = track.durationMs,
                        sizeBytes = track.sizeBytes,
                        mimeType = track.mimeType,
                        bitrateKbps = track.bitrateKbps,
                        kind = track.kind,
                        dateAdded = track.dateAdded,
                        dateModified = track.dateModified,
                        firstSeenAt = now,
                        isAvailable = true,
                        isHidden = false,
                        isVisible = false,
                    )
                    val id = libraryDao.insertSong(entity)
                    songId = id
                    inserted++
                    touchedSongs[id] = entity.copy(id = id)
                } else {
                    songId = baseSong.id
                    val entity = baseSong.copy(
                        mediaStoreId = track.mediaStoreId,
                        volumeName = track.volumeName,
                        stableKey = stableKey,
                        relativePath = track.relativePath,
                        displayName = track.displayName,
                        folderId = folder.id,
                        title = track.title,
                        titleSort = TextSortKey.sortKey(track.title),
                        titleLetter = TextSortKey.letter(track.title),
                        artistId = artist.id,
                        albumId = album.id,
                        albumArtistId = artist.id,
                        artistName = track.artist,
                        albumTitle = albumTitle,
                        trackNo = track.trackNo,
                        discNo = track.discNo,
                        year = albumYear,
                        durationMs = track.durationMs,
                        sizeBytes = track.sizeBytes,
                        mimeType = track.mimeType,
                        bitrateKbps = track.bitrateKbps,
                        kind = track.kind,
                        dateAdded = track.dateAdded,
                        dateModified = track.dateModified,
                        isAvailable = true,
                        missingSince = null,
                    )
                    touchedSongs[songId] = entity
                    if (wasRelinked) relinked++ else updated++
                }
                usedExistingIds += songId
                existingByMediaKey[mediaKey] = touchedSongs.getValue(songId)

                // Genres (song_genre join rows): replace only when they changed.
                val names = GenreSplitter.split(track.genre).ifEmpty { listOf(track.genre) }
                val genreIds = names.map { rawName ->
                    val nameKey = TextSortKey.identityKey(rawName)
                    genreByName.getOrPut(nameKey) {
                        val created = GenreEntity(name = rawName, nameSort = nameKey)
                        val id = runCatching { libraryDao.insertGenre(created) }.getOrDefault(-1L)
                        val resolved = if (id > 0) {
                            created.copy(id = id).also { newGenres += it }
                        } else {
                            libraryDao.genreByNameSort(nameKey) ?: created
                        }
                        resolved
                    }.id
                }.distinct().sorted()
                val oldGenreIds = existingGenres[songId].orEmpty().sorted()
                if (genreIds != oldGenreIds) {
                    clearedGenreSongIds += songId
                    genreIds.forEach { genreIdsItem ->
                        genreRows += SongGenreEntity(songId = songId, genreId = genreIdsItem)
                    }
                }
            }

            // Songs that vanished from MediaStore stay in the database as unavailable.
            val missingSongs = mutableListOf<SongEntity>()
            existingSongs.forEach { old ->
                if (old.id !in usedExistingIds && old.isAvailable) {
                    val marked = old.copy(
                        isAvailable = false,
                        missingSince = old.missingSince ?: now,
                        isVisible = false,
                    )
                    missingSongs += marked
                }
            }

            // Persist parents first.
            if (newFolders.isNotEmpty()) folders += newFolders
            if (newArtists.isNotEmpty()) artists += newArtists
            if (newAlbums.isNotEmpty()) albums += newAlbums
            if (newGenres.isNotEmpty()) genres += newGenres

            // Compute visibility for every song (touched + missing + untouched).
            val allAfterMerge = LinkedHashMap<Long, SongEntity>()
            existingSongs.forEach { allAfterMerge[it.id] = it }
            touchedSongs.forEach { (id, song) -> allAfterMerge[id] = song }
            missingSongs.forEach { allAfterMerge[it.id] = it }
            val excludedFolders = folders.filter { it.excluded }.mapTo(HashSet()) { it.relativePath }
            val folderPathById = folders.associate { it.id to it.relativePath }

            val finalSongs = allAfterMerge.values.map { song ->
                val visible = VisibleRule.isVisible(
                    isAvailable = song.isAvailable,
                    isHidden = song.isHidden,
                    folderExcluded = folderPathById[song.folderId] in excludedFolders,
                    durationMs = song.durationMs,
                    relativePath = song.relativePath,
                    displayName = song.displayName,
                    settings = normalized,
                )
                if (song.isVisible != visible) song.copy(isVisible = visible) else song
            }

            // Only write songs whose persisted state differs from the loaded row.
            val changed = finalSongs.filter { song ->
                val old = existingById[song.id]
                old != song
            }
            changed.chunked(400).forEach { libraryDao.updateSongs(it) }

            // Genres for touched songs.
            if (clearedGenreSongIds.isNotEmpty()) {
                clearedGenreSongIds.chunked(400).forEach { libraryDao.deleteSongGenresFor(it) }
                genreRows.chunked(400).forEach { libraryDao.insertSongGenres(it) }
            }

            // Aggregate counts over visible songs.
            val visibleSongs = finalSongs.filter { it.isVisible }
            val (updatedArtists, updatedAlbums, updatedFolders) = withCounts(
                artists = artists,
                albums = albums,
                folders = folders,
                visibleSongs = visibleSongs,
            )
            updatedArtists.chunked(400).forEach { libraryDao.updateArtists(it) }
            updatedAlbums.chunked(400).forEach { libraryDao.updateAlbums(it) }
            updatedFolders.chunked(400).forEach { libraryDao.updateFolders(it) }

            // Legacy MediaStore-id -> internal song.id backfill for favourites/playlists.
            syncDao.put(SyncStateEntity(KEY_PHASE, PHASE_BACKFILL))
            val backfilledFav = runCatching { libraryDao.backfillFavorites() }.getOrDefault(0)
            val backfilledPlaylist = runCatching { libraryDao.backfillPlaylistItems() }.getOrDefault(0)
            val backfilledPlaylistNames = runCatching { libraryDao.backfillPlaylistItemsByDisplayName() }.getOrDefault(0)
            val unmatchedFav = runCatching { libraryDao.unmatchedFavorites() }.getOrDefault(0)
            val unmatchedPlaylist = runCatching { libraryDao.unmatchedPlaylistItems() }.getOrDefault(0)

            syncDao.put(SyncStateEntity(KEY_GENERATION, generation.toString()))
            syncDao.put(SyncStateEntity(KEY_LAST_SYNC_AT, now.toString()))
            syncDao.put(SyncStateEntity(KEY_BACKFILL_DONE, "true"))
            syncDao.put(SyncStateEntity(KEY_UNMATCHED_FAVORITES, unmatchedFav.toString()))
            syncDao.put(SyncStateEntity(KEY_UNMATCHED_PLAYLIST, unmatchedPlaylist.toString()))
            if (fullRescan) syncDao.put(SyncStateEntity(KEY_LAST_FULL_RESCAN_AT, now.toString()))
            syncDao.put(SyncStateEntity(KEY_PHASE, PHASE_DONE))

            Log.d(
                TAG,
                "sync scanned=${scanned.size} inserted=$inserted updated=$updated relinked=$relinked " +
                    "missing=${missingSongs.size} fullRescan=$fullRescan " +
                    "backfill(fav=$backfilledFav playlist=$backfilledPlaylist names=$backfilledPlaylistNames) " +
                    "unmatched(fav=$unmatchedFav playlist=$unmatchedPlaylist)",
            )
            SyncSummary(
                scanned = scanned.size,
                inserted = inserted,
                updated = updated,
                relinked = relinked,
                missing = missingSongs.size,
                fullRescan = fullRescan,
                unmatchedFavorites = unmatchedFav,
                unmatchedPlaylistItems = unmatchedPlaylist,
            )
        }
    }

    /**
     * Recomputes `song.is_visible` for every row after a filter setting changed
     * ("Ignore short clips" or "Skip call recordings") and refreshes counts.
     */
    suspend fun recomputeVisibility(settings: LibraryFilterSettings): Int =
        withContext(ioDispatcher) {
            val normalized = settings.normalized()
            database.withTransaction {
                val songs = libraryDao.allSongs()
                val folders = libraryDao.allFolders()
                val excludedFolders = folders.filter { it.excluded }.mapTo(HashSet()) { it.relativePath }
                val folderPathById = folders.associate { it.id to it.relativePath }
                val updated = songs.map { song ->
                    val visible = VisibleRule.isVisible(
                        isAvailable = song.isAvailable,
                        isHidden = song.isHidden,
                        folderExcluded = folderPathById[song.folderId] in excludedFolders,
                        durationMs = song.durationMs,
                        relativePath = song.relativePath,
                        displayName = song.displayName,
                        settings = normalized,
                    )
                    if (song.isVisible == visible) song else song.copy(isVisible = visible)
                }
                val changed = updated.filterIndexed { index, song -> song != songs[index] }
                if (changed.isEmpty()) return@withTransaction 0
                changed.chunked(400).forEach { libraryDao.updateSongs(it) }

                val (artists, albums, updatedFolders) = withCounts(
                    artists = libraryDao.allArtists(),
                    albums = libraryDao.allAlbums(),
                    folders = folders,
                    visibleSongs = updated.filter { it.isVisible },
                )
                artists.chunked(400).forEach { libraryDao.updateArtists(it) }
                albums.chunked(400).forEach { libraryDao.updateAlbums(it) }
                updatedFolders.chunked(400).forEach { libraryDao.updateFolders(it) }
                changed.size
            }
        }

    suspend fun syncPhase(): String? = withContext(ioDispatcher) { syncDao.get(KEY_PHASE) }

    private fun withCounts(
        artists: List<ArtistEntity>,
        albums: List<AlbumEntity>,
        folders: List<FolderEntity>,
        visibleSongs: List<SongEntity>,
    ): Triple<List<ArtistEntity>, List<AlbumEntity>, List<FolderEntity>> {
        val byArtist = visibleSongs.groupBy { it.artistId }
        val byAlbum = visibleSongs.groupBy { it.albumId }
        val byFolder = visibleSongs.groupBy { it.folderId }
        val updatedArtists = artists.map { artist ->
            val list = byArtist[artist.id].orEmpty()
            val count = list.size
            val albumCount = list.mapTo(HashSet()) { it.albumId }.size
            if (artist.songCount == count && artist.albumCount == albumCount) {
                artist
            } else {
                artist.copy(songCount = count, albumCount = albumCount)
            }
        }
        val updatedAlbums = albums.map { album ->
            val list = byAlbum[album.id].orEmpty()
            val count = list.size
            val duration = list.sumOf { it.durationMs }
            if (album.songCount == count && album.totalDurationMs == duration) {
                album
            } else {
                album.copy(songCount = count, totalDurationMs = duration)
            }
        }
        val updatedFolders = folders.map { folder ->
            val count = byFolder[folder.id].orEmpty().size
            if (folder.songCount == count) folder else folder.copy(songCount = count)
        }
        return Triple(updatedArtists, updatedAlbums, updatedFolders)
    }

    companion object {
        private const val TAG = "RythmLibrarySync"
        const val KEY_PHASE = "sync_phase"
        const val KEY_GENERATION = "media_store_generation"
        const val KEY_LAST_SYNC_AT = "last_sync_at"
        const val KEY_LAST_FULL_RESCAN_AT = "last_full_rescan_at"
        const val KEY_BACKFILL_DONE = "backfill_done"
        const val KEY_UNMATCHED_FAVORITES = "unmatched_favorites"
        const val KEY_UNMATCHED_PLAYLIST = "unmatched_playlist_items"
        const val PHASE_MERGING = "merging"
        const val PHASE_BACKFILL = "backfill"
        const val PHASE_DONE = "done"

        fun albumKey(title: String, albumArtistId: Long?, year: Int?): String =
            "${TextSortKey.identityKey(title)}|${albumArtistId ?: 0}|${year ?: 0}"
    }
}
