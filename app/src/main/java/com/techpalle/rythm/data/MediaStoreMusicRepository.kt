package com.techpalle.rythm.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import com.techpalle.rythm.R
import com.techpalle.rythm.data.local.DatabaseHolder
import com.techpalle.rythm.data.local.DatabaseState
import com.techpalle.rythm.data.local.VisibleSongRow
import com.techpalle.rythm.domain.LibraryGrouping
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REFRESH_DEBOUNCE_MS = 400L

/**
 * The app's library source: the Room mirror of MediaStore (`song`, `artist`,
 * `album`, `folder`, `genre`, `song_genre`). Only songs flagged `is_visible`
 * are published; visibility is computed in one place by the sync layer from
 * availability, hidden/excluded flags, "Ignore short clips" and
 * "Skip call recordings".
 *
 * [refresh] rescans MediaStore into Room (debounced after ContentObserver
 * notifications, or on demand), then republishes the Room snapshot.
 */
class MediaStoreMusicRepository(
    private val context: Context,
    private val databaseHolder: DatabaseHolder,
    private val sortPreferences: SortPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    scanner: MediaStoreScanner = MediaStoreScanner(context),
) : MusicRepository {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    override val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    override val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _artists = MutableStateFlow<List<Artist>>(emptyList())
    override val artists: StateFlow<List<Artist>> = _artists.asStateFlow()

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    override val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var refreshJob: Job? = null
    private var snapshot: List<Song> = emptyList()

    private val unknownGenre: String = context.getString(R.string.unknown_genre)

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            scheduleRefresh()
        }
    }

    init {
        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        }
        // Publish Room's visible songs live whenever the mirror changes.
        scope.launch {
            databaseHolder.state
                .filterIsInstance<DatabaseState.Ready>()
                .flatMapLatest { state ->
                    state.database.libraryDao().observeVisibleSongs()
                        .map { rows -> rows.map(::toSong) }
                        .flowOn(ioDispatcher)
                }
                .collect { publish(it) }
        }
        // Re-filter immediately when "Ignore short clips" or "Skip call recordings" changes.
        scope.launch {
            sortPreferences.observeLibraryFilter().collect { settings ->
                runCatching { applyFilterSettings(settings) }
                    .onFailure { Log.e(TAG, "visibility update failed", it) }
            }
        }
    }

    fun hasStoragePermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun scheduleRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            delay(REFRESH_DEBOUNCE_MS)
            refresh()
        }
    }

    override suspend fun refresh() {
        if (!hasStoragePermission()) {
            publish(emptyList())
            return
        }
        val database = databaseHolder.database ?: return
        _isLoading.value = true
        try {
            val settings = sortPreferences.observeLibraryFilter().first()
            val sync = LibrarySyncRepository(context, database)
            runCatching { sync.sync(settings) }
                .onFailure { Log.e(TAG, "library sync failed", it) }
            // Publish the latest Room snapshot immediately so callers awaiting
            // refresh() (permission grant, pull refresh, resume) see fresh data.
            val rows = withContext(ioDispatcher) {
                runCatching { database.libraryDao().observeVisibleSongs().first() }
                    .getOrDefault(emptyList())
            }
            publish(rows.map(::toSong))
        } finally {
            _isLoading.value = false
        }
    }

    private suspend fun applyFilterSettings(settings: LibraryFilterSettings) {
        val database = databaseHolder.database ?: return
        LibrarySyncRepository(context, database).recomputeVisibility(settings)
    }

    private fun publish(loaded: List<Song>) {
        snapshot = loaded
        _songs.value = loaded
        _albums.value = LibraryGrouping.albums(loaded)
        _artists.value = LibraryGrouping.artists(loaded)
        _genres.value = LibraryGrouping.genres(loaded)
    }

    private fun toSong(row: VisibleSongRow): Song {
        val entity = row.song
        return Song(
            id = entity.id,
            title = entity.title,
            artist = entity.artistName,
            artistId = entity.artistId,
            album = entity.albumTitle,
            albumId = entity.albumId,
            genre = row.genres?.takeIf { it.isNotBlank() } ?: unknownGenre,
            durationMs = entity.durationMs,
            track = entity.trackNo,
            year = entity.year ?: 0,
            dateAdded = entity.dateAdded,
            mimeType = entity.mimeType,
            displayName = entity.displayName,
            artworkUri = MediaStoreScanner.artworkUri(row.albumMediaStoreId),
            bitrateKbps = entity.bitrateKbps ?: 0,
            sizeBytes = entity.sizeBytes,
            folder = row.folderPath,
            mediaStoreId = entity.mediaStoreId,
            volumeName = entity.volumeName,
        )
    }

    override fun songsForAlbum(albumId: Long): List<Song> =
        snapshot.filter { it.albumId == albumId }

    override fun songsForArtist(artistId: Long): List<Song> =
        snapshot.filter { it.artistId == artistId }

    override fun songsForGenre(genreId: Long): List<Song> =
        snapshot.filter { it.genre.hashCode().toLong() == genreId }

    override fun albumsForArtist(artistId: Long): List<Album> {
        val albumIds = snapshot.filter { it.artistId == artistId }
            .map { it.albumId }.toSet()
        return _albums.value.filter { it.id in albumIds }
    }

    override fun findSong(songId: Long): Song? = snapshot.firstOrNull { it.id == songId }

    private companion object {
        const val TAG = "RythmMusicRepo"
    }
}
