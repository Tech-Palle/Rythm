package com.techpalle.rythm.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqualizerSettingsCodec
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.PlaybackSettings
import com.techpalle.rythm.domain.PlaybackSnapshot
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputProfileSettingsCodec
import com.techpalle.rythm.domain.SoundIntelligenceCodec
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.ui.library.LibrarySort
import com.techpalle.rythm.ui.library.LibraryTab
import com.techpalle.rythm.ui.library.LibraryViewMode
import com.techpalle.rythm.ui.library.SortChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.sortDataStore: DataStore<Preferences> by preferencesDataStore(name = "sort_prefs")

/**
 * Persists each Library tab's sort choice (key + direction) in Preferences
 * DataStore. Unknown or missing values fall back to [SortChoice.defaultFor].
 */
class SortPreferences(context: Context) {
    private val dataStore = context.applicationContext.sortDataStore
    /** Small synchronous mirror for values needed on the very first frame. */
    private val fastPrefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(FAST_PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Snapshot writes come from player callbacks on the main thread (including
     * onTaskRemoved/release). DataStore edits run the transform on the caller's
     * dispatcher, so a blocking wait on main would deadlock. A single IO worker
     * serializes and coalesces writes instead, always keeping the newest state.
     */
    private val snapshotWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val snapshotWrites = Channel<PlaybackSnapshot>(Channel.UNLIMITED)
    private val equalizerWrites = Channel<SoundIntelligenceSettings>(Channel.UNLIMITED)
    private val outputWrites = Channel<OutputProfileSettings>(Channel.UNLIMITED)

    init {
        snapshotWriteScope.launch {
            for (snapshot in snapshotWrites) {
                var latest = snapshot
                while (true) {
                    latest = snapshotWrites.tryReceive().getOrNull() ?: break
                }
                runCatching { savePlaybackSnapshot(latest) }
            }
        }
        snapshotWriteScope.launch {
            for (settings in equalizerWrites) {
                var latest = settings
                while (true) {
                    latest = equalizerWrites.tryReceive().getOrNull() ?: break
                }
                runCatching { saveSoundIntelligenceSettings(latest) }
            }
        }
        snapshotWriteScope.launch {
            for (settings in outputWrites) {
                var latest = settings
                while (true) {
                    latest = outputWrites.tryReceive().getOrNull() ?: break
                }
                runCatching { saveOutputProfileSettings(latest) }
            }
        }
    }

    fun observe(): Flow<Map<LibraryTab, SortChoice>> = dataStore.data.map { prefs ->
        LibraryTab.entries.associateWith { tab ->
            val key = prefs[keyKey(tab)] ?: SortChoice.defaultFor(tab).key
            val ascending = prefs[ascendingKey(tab)] ?: true
            SortChoice(key = key, ascending = ascending)
        }
    }

    suspend fun save(tab: LibraryTab, choice: SortChoice) {
        dataStore.edit { prefs ->
            prefs[keyKey(tab)] = choice.key
            prefs[ascendingKey(tab)] = choice.ascending
        }
    }

    fun observePlaylists(): Flow<SortChoice> = dataStore.data.map { prefs ->
        SortChoice(
            key = prefs[PLAYLIST_KEY] ?: LibrarySort.KEY_NAME,
            ascending = prefs[PLAYLIST_ASC] ?: true,
        )
    }

    suspend fun savePlaylist(choice: SortChoice) {
        dataStore.edit { prefs ->
            prefs[PLAYLIST_KEY] = choice.key
            prefs[PLAYLIST_ASC] = choice.ascending
        }
    }

    /** Song sort for one playlist, independent of the playlist-list sort and view mode. */
    fun observePlaylistSongs(playlistId: Long): Flow<SortChoice> = dataStore.data.map { prefs ->
        SortChoice(
            key = prefs[playlistSongKeyKey(playlistId)] ?: "custom_order",
            ascending = prefs[playlistSongAscKey(playlistId)] ?: true,
        )
    }

    suspend fun savePlaylistSongs(playlistId: Long, choice: SortChoice) {
        dataStore.edit { prefs ->
            prefs[playlistSongKeyKey(playlistId)] = choice.key
            prefs[playlistSongAscKey(playlistId)] = choice.ascending
        }
    }

    fun observePlaylistViewMode(): Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[PLAYLIST_GRID_VIEW] ?: false
    }

    suspend fun savePlaylistViewMode(gridView: Boolean) {
        dataStore.edit { prefs -> prefs[PLAYLIST_GRID_VIEW] = gridView }
    }

    fun observeFavourites(): Flow<SortChoice> = dataStore.data.map { prefs ->
        SortChoice(
            key = prefs[FAVOURITES_KEY] ?: LibrarySort.KEY_DATE_ADDED,
            ascending = prefs[FAVOURITES_ASC] ?: false,
        )
    }

    suspend fun saveFavourites(choice: SortChoice) {
        dataStore.edit { prefs ->
            prefs[FAVOURITES_KEY] = choice.key
            prefs[FAVOURITES_ASC] = choice.ascending
        }
    }

    fun observeAlbumView(): Flow<LibraryViewMode> = dataStore.data.map { prefs ->
        runCatching {
            LibraryViewMode.valueOf(prefs[ALBUM_VIEW_KEY] ?: LibraryViewMode.GRID.name)
        }.getOrDefault(LibraryViewMode.GRID)
    }

    suspend fun saveAlbumView(mode: LibraryViewMode) {
        dataStore.edit { prefs -> prefs[ALBUM_VIEW_KEY] = mode.name }
    }

    fun observeRepeatMode(): Flow<RepeatMode> = dataStore.data.map { prefs ->
        runCatching { RepeatMode.valueOf(prefs[REPEAT_KEY] ?: RepeatMode.OFF.name) }
            .getOrDefault(RepeatMode.OFF)
    }

    suspend fun saveRepeatMode(mode: RepeatMode) {
        dataStore.edit { prefs -> prefs[REPEAT_KEY] = mode.name }
    }

    /** Selected Now Playing skin name (PlayerSkin enum name). Default is AURA. */
    fun observePlayerSkin(): Flow<String> = dataStore.data.map { prefs ->
        prefs[PLAYER_SKIN_KEY] ?: "AURA"
    }

    suspend fun savePlayerSkin(name: String) {
        dataStore.edit { prefs -> prefs[PLAYER_SKIN_KEY] = name }
    }

    /** Settings > Appearance app color (AppColorPalette id). Default is coral. */
    fun observeAppColor(): Flow<String> = dataStore.data.map { prefs ->
        prefs[APP_COLOR_KEY] ?: "coral"
    }

    /**
     * Last persisted app color for the very first frame, or null before the
     * mirror has ever been populated (fresh install or upgrade from a build
     * that only stored it in DataStore).
     */
    fun appColorSnapshot(): String? = fastPrefs.getString(APP_COLOR_PREF, null)

    /** Updates the synchronous startup mirror; no-op when already current. */
    fun cacheAppColor(id: String) {
        if (fastPrefs.getString(APP_COLOR_PREF, null) == id) return
        fastPrefs.edit().putString(APP_COLOR_PREF, id).apply()
    }

    suspend fun saveAppColor(id: String) {
        dataStore.edit { prefs -> prefs[APP_COLOR_KEY] = id }
        cacheAppColor(id)
    }

    /** Settings > Library & Scanning short-clips threshold, shared by every screen. */
    fun observeLibraryFilter(): Flow<LibraryFilterSettings> = dataStore.data.map { prefs ->
        LibraryFilterSettings(
            ignoreShortClipsSeconds = prefs[IGNORE_SHORT_CLIPS_SECONDS]
                ?: LibraryFilterSettings.DEFAULT_IGNORE_SHORT_CLIPS_SECONDS,
            skipCallRecordings = prefs[SKIP_CALL_RECORDINGS]
                ?: LibraryFilterSettings.DEFAULT_SKIP_CALL_RECORDINGS,
        ).normalized()
    }

    suspend fun saveIgnoreShortClipsSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[IGNORE_SHORT_CLIPS_SECONDS] = LibraryFilterSettings.normalizeSeconds(seconds)
        }
    }

    suspend fun saveSkipCallRecordings(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[SKIP_CALL_RECORDINGS] = enabled }
    }

    /** Privacy: when true the player writes no play events or statistics. */
    fun observeDoNotRecordHistory(): Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[DO_NOT_RECORD_HISTORY] ?: false
    }

    suspend fun saveDoNotRecordHistory(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[DO_NOT_RECORD_HISTORY] = enabled }
    }

    /** Settings > Playback, observed directly by PlaybackService. */
    fun observePlaybackSettings(): Flow<PlaybackSettings> = dataStore.data.map { prefs ->
        PlaybackSettings(
            gapless = prefs[GAPLESS] ?: PlaybackSettings.DEFAULT_GAPLESS,
            crossfadeSeconds = prefs[CROSSFADE_HALF_SECONDS]?.let { it / 2f }
                ?: PlaybackSettings.DEFAULT_CROSSFADE_SECONDS,
            resumeOnHeadsetConnect = prefs[RESUME_ON_HEADSET_CONNECT] ?: false,
            resumeOnAppOpen = prefs[RESUME_ON_APP_OPEN] ?: false,
            allowSystemSoundEffects = prefs[ALLOW_SYSTEM_SOUND_EFFECTS]
                ?: PlaybackSettings.DEFAULT_ALLOW_SYSTEM_SOUND_EFFECTS,
        ).normalized()
    }

    suspend fun saveGapless(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[GAPLESS] = enabled }
    }

    suspend fun saveCrossfadeSeconds(seconds: Float) {
        val normalized = PlaybackSettings.normalizeCrossfadeSeconds(seconds)
        dataStore.edit { prefs ->
            prefs[CROSSFADE_HALF_SECONDS] = (normalized * 2f).toInt()
        }
    }

    suspend fun saveResumeOnHeadsetConnect(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[RESUME_ON_HEADSET_CONNECT] = enabled }
    }

    suspend fun saveResumeOnAppOpen(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[RESUME_ON_APP_OPEN] = enabled }
    }

    suspend fun saveAllowSystemSoundEffects(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[ALLOW_SYSTEM_SOUND_EFFECTS] = enabled }
    }

    /**
     * Full versioned sound-intelligence state. A missing v2 key is migrated
     * from the legacy v1 `equalizer_settings` key; corrupt data falls back to
     * safe defaults without crashing.
     */
    fun observeSoundIntelligenceSettings(): Flow<SoundIntelligenceSettings> =
        dataStore.data.map { prefs ->
            val raw = prefs[SOUND_INTELLIGENCE_SETTINGS] ?: prefs[EQUALIZER_SETTINGS]
            SoundIntelligenceCodec.decode(raw)
        }

    /** Graphic-mode view of the persisted state (legacy compatibility). */
    fun observeEqualizerSettings(): Flow<EqualizerSettings> =
        observeSoundIntelligenceSettings().map { it.graphic }

    suspend fun saveSoundIntelligenceSettings(settings: SoundIntelligenceSettings) {
        val encoded = SoundIntelligenceCodec.encode(settings)
        dataStore.edit { prefs -> prefs[SOUND_INTELLIGENCE_SETTINGS] = encoded }
    }

    suspend fun saveEqualizerSettings(settings: EqualizerSettings) {
        saveSoundIntelligenceSettings(SoundIntelligenceSettings(graphic = settings))
    }

    /**
     * Fire-and-forget sound-intelligence save. Ordered and coalesced on one IO
     * writer so rapid slider drags always end on the newest value.
     */
    fun enqueueSoundIntelligenceSettings(settings: SoundIntelligenceSettings) {
        equalizerWrites.trySend(settings.normalized())
    }

    /** Legacy-compatible enqueue that preserves the current parametric state. */
    fun enqueueEqualizerSettings(settings: EqualizerSettings) {
        enqueueSoundIntelligenceSettings(SoundIntelligenceSettings(graphic = settings))
    }

    fun observeOutputProfileSettings(): Flow<OutputProfileSettings> =
        dataStore.data.map { prefs ->
            OutputProfileSettingsCodec.decode(prefs[OUTPUT_PROFILE_SETTINGS])
        }

    suspend fun saveOutputProfileSettings(settings: OutputProfileSettings) {
        val encoded = OutputProfileSettingsCodec.encode(settings)
        dataStore.edit { prefs -> prefs[OUTPUT_PROFILE_SETTINGS] = encoded }
    }

    /** Fire-and-forget output profile save, coalesced on the IO writer. */
    fun enqueueOutputProfileSettings(settings: OutputProfileSettings) {
        outputWrites.trySend(settings.normalized())
    }

    /** Last known queue/current track/position for Resume on app open. */
    fun observePlaybackSnapshot(): Flow<PlaybackSnapshot> = dataStore.data.map { prefs ->
        prefs[PLAYBACK_SNAPSHOT]?.let { raw ->
            runCatching { json.decodeFromString<PlaybackSnapshot>(raw) }.getOrNull()
        } ?: PlaybackSnapshot()
    }

    suspend fun savePlaybackSnapshot(snapshot: PlaybackSnapshot) {
        val encoded = json.encodeToString(PlaybackSnapshot.serializer(), snapshot)
        dataStore.edit { prefs -> prefs[PLAYBACK_SNAPSHOT] = encoded }
    }

    /**
     * Fire-and-forget snapshot save. Ordering matches call order and rapid
     * bursts are coalesced so the newest snapshot wins without blocking.
     */
    fun enqueuePlaybackSnapshot(snapshot: PlaybackSnapshot) {
        snapshotWrites.trySend(snapshot)
    }

    private fun keyKey(tab: LibraryTab) = stringPreferencesKey("sort_${tab.name.lowercase()}_key")

    private fun ascendingKey(tab: LibraryTab) = booleanPreferencesKey("sort_${tab.name.lowercase()}_asc")

    private fun playlistSongKeyKey(id: Long) = stringPreferencesKey("sort_playlist_${id}_songs_key")

    private fun playlistSongAscKey(id: Long) = booleanPreferencesKey("sort_playlist_${id}_songs_asc")

    private companion object {
        const val FAST_PREFS_NAME = "rythm_fast_prefs"
        const val APP_COLOR_PREF = "app_color"
        val PLAYLIST_KEY = stringPreferencesKey("sort_playlists_key")
        val PLAYLIST_ASC = booleanPreferencesKey("sort_playlists_asc")
        val PLAYLIST_GRID_VIEW = booleanPreferencesKey("playlist_grid_view")
        val FAVOURITES_KEY = stringPreferencesKey("sort_favourites_key")
        val FAVOURITES_ASC = booleanPreferencesKey("sort_favourites_asc")
        val ALBUM_VIEW_KEY = stringPreferencesKey("library_albums_view")
        val REPEAT_KEY = stringPreferencesKey("repeat_mode")
        val PLAYER_SKIN_KEY = stringPreferencesKey("player_skin")
        val IGNORE_SHORT_CLIPS_SECONDS = intPreferencesKey("ignore_short_clips_seconds")
        val SKIP_CALL_RECORDINGS = booleanPreferencesKey("skip_call_recordings")
        val DO_NOT_RECORD_HISTORY = booleanPreferencesKey("do_not_record_history")
        val GAPLESS = booleanPreferencesKey("playback_gapless")
        val CROSSFADE_HALF_SECONDS = intPreferencesKey("playback_crossfade_half_seconds")
        val RESUME_ON_HEADSET_CONNECT = booleanPreferencesKey("playback_resume_headset_connect")
        val RESUME_ON_APP_OPEN = booleanPreferencesKey("playback_resume_app_open")
        val ALLOW_SYSTEM_SOUND_EFFECTS = booleanPreferencesKey("playback_allow_system_sound_effects")
        val PLAYBACK_SNAPSHOT = stringPreferencesKey("playback_snapshot")
        val APP_COLOR_KEY = stringPreferencesKey("app_color")
        val EQUALIZER_SETTINGS = stringPreferencesKey("equalizer_settings")
        val SOUND_INTELLIGENCE_SETTINGS = stringPreferencesKey("sound_intelligence_settings_v2")
        val OUTPUT_PROFILE_SETTINGS = stringPreferencesKey("output_profile_settings_v1")
    }
}
