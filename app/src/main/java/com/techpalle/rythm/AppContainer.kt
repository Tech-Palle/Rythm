@file:SuppressLint("UnsafeOptInUsageError")

package com.techpalle.rythm

import android.annotation.SuppressLint
import android.content.Context
import com.techpalle.rythm.data.FavouriteRepositoryImpl
import com.techpalle.rythm.data.HomeRepository
import com.techpalle.rythm.data.LibraryFilterRepository
import com.techpalle.rythm.data.MediaStoreMusicRepository
import com.techpalle.rythm.data.PlaylistRepositoryImpl
import com.techpalle.rythm.data.SortPreferences
import com.techpalle.rythm.data.local.DatabaseHolder
import com.techpalle.rythm.data.local.DatabaseState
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
import com.techpalle.rythm.playback.PlayTracker
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/**
 * Manual constructor injection. One instance lives for the process, so UI can be
 * replaced without touching data or playback wiring.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Safe-open gate: backup, version check, migration, verification. */
    val databaseHolder = DatabaseHolder(appContext)

    val sortPreferences: SortPreferences by lazy { SortPreferences(appContext) }

    /** Records listening history into the DB; resilient to the DB not being ready yet. */
    val playTracker: PlayTracker by lazy {
        PlayTracker(databaseProvider = { databaseHolder.database })
    }

    val musicRepository: MusicRepository by lazy {
        MediaStoreMusicRepository(appContext, databaseHolder, sortPreferences)
    }

    /** Single shared filter pipeline over the raw library and persisted settings. */
    val libraryFilterRepository: LibraryFilterRepository by lazy {
        LibraryFilterRepository(musicRepository, sortPreferences)
    }

    /** Internal Room id: only valid after [DatabaseState.Ready]. */
    private val database: RythmDatabase
        get() = databaseHolder.database ?: error("Database is not ready")

    val favouriteRepository: FavouriteRepository by lazy {
        FavouriteRepositoryImpl(database.favoriteDao(), musicRepository)
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepositoryImpl(database.playlistDao(), musicRepository)
    }

    val homeRepository: HomeRepository by lazy {
        HomeRepository(databaseHolder, musicRepository, favouriteRepository)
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

    init {
        databaseHolder.open()
        appScope.launch {
            sortPreferences.observeDoNotRecordHistory().collect { doNotRecord ->
                playTracker.setRecordingEnabled(!doNotRecord)
            }
        }
        // Crash recovery + background library sync/backfill start as soon as the
        // database passed the safe-open gate. Both are idempotent and resumable.
        appScope.launch {
            databaseHolder.state.filterIsInstance<DatabaseState.Ready>().collect {
                runCatching { playTracker.recoverOpenEvents() }
                    .onFailure { android.util.Log.e("RythmApp", "recoverOpenEvents failed", it) }
                runCatching { musicRepository.refresh() }
                    .onFailure { android.util.Log.e("RythmApp", "initial library sync failed", it) }
            }
        }
    }
}
