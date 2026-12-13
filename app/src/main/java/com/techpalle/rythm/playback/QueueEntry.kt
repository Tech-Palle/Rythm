package com.techpalle.rythm.playback

/**
 * One queue entry as shown in Up Next. [uid] is unique per entry (the same
 * song can be queued twice) and travels in the MediaItem's metadata extras;
 * [songId] is the MediaStore id used for artwork/details lookups.
 */
data class QueueEntry(
    val uid: String,
    val songId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUri: String?,
)
