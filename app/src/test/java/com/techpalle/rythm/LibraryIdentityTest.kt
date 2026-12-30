package com.techpalle.rythm

import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.library.CallRecordingDetector
import com.techpalle.rythm.domain.library.GenreSplitter
import com.techpalle.rythm.domain.library.PlayThreshold
import com.techpalle.rythm.domain.library.StableKey
import com.techpalle.rythm.domain.library.TextSortKey
import com.techpalle.rythm.domain.library.VisibleRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryIdentityTest {

    @Test
    fun `stable key is deterministic and sensitive to identity fields`() {
        val a = StableKey.of("Music/Pop", "Song.mp3", 1024L, 120_000L)
        val b = StableKey.of(" music/pop ", "song.mp3 ", 1024L, 120_000L)
        val c = StableKey.of("Music/Pop", "Song.mp3", 1024L, 123_000L)
        val d = StableKey.of("Other", "Song.mp3", 1024L, 120_000L)
        assertEquals(a, b)
        assertTrue(a != c)
        assertTrue(a != d)
        assertEquals(64, a.length)
    }

    @Test
    fun `sort key strips leading articles and diacritics for A-Z buckets`() {
        assertEquals("beatles", TextSortKey.sortKey("The Beatles"))
        assertEquals("B", TextSortKey.letter("The Beatles"))
        assertEquals("uber", TextSortKey.sortKey("Über"))
        assertEquals("U", TextSortKey.letter("Über"))
        assertEquals("#", TextSortKey.letter("!!!"))
        // identityKey keeps leading articles (distinct identity) but normalizes case/space.
        assertEquals("the beatles", TextSortKey.identityKey("  The   Beatles  "))
    }

    @Test
    fun `genre splitter splits semicolon separated genres and trims empties`() {
        assertEquals(listOf("Rock", "Pop"), GenreSplitter.split("Rock;Pop"))
        assertEquals(listOf("rock", "pop", "R&B"), GenreSplitter.split(" rock ; pop ;  ; R&B "))
        assertTrue(GenreSplitter.split("").isEmpty())
        assertTrue(GenreSplitter.split("   ;  ; ").isEmpty())
    }

    @Test
    fun `call recording detector catches common recorder names and folders`() {
        assertTrue(CallRecordingDetector.isCallRecording("Music", "Call recording John.mp3"))
        assertTrue(CallRecordingDetector.isCallRecording("Music", "Call_2024-01-01_12-00-00.m4a"))
        assertTrue(CallRecordingDetector.isCallRecording("Music", "Call-12345.amr"))
        assertTrue(CallRecordingDetector.isCallRecording("CallRecordings", "song.m4a"))
        assertTrue(CallRecordingDetector.isCallRecording("Recordings/Call Recordings", "song.m4a"))
        assertFalse(CallRecordingDetector.isCallRecording("Music", "Call Me Maybe.mp3"))
        assertFalse(CallRecordingDetector.isCallRecording("Music", "Call on Me.mp3"))
        assertFalse(CallRecordingDetector.isCallRecording("Music", "My Recording.mp3"))
    }

    @Test
    fun `visible rule combines short clip and call recording settings`() {
        val defaults = LibraryFilterSettings()
        assertTrue(VisibleRule.isVisible(true, false, false, 60_000L, "Music", "Song.mp3", defaults))
        assertFalse(VisibleRule.isVisible(true, false, false, 10_000L, "Music", "Song.mp3", defaults))
        assertFalse(VisibleRule.isVisible(true, false, false, 60_000L, "Music", "Call_20240101.m4a", defaults))
        assertTrue(
            VisibleRule.isVisible(
                true, false, false, 60_000L, "Music", "Call_20240101.m4a",
                defaults.copy(skipCallRecordings = false),
            ),
        )
        assertTrue(
            VisibleRule.isVisible(
                true, false, false, 10_000L, "Music", "Song.mp3",
                defaults.copy(ignoreShortClipsSeconds = 0),
            ),
        )
        assertFalse(VisibleRule.isVisible(false, false, false, 60_000L, "Music", "Song.mp3", defaults))
        assertFalse(VisibleRule.isVisible(true, true, false, 60_000L, "Music", "Song.mp3", defaults))
        assertFalse(VisibleRule.isVisible(true, false, true, 60_000L, "Music", "Song.mp3", defaults))
    }

    @Test
    fun `play threshold matches spec`() {
        assertEquals(30_000L, PlayThreshold.thresholdMs(600_000L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(60_000L))
        assertEquals(15_020L, PlayThreshold.thresholdMs(30_041L))
        assertEquals(5_000L, PlayThreshold.thresholdMs(10_000L))
        assertEquals(30_000L, PlayThreshold.thresholdMs(0L))
    }
}
