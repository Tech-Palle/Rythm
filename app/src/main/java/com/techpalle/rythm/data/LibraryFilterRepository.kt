package com.techpalle.rythm.data

import com.techpalle.rythm.domain.FilteredLibrary
import com.techpalle.rythm.domain.LibraryFilter
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * The single shared filtering layer.
 *
 * Combines the raw MediaStore library with the persisted short-clips
 * threshold off the main thread and publishes one filtered snapshot (songs
 * plus albums, artists and genres derived from the surviving songs). Every screen and the
 * player queue consume this snapshot. The raw [MusicRepository] stays
 * unfiltered so hidden songs can still be resolved for saved playlists and
 * favourites without deleting or stripping their stored entries.
 */
class LibraryFilterRepository(
    musicRepository: MusicRepository,
    sortPreferences: SortPreferences,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val scope = CoroutineScope(SupervisorJob() + computeDispatcher)

    /**
     * Persisted short-clips threshold, emitted once DataStore has loaded. Used
     * by the player so a placeholder default can never remove queue entries
     * before the real persisted value is known.
     */
    val settings: Flow<LibraryFilterSettings> = sortPreferences.observeLibraryFilter()

    val state: StateFlow<FilteredLibrary> = combine(
        musicRepository.songs,
        settings,
    ) { songs, filterSettings ->
        LibraryFilter.buildLibrary(songs, filterSettings)
    }
        .flowOn(computeDispatcher)
        .stateIn(scope, SharingStarted.Eagerly, FilteredLibrary())
}
