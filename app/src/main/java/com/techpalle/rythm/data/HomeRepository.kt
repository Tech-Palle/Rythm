package com.techpalle.rythm.data

import com.techpalle.rythm.data.local.DatabaseHolder
import com.techpalle.rythm.data.local.DatabaseState
import com.techpalle.rythm.domain.HomeData
import com.techpalle.rythm.domain.HomeLogic
import com.techpalle.rythm.domain.SongPlayStats
import com.techpalle.rythm.domain.repository.FavouriteRepository
import com.techpalle.rythm.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Live For You home data. All inputs are Flows observed off the main thread:
 * visible songs (Room mirror, already visibility-filtered), song statistics
 * (`song_stats` table, updated by [com.techpalle.rythm.playback.PlayTracker])
 * and resolved favourites. The list rules are pure functions in [HomeLogic].
 */
class HomeRepository(
    databaseHolder: DatabaseHolder,
    musicRepository: MusicRepository,
    favouriteRepository: FavouriteRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val scope = CoroutineScope(SupervisorJob() + computeDispatcher)

    private val stats = databaseHolder.state
        .filterIsInstance<DatabaseState.Ready>()
        .flatMapLatest { state -> state.database.statsDao().observeAllStats() }
        .map { rows ->
            rows.associate { row ->
                row.songId to SongPlayStats(
                    playCount = row.playCount,
                    skipCount = row.skipCount,
                    lastPlayedAt = row.lastPlayedAt,
                    lastSkippedAt = row.lastSkippedAt,
                    totalListenedMs = row.totalListenedMs,
                )
            }
        }
        .onStart { emit(emptyMap()) }

    val state: StateFlow<HomeData> = combine(
        stats,
        musicRepository.songs,
        favouriteRepository.favouriteSongs,
    ) { statsMap, songs, favourites ->
        HomeLogic.build(
            songs = songs,
            stats = statsMap,
            favouriteSongs = favourites,
            nowMs = clock(),
        )
    }
        .flowOn(computeDispatcher)
        .stateIn(scope, SharingStarted.Eagerly, HomeData())
}
