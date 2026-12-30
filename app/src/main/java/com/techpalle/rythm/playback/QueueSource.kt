package com.techpalle.rythm.playback

/**
 * Where the current queue was started from. Stored with the queue in
 * [PlaybackController] and surfaced in [PlayerUiState.queueSource];
 * the UI maps it to a localized "Playing from …" label.
 */
enum class QueueSource {
    LIBRARY,
    PLAYLIST,
    ALBUM,
    ARTIST,
    GENRE,
    FAVOURITES,
    SEARCH,
    HOME,
}
