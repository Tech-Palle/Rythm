@file:SuppressLint("UnsafeOptInUsageError")

package com.techpalle.rythm

import android.annotation.SuppressLint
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
import com.techpalle.rythm.playback.AudioOutputMonitor
import com.techpalle.rythm.playback.OutputProfileController
import com.techpalle.rythm.playback.PlaybackController
import com.techpalle.rythm.playback.rythmAudioAttributes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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

    /**
     * One output monitor for the whole application process, registered once and
     * never duplicated when the playback service restarts.
     */
    val outputMonitor: AudioOutputMonitor by lazy {
        AudioOutputMonitor(appContext, rythmAudioAttributes).also { it.attach() }
    }

    /** One process-wide profile controller; both decks are updated via its sink. */
    val outputProfileController: OutputProfileController by lazy {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        OutputProfileController(
            snapshot = outputMonitor.state,
            outputSettings = sortPreferences.observeOutputProfileSettings(),
            globalSettings = sortPreferences.observeSoundIntelligenceSettings(),
            scope = scope,
            onApply = { /* deck updates are delivered through applySink */ },
            persist = sortPreferences::enqueueOutputProfileSettings,
        )
    }
}
