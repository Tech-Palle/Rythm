package com.techpalle.rythm

import com.techpalle.rythm.ui.player.formatSleepDuration
import com.techpalle.rythm.ui.player.formatStopsAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class SleepTimerFormatTest {

    private fun duration(minutes: Int) = formatSleepDuration(
        minutes = minutes,
        minutePattern = "%1\$d min",
        hourPattern = "%1\$d hr",
        hourMinutePattern = "%1\$dh %2\$dm",
    )

    @Test
    fun `duration follows the dial labels`() {
        assertEquals("5 min", duration(5))
        assertEquals("30 min", duration(30))
        assertEquals("59 min", duration(59))
        assertEquals("1 hr", duration(60))
        assertEquals("1h 15m", duration(75))
        assertEquals("2 hr", duration(120))
    }

    @Test
    fun `duration clamps to the 1 to 120 minute dial range`() {
        assertEquals("1 min", duration(0))
        assertEquals("2 hr", duration(121))
    }

    @Test
    fun `stops at uses the real clock plus the selected minutes`() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(2026, Calendar.DECEMBER, 14, 13, 17, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val format = SimpleDateFormat("h:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val stopsAt = formatStopsAt(
            nowMillis = calendar.timeInMillis,
            minutes = 30,
            timeFormat = format,
            pattern = "Stops at %1\$s",
        )

        assertEquals("Stops at 1:47 PM", stopsAt)
    }
}
