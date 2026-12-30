package com.techpalle.rythm.playback

import android.util.Log
import androidx.media3.common.Player
import androidx.room.withTransaction
import com.techpalle.rythm.data.local.DailyStatsEntity
import com.techpalle.rythm.data.local.DatabaseHolder
import com.techpalle.rythm.data.local.PlayEndReason
import com.techpalle.rythm.data.local.PlayEventEntity
import com.techpalle.rythm.data.local.RythmDatabase
import com.techpalle.rythm.data.local.SongStatsEntity
import com.techpalle.rythm.domain.library.DayClock
import com.techpalle.rythm.domain.library.PlayThreshold
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Records listening history for the statistics database.
 *
 * Rules (see docs/DECISIONS.md):
 *  - A play is counted once listened time reaches `min(30 s, 50% duration)`,
 *    measured against wall-clock time while the player is actually playing.
 *  - Every event starts as `play_event(finalized=0, counted=0)` and is
 *    checkpointed every 5 s (event listened_ms + song_stats + daily_stats).
 *    Counting is an atomic `counted 0 -> 1` update, so crash recovery (which
 *    only finalizes leftover open events) can never double count.
 *  - Repeat-one starts a brand new event for each loop.
 *  - Crossfade: the outgoing track is closed once at deck handoff and the
 *    incoming track becomes the active event from that moment.
 *  - User next/previous before the threshold records a skip; automatic
 *    advancement records a completed play (already counted by threshold).
 *  - "Do not record history" makes every hook a no-op.
 *
 * All public methods except [recoverOpenEvents], [clearHistory] and [awaitIdle]
 * must be called on the main thread. Database writes are serialized on one IO
 * coroutine in call order, so listeners and the Home screen update live.
 */
class PlayTracker(
    private val databaseProvider: () -> RythmDatabase?,
    private val clock: () -> Long = System::currentTimeMillis,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val ops = Channel<suspend (RythmDatabase) -> Unit>(Channel.UNLIMITED)

    /** Event ids created by THIS process; crash recovery must never close them. */
    private val liveEventIds: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var recordingEnabled: Boolean = true

    private var playing: Boolean = false
    private var active: ActivePlay? = null
    private var lastRepeatHandledAt: Long = 0L
    private var repeatSongId: Long = -1L

    private class ActivePlay(
        val songId: Long,
        val durationMs: Long,
        val startedAt: Long,
        val day: Int,
        val hour: Int,
        val thresholdMs: Long,
    ) {
        @Volatile
        var eventId: Long = 0L
        var listenedMs: Long = 0L
        var persistedMs: Long = 0L
        var lastTickAt: Long = 0L
        var counted: Boolean = false
    }

    init {
        scope.launch {
            for (op in ops) {
                val db = databaseProvider() ?: continue
                runCatching { op(db) }.onFailure { Log.e(TAG, "stats write failed", it) }
            }
        }
    }

    // ---- Settings & recovery ------------------------------------------------

    /** Called with the current "Do not record history" value (`true` = record). */
    fun setRecordingEnabled(enabled: Boolean) {
        if (recordingEnabled == enabled) return
        recordingEnabled = enabled
        if (!enabled) {
            finishActive(PlayEndReason.STOPPED, clock())
        }
    }

    fun isRecordingEnabled(): Boolean = recordingEnabled

    /**
     * Finalizes play events left open by a previous process (crash / force
     * stop). Listen time and counted plays were already checkpointed, so this
     * only closes the rows and never increments play counts again.
     */
    suspend fun recoverOpenEvents() {
        enqueue { db ->
            val dao = db.statsDao()
            db.withTransaction {
                dao.openEvents().forEach { event ->
                    if (event.id in liveEventIds) return@forEach
                    dao.finalizeEvent(event.id, PlayEndReason.STOPPED, event.listenedMs)
                }
            }
        }
        awaitIdle()
    }

    /** Clears play events, daily stats and play counters. Ratings/likes stay. */
    suspend fun clearHistory() {
        finishActive(PlayEndReason.STOPPED, clock())
        enqueue { db ->
            val dao = db.statsDao()
            db.withTransaction {
                dao.clearEvents()
                dao.clearDailyStats()
                dao.resetAllStats()
            }
        }
        awaitIdle()
    }

    /** Suspends until every queued database write has been processed. */
    suspend fun awaitIdle() {
        val barrier = CompletableDeferred<Unit>()
        ops.trySend { barrier.complete(Unit) }
        barrier.await()
    }

    // ---- Player hooks (main thread) -----------------------------------------

    /** A new logical track started playing (first play, or after a transition). */
    fun onTrackStarted(songId: Long, durationMs: Long) {
        if (active != null) finishActive(PlayEndReason.REPLACED, clock())
        startActive(songId, durationMs, clock())
    }

    /**
     * Media item changed: [reason] is `Player.MEDIA_ITEM_TRANSITION_REASON_*`.
     * Same-song updates (queue edits) are ignored.
     */
    fun onMediaItemTransition(newSongId: Long?, newDurationMs: Long, reason: Int) {
        val now = clock()
        when (reason) {
            Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                onRepeatOne(newSongId, newDurationMs, now)
                return
            }
            Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> {
                // The queue was replaced or edited. If the same song remains
                // current, keep its ongoing event; otherwise close and restart.
                if (active != null && active?.songId == newSongId) return
                finishActive(PlayEndReason.REPLACED, now)
                if (newSongId != null) startActive(newSongId, newDurationMs, now)
                return
            }
        }
        if (active != null && newSongId != null && active?.songId == newSongId) return
        val endReason = when (reason) {
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> PlayEndReason.COMPLETED
            Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> PlayEndReason.SKIPPED
            else -> PlayEndReason.REPLACED
        }
        finishActive(endReason, now)
        if (newSongId != null) startActive(newSongId, newDurationMs, now)
    }

    /**
     * Repeat-one loop boundary. Both `onPositionDiscontinuity(REPEAT)` and
     * `onMediaItemTransition(REPEAT)` may report the same loop; a short dedupe
     * window keeps exactly one new event per loop.
     */
    fun onRepeatOne(songId: Long?, durationMs: Long, eventTimeMs: Long = clock()) {
        val id = songId ?: return
        if (id == repeatSongId && eventTimeMs - lastRepeatHandledAt in 0..REPEAT_DEDUPE_MS) return
        lastRepeatHandledAt = eventTimeMs
        repeatSongId = id
        finishActive(PlayEndReason.COMPLETED, eventTimeMs)
        startActive(id, durationMs, eventTimeMs)
    }

    /**
     * Crossfade finished: the standby deck became the session player. The
     * outgoing track's event is closed once (counted if it reached the
     * threshold) and the incoming track becomes the active event.
     */
    fun onCrossfadeHandoff(incomingSongId: Long?, incomingDurationMs: Long) {
        val now = clock()
        finishActive(PlayEndReason.REPLACED, now)
        if (incomingSongId != null) startActive(incomingSongId, incomingDurationMs, now)
    }

    fun onPlayingChanged(isPlaying: Boolean) {
        val now = clock()
        playing = isPlaying
        val play = active ?: return
        if (isPlaying) {
            if (play.lastTickAt <= 0L) play.lastTickAt = now
        } else {
            accrue(play, now)
            play.lastTickAt = 0L
            checkpoint(play, force = true)
        }
    }

    /** Called about once per second while the engine is alive. */
    fun tick() {
        val play = active ?: return
        if (play.lastTickAt <= 0L) return
        val now = clock()
        accrue(play, now)
        if (!play.counted && play.listenedMs >= play.thresholdMs) {
            countPlay(play, now)
        } else {
            checkpoint(play, force = false)
        }
    }

    /** Service is being torn down: close the active event without counting a skip. */
    fun onStopped() {
        finishActive(PlayEndReason.STOPPED, clock())
    }

    /** The queue reached its end (no repeat): the last track completed. */
    fun onPlaybackEnded() {
        finishActive(PlayEndReason.COMPLETED, clock())
    }

    // ---- Internal state machine --------------------------------------------

    private fun startActive(songId: Long, durationMs: Long, now: Long) {
        if (!recordingEnabled) return
        val play = ActivePlay(
            songId = songId,
            durationMs = durationMs.coerceAtLeast(0L),
            startedAt = now,
            day = DayClock.day(now),
            hour = DayClock.hour(now),
            thresholdMs = PlayThreshold.thresholdMs(durationMs),
        )
        active = play
        play.lastTickAt = if (playing) now else 0L
        enqueue { db ->
            val id = db.statsDao().insertEvent(
                PlayEventEntity(
                    songId = play.songId,
                    startedAt = play.startedAt,
                    songDurationMs = play.durationMs,
                    day = play.day,
                    hour = play.hour,
                    finalized = false,
                ),
            )
            liveEventIds += id
            play.eventId = id
        }
        Log.d(TAG, "start song=${play.songId} thresholdMs=${play.thresholdMs}")
    }

    private fun accrue(play: ActivePlay, now: Long) {
        if (play.lastTickAt <= 0L) return
        val delta = (now - play.lastTickAt).coerceAtLeast(0L)
        play.lastTickAt = now
        val cap = if (play.durationMs > 0L) play.durationMs + LISTEN_SLACK_MS else Long.MAX_VALUE
        play.listenedMs = (play.listenedMs + delta).coerceAtMost(cap)
    }

    private fun checkpoint(play: ActivePlay, force: Boolean) {
        val delta = play.listenedMs - play.persistedMs
        if (delta <= 0L) return
        if (!force && delta < CHECKPOINT_INTERVAL_MS) return
        val target = play.listenedMs
        val day = play.day
        val songId = play.songId
        play.persistedMs = target
        enqueue { db ->
            val id = play.eventId
            if (id <= 0L) return@enqueue
            val dao = db.statsDao()
            db.withTransaction {
                if (dao.updateListened(id, target) == 0) return@withTransaction
                ensureStatsRow(dao, songId)
                dao.addListened(songId, delta)
                bumpDaily(dao, day, songId, plays = 0, skips = 0, listenedMs = delta)
            }
        }
    }

    private fun countPlay(play: ActivePlay, now: Long) {
        if (play.counted) return
        play.counted = true
        val delta = (play.listenedMs - play.persistedMs).coerceAtLeast(0L)
        val target = play.listenedMs
        val day = play.day
        val songId = play.songId
        play.persistedMs = target
        enqueue { db ->
            val id = play.eventId
            if (id <= 0L) return@enqueue
            val dao = db.statsDao()
            db.withTransaction {
                val flipped = dao.markCounted(id, target)
                if (flipped == 1) {
                    ensureStatsRow(dao, songId)
                    if (delta > 0L) dao.addListened(songId, delta)
                    dao.recordCountedPlay(songId, now)
                    bumpDaily(dao, day, songId, plays = 1, skips = 0, listenedMs = delta)
                }
            }
        }
        Log.d(TAG, "counted song=$songId at=${play.listenedMs}ms")
    }

    private fun finishActive(reason: String, now: Long) {
        val play = active ?: return
        active = null
        accrue(play, now)
        play.lastTickAt = 0L
        if (!play.counted && play.listenedMs >= play.thresholdMs) {
            countPlay(play, now)
        }
        val wasCounted = play.counted
        val delta = (play.listenedMs - play.persistedMs).coerceAtLeast(0L)
        val target = play.listenedMs
        val day = play.day
        val songId = play.songId
        play.persistedMs = target
        enqueue { db ->
            val id = play.eventId
            if (id <= 0L) return@enqueue
            val dao = db.statsDao()
            db.withTransaction {
                val finalized = dao.finalizeEvent(id, reason, target)
                liveEventIds -= id
                if (finalized == 0) return@withTransaction
                if (delta > 0L) {
                    ensureStatsRow(dao, songId)
                    dao.addListened(songId, delta)
                    bumpDaily(dao, day, songId, plays = 0, skips = 0, listenedMs = delta)
                }
                if (!wasCounted && reason == PlayEndReason.SKIPPED) {
                    ensureStatsRow(dao, songId)
                    dao.recordSkip(songId, now)
                    bumpDaily(dao, day, songId, plays = 0, skips = 1, listenedMs = 0L)
                }
            }
        }
        Log.d(TAG, "finish song=${play.songId} reason=$reason listened=${play.listenedMs} counted=$wasCounted")
    }

    private suspend fun ensureStatsRow(dao: com.techpalle.rythm.data.local.StatsDao, songId: Long) {
        if (dao.statsFor(songId) == null) {
            dao.insertSongStats(listOf(SongStatsEntity(songId = songId)))
        }
    }

    private suspend fun bumpDaily(
        dao: com.techpalle.rythm.data.local.StatsDao,
        day: Int,
        songId: Long,
        plays: Int,
        skips: Int,
        listenedMs: Long,
    ) {
        val updated = dao.bumpDaily(day, songId, plays, skips, listenedMs)
        if (updated == 0) {
            val inserted = runCatching {
                dao.insertDaily(
                    DailyStatsEntity(
                        day = day,
                        songId = songId,
                        plays = plays,
                        skips = skips,
                        listenedMs = listenedMs,
                    ),
                )
            }
            if (inserted.isSuccess) {
                // A concurrent insert (should not happen: single writer) would
                // leave the row without this increment, so bump once more.
                if (dao.bumpDaily(day, songId, 0, 0, 0) == 0) return
            } else {
                // Row exists after all: apply the increment.
                dao.bumpDaily(day, songId, plays, skips, listenedMs)
            }
        }
    }

    private fun enqueue(op: suspend (RythmDatabase) -> Unit) {
        ops.trySend(op)
    }

    companion object {
        private const val TAG = "RythmPlayTracker"
        const val CHECKPOINT_INTERVAL_MS = 5_000L
        private const val LISTEN_SLACK_MS = 5_000L
        private const val REPEAT_DEDUPE_MS = 900L
    }
}
