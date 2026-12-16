package com.techpalle.rythm.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.MusicRepository
import com.techpalle.rythm.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MIN_DURATION_MS = 30_000L
private const val REFRESH_DEBOUNCE_MS = 400L

/**
 * Reads the library live from MediaStore. All queries run on [ioDispatcher];
 * results are published as immutable StateFlow snapshots.
 */
class MediaStoreMusicRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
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

    override suspend fun refresh() = withContext(ioDispatcher) {
        if (!hasStoragePermission()) {
            publish(emptyList())
            return@withContext
        }
        _isLoading.value = true
        val loaded = runCatching { querySongs() }
            .onFailure { _isLoading.value = false }
            .getOrDefault(emptyList())
        publish(loaded)
        _isLoading.value = false
    }

    private fun publish(loaded: List<Song>) {
        snapshot = loaded
        _songs.value = loaded

        val byAlbum = LinkedHashMap<Long, MutableList<Song>>()
        val byArtist = LinkedHashMap<Long, MutableList<Song>>()
        val byGenre = LinkedHashMap<String, MutableList<Song>>()
        loaded.forEach { song ->
            byAlbum.getOrPut(song.albumId) { mutableListOf() }.add(song)
            byArtist.getOrPut(song.artistId) { mutableListOf() }.add(song)
            byGenre.getOrPut(song.genre) { mutableListOf() }.add(song)
        }

        _albums.value = byAlbum.map { (id, songs) ->
            Album(
                id = id,
                title = songs.first().album,
                artist = songs.first().artist,
                songCount = songs.size,
                artworkUri = songs.first().artworkUri,
            )
        }.sortedBy { it.title.lowercase() }

        _artists.value = byArtist.map { (id, songs) ->
                    Artist(
                        id = id,
                        name = songs.first().artist,
                        albumCount = songs.map { it.albumId }.distinct().size,
                        songCount = songs.size,
                        artworkUri = songs.first().artworkUri,
                    )
                }.sortedBy { it.name.lowercase() }

        _genres.value = byGenre.map { (name, songs) ->
            Genre(id = name.hashCode().toLong(), name = name, songCount = songs.size)
        }.sortedBy { it.name.lowercase() }
    }

    private fun querySongs(): List<Song> {
        val resolver = context.contentResolver
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ARTIST_ID)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.BITRATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = buildList {
            add("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            add("${MediaStore.Audio.Media.IS_RINGTONE} = 0")
            add("${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
            add("${MediaStore.Audio.Media.IS_ALARM} = 0")
            add("${MediaStore.Audio.Media.DURATION} >= $MIN_DURATION_MS")
        }.joinToString(" AND ")

        val legacyGenres = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            queryLegacyGenreMembers(resolver)
        } else {
            emptyMap()
        }

        val result = mutableListOf<Song>()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            val folderCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            }
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol).orEmpty()
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.')
                        .ifBlank { context.getString(R.string.unknown_song) }
                val genre = when {
                    genreCol >= 0 -> cursor.getString(genreCol)?.takeIf { it.isNotBlank() }
                    else -> legacyGenres[id]
                } ?: context.getString(R.string.unknown_genre)

                result.add(
                    Song(
                        id = id,
                        title = title,
                        artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() }
                            ?: context.getString(R.string.unknown_artist),
                        artistId = cursor.getLong(artistIdCol),
                        album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() }
                            ?: context.getString(R.string.unknown_album),
                        albumId = cursor.getLong(albumIdCol),
                        genre = genre,
                        durationMs = cursor.getLong(durationCol),
                        track = cursor.getInt(trackCol),
                        year = cursor.getInt(yearCol),
                        dateAdded = cursor.getLong(addedCol),
                        mimeType = cursor.getString(mimeCol).orEmpty(),
                        displayName = displayName,
                        artworkUri = artworkUri(cursor.getLong(albumIdCol)),
                        bitrateKbps = if (bitrateCol >= 0) (cursor.getLong(bitrateCol) / 1000).toInt() else 0,
                        sizeBytes = cursor.getLong(sizeCol),
                        folder = folderPath(cursor, folderCol),
                    )
                )
            }
        }
        return result
    }

    /** Below API 30 there is no GENRE column, so join Genres -> Members manually. */
    private fun queryLegacyGenreMembers(resolver: ContentResolver): Map<Long, String> {
        val members = HashMap<Long, String>()
        resolver.query(
            MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.Audio.Genres._ID,
                MediaStore.Audio.Genres.NAME,
            ),
            null,
            null,
            null,
        )?.use { genres ->
            val idCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
            val nameCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
            while (genres.moveToNext()) {
                val genreId = genres.getLong(idCol)
                val name = genres.getString(nameCol) ?: continue
                val uri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                resolver.query(
                    uri,
                    arrayOf(MediaStore.Audio.Media._ID),
                    null,
                    null,
                    null,
                )?.use { songs ->
                    val songCol = songs.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    while (songs.moveToNext()) {
                        members[songs.getLong(songCol)] = name
                    }
                }
            }
        }
        return members
    }

    /**
     * RELATIVE_PATH (API 29+) already is the folder, e.g. "Music/Downloads/".
     * Below that, derive the parent folder from the absolute DATA path.
     */
    private fun folderPath(cursor: android.database.Cursor, folderCol: Int): String {
        if (folderCol < 0) return ""
        val raw = cursor.getString(folderCol).orEmpty()
        if (raw.isEmpty()) return ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            raw.trimEnd('/')
        } else {
            java.io.File(raw).parent?.trimEnd('/').orEmpty()
        }
    }

    /**
     * Coil loads the standard album-art content URI directly and shows the
     * placeholder when no art exists. This avoids decoding thumbnails just to
     * check for them; see docs/DECISIONS.md.
     */
    private fun artworkUri(albumId: Long): String? = runCatching {
        if (albumId <= 0) return null
        ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId,
        ).toString()
    }.getOrNull()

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
}
