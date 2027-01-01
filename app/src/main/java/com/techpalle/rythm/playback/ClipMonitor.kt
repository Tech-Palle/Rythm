package com.techpalle.rythm.playback

/**
 * Lightweight hot-signal detector for the Equalizer screen's warning banner.
 * The audio thread sets a timestamp when the post-EQ signal exceeds full scale
 * BEFORE the look-ahead limiter (pre-limiter); the UI polls [isClipping] and
 * the flag holds briefly so short overs stay visible. The banner says "Hot
 * signal — limiter active" because the limiter protects the output and this is
 * not a claim of output clipping. Pure JVM so the hold time is unit-testable.
 */
object ClipMonitor {
    const val HOLD_MS = 1500L
    private const val MIN_NOTE_INTERVAL_NANOS = 20_000_000L

    @Volatile
    private var lastClipNanos: Long = Long.MIN_VALUE

    /** Thread-safe; throttled to one timestamp write per 20 ms during long overs. */
    fun noteClip(nowNanos: Long = System.nanoTime()) {
        val last = lastClipNanos
        val delta = nowNanos - last
        if (last == Long.MIN_VALUE || delta < 0 || delta > MIN_NOTE_INTERVAL_NANOS) {
            lastClipNanos = nowNanos
        }
    }

    fun isClipping(nowNanos: Long = System.nanoTime(), holdMs: Long = HOLD_MS): Boolean {
        val last = lastClipNanos
        if (last == Long.MIN_VALUE) return false
        val elapsed = nowNanos - last
        return elapsed >= 0 && elapsed < holdMs * 1_000_000L
    }

    fun reset() {
        lastClipNanos = Long.MIN_VALUE
    }
}
