package com.techpalle.rythm

import android.content.Context
import androidx.room.Room
import com.techpalle.rythm.data.FavouriteRepositoryImpl
import com.techpalle.rythm.data.LibraryFilterRepository
import com.techpalle.rythm.data.MediaStoreMusicRepository
import com.techpalle.rythm.data.PlaylistRepositoryImpl
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.data.local.RythmDatabase
import com.techpalle.rythm.domain.repository.FavouriteRepository
import com.techpalle.rythm.domain.repository.MusicRepository
import com.techpalle.rythm.domain.repository.PlaylistRepository
import com.techpalle.rythm.playback.PlaybackController

/**
 * Manual constructor injection. One instance lives for the process, so UI can be
 * replaced without touching data or playback wiring.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val musicRepository: MusicRepository = MediaStoreMusicRepository(appContext)

    val sortPreferences: SortPreferences by lazy { SortPreferences(appContext) }

    /** Single shared filter pipeline over the raw library and persisted settings. */
    val libraryFilterRepository: LibraryFilterRepository by lazy {
        LibraryFilterRepository(musicRepository, sortPreferences)
    }

    private val database: RythmDatabase by lazy {
        Room.databaseBuilder(appContext, RythmDatabase::class.java, "rythm.db")
            .addMigrations(*RythmDatabase.ALL_MIGRATIONS)
            .build()
    }

    val favouriteRepository: FavouriteRepository by lazy {
        FavouriteRepositoryImpl(database.favoriteDao(), musicRepository)
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepositoryImpl(database.playlistDao(), musicRepository)
    }

    val playbackController: PlaybackController by lazy { PlaybackController(appContext) }
}
