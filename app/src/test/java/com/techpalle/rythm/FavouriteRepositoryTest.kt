package com.techpalle.rythm

import com.techpalle.rythm.data.FavouriteRepositoryImpl
import com.techpalle.rythm.data.local.FavoriteDao
import com.techpalle.rythm.data.local.FavoriteEntity
import com.techpalle.rythm.domain.model.Album
import com.techpalle.rythm.domain.model.Artist
import com.techpalle.rythm.domain.model.Genre
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeFavoriteDao : FavoriteDao {
    val entities = MutableStateFlow<List<FavoriteEntity>>(emptyList())

    // Mirrors the real DAO: newest first, derived live from the stored entities.
    override fun observeAll(): Flow<List<FavoriteEntity>> =
        entities.map { list -> list.sortedByDescending { it.addedAt } }

    override fun observeSongIds(): Flow<List<Long>> =
        entities.map { list -> list.map { it.songId } }

    override suspend fun isFavorite(songId: Long): Boolean =
        entities.value.any { it.songId == songId }

    override suspend fun upsert(favorite: FavoriteEntity) {
        entities.value = (entities.value.filter { it.songId != favorite.songId } + favorite)
            .sortedByDescending { it.addedAt }
    }

    override suspend fun remove(songId: Long) {
        entities.value = entities.value.filter { it.songId != songId }
    }
}

private class FakeMusicRepository(songs: List<Song>) : MusicRepository {
    override val songs: StateFlow<List<Song>> = MutableStateFlow(songs)
    override val albums: StateFlow<List<Album>> = MutableStateFlow(emptyList())
    override val artists: StateFlow<List<Artist>> = MutableStateFlow(emptyList())
    override val genres: StateFlow<List<Genre>> = MutableStateFlow(emptyList())
    override val isLoading: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun refresh() = Unit
    override fun songsForAlbum(albumId: Long): List<Song> = songs.value.filter { it.albumId == albumId }
    override fun songsForArtist(artistId: Long): List<Song> = songs.value.filter { it.artistId == artistId }
    override fun songsForGenre(genreId: Long): List<Song> = songs.value.filter { it.genre.hashCode().toLong() == genreId }
    override fun albumsForArtist(artistId: Long): List<Album> = emptyList()
    override fun findSong(songId: Long): Song? = songs.value.firstOrNull { it.id == songId }
}

private fun testSong(id: Long) = Song(
    id = id,
    title = "t$id",
    artist = "a$id",
    artistId = id,
    album = "al$id",
    albumId = id,
    genre = "g",
    durationMs = 1000,
    track = 0,
    year = 2000,
    dateAdded = id,
    mimeType = "audio/mpeg",
    displayName = "t$id.mp3",
    artworkUri = null,
)

class FavouriteRepositoryTest {

    private lateinit var dao: FakeFavoriteDao
    private lateinit var repository: FavouriteRepositoryImpl

    @Before
    fun setUp() {
        dao = FakeFavoriteDao()
        repository = FavouriteRepositoryImpl(dao, FakeMusicRepository(listOf(testSong(1), testSong(2), testSong(3))))
    }

    @Test
    fun `toggle adds then removes`() = runBlocking<Unit> {
        repository.toggle(1)
        assertTrue(repository.favouriteIds.first { it.contains(1L) }.contains(1L))

        repository.toggle(1)
        withTimeout(2000) {
            repository.favouriteIds.first { it.isEmpty() }
        }
        assertEquals(emptyMap<Long, Long>(), repository.favourites.value)
    }

    @Test
    fun `add is idempotent and keeps the original addedAt`() = runBlocking<Unit> {
        repository.add(1)
        val first = withTimeout(2000) { repository.favourites.first { it.containsKey(1L) } }
        repository.add(1)
        val second = withTimeout(2000) { repository.favourites.first { it.size == 1 } }
        assertEquals(first, second)
        assertEquals(1, dao.entities.value.size)
    }

    @Test
    fun `remove clears the favourite`() = runBlocking<Unit> {
        repository.add(2)
        withTimeout(2000) { repository.favourites.first { it.containsKey(2L) } }
        repository.remove(2)
        withTimeout(2000) { repository.favourites.first { it.isEmpty() } }
        assertEquals(emptyList<Long>(), dao.entities.value.map { it.songId })
    }

    @Test
    fun `undo is toggling again`() = runBlocking<Unit> {
        repository.toggle(3)
        withTimeout(2000) { repository.favouriteIds.first { it.contains(3L) } }
        repository.toggle(3)
        withTimeout(2000) { repository.favouriteIds.first { it.isEmpty() } }
        repository.toggle(3)
        withTimeout(2000) { repository.favouriteIds.first { it.contains(3L) } }
    }

    @Test
    fun `favouriteSongs resolves newest first and skips missing files`() = runBlocking<Unit> {
        dao.entities.value = listOf(
            FavoriteEntity(songId = 1, addedAt = 100),
            FavoriteEntity(songId = 2, addedAt = 300),
            FavoriteEntity(songId = 3, addedAt = 200),
            FavoriteEntity(songId = 99, addedAt = 400),
        )
        val songs = withTimeout(2000) {
            repository.favouriteSongs.first { it.size == 3 }
        }
        // Newest-first by addedAt among resolvable songs; 99 stays favourited
        // (relinking may find it again) but is omitted from resolved songs.
        assertEquals(listOf(2L, 3L, 1L), songs.map { it.id })
        assertTrue(repository.favouriteIds.value.contains(99L) || 99L in repository.favourites.value.keys)
    }
}
