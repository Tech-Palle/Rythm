package com.techpalle.rythm.domain

import kotlinx.serialization.Serializable

/** Persisted queue/current track/position for "Resume on app open". */
@Serializable
data class PlaybackSnapshot(
    val queueIds: List<Long> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val repeatModeName: String = RepeatMode.OFF.name,
    val updatedAtMs: Long = 0L,
) {
    fun repeatMode(): RepeatMode =
        runCatching { RepeatMode.valueOf(repeatModeName) }.getOrDefault(RepeatMode.OFF)

    fun isResumable(): Boolean =
        queueIds.isNotEmpty() && currentIndex in queueIds.indices && positionMs >= 0L
}
