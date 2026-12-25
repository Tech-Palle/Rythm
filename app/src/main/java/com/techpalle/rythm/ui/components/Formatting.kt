package com.techpalle.rythm.ui.components

import java.util.Locale

/** mm:ss or h:mm:ss — pure function, safe in tests and composables. */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:" + minutes.toString().padStart(2, '0') + ":" + seconds.toString().padStart(2, '0')
    } else {
        "$minutes:" + seconds.toString().padStart(2, '0')
    }
}

/**
 * Human-readable total for count summaries: "28 min", "1 hr", "1 hr 28 min".
 * Unit patterns come from strings.xml; pure function, safe in tests and composables.
 */
fun formatTotalDuration(
    durationMs: Long,
    hoursMinutesPattern: String,
    hoursPattern: String,
    minutesPattern: String,
): String {
    val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 ->
            String.format(Locale.getDefault(), hoursMinutesPattern, hours, minutes)
        hours > 0 -> String.format(Locale.getDefault(), hoursPattern, hours)
        else -> String.format(Locale.getDefault(), minutesPattern, minutes)
    }
}
