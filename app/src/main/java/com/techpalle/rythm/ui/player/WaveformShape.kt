package com.techpalle.rythm.ui.player

/**
 * Deterministic decorative waveform for the Cinema seek bar: 36 bars derived from the song id,
 * with light neighbour smoothing so the silhouette reads like audio rather than noise. Pure and
 * cheap; no audio analysis and no new data layer.
 */
object WaveformShape {
    const val BAR_COUNT = 36

    private const val MIN_BAR = 0.24f
    private const val MAX_BAR = 0.96f

    /**
     * The reference bar heights from the Stitch HTML (percent / 100), kept for tests and for the
     * future screenshot comparison. The live UI uses [forSong].
     */
    val REFERENCE: List<Float> = listOf(
        0.24f, 0.38f, 0.52f, 0.34f, 0.68f, 0.84f, 0.48f, 0.62f, 0.92f,
        0.74f, 0.44f, 0.58f, 0.80f, 0.96f, 0.66f, 0.42f, 0.72f, 0.88f,
        0.54f, 0.40f, 0.78f, 0.94f, 0.64f, 0.46f, 0.82f, 0.70f, 0.50f,
        0.86f, 0.60f, 0.36f, 0.68f, 0.76f, 0.48f, 0.56f, 0.42f, 0.30f,
    )

    fun forSong(songId: Long): List<Float> {
        var state = songId xor 0x5DEECE66DL
        val raw = FloatArray(BAR_COUNT) {
            state = state * 25214903917L + 11L
            val unit = ((state ushr 16) and 0x7FFF).toFloat() / 0x7FFF.toFloat()
            MIN_BAR + unit * (MAX_BAR - MIN_BAR)
        }
        // Light smoothing (a convex combination, so the range stays untouched).
        return List(BAR_COUNT) { index ->
            val previous = raw[(index - 1 + BAR_COUNT) % BAR_COUNT]
            val next = raw[(index + 1) % BAR_COUNT]
            raw[index] * 0.5f + previous * 0.25f + next * 0.25f
        }
    }
}
