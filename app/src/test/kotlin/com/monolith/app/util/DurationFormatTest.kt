package com.monolith.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {
    @Test fun clock_reads_hours_minutes_seconds() {
        assertEquals("1:12:40", formatClock(4_360_000L))
    }

    @Test fun clock_under_an_hour_matches_the_chronometer() {
        assertEquals("04:05", formatClock(245_000L))
        assertEquals("00:09", formatClock(9_999L))
    }

    @Test fun clock_never_goes_negative() {
        assertEquals("00:00", formatClock(-5L))
    }

    @Test fun duration_reads_minutes_then_hours() {
        assertEquals("0m", formatDuration(59_000L))
        assertEquals("42m", formatDuration(42 * 60_000L))
        assertEquals("8h 19m", formatDuration((8 * 60 + 19) * 60_000L))
    }

    @Test fun duration_past_a_day_reads_days_and_hours() {
        assertEquals("4d 5h", formatDuration(((4 * 24 + 5) * 60 + 17) * 60_000L))
        assertEquals("2d", formatDuration((2 * 24 * 60 + 31) * 60_000L))
        assertEquals("23h 59m", formatDuration((23 * 60 + 59) * 60_000L))
    }


    @Test
    fun `a limit drops the minutes on the hour`() {
        assertEquals("3h", formatLimit(180))
        assertEquals("2h 30m", formatLimit(150))
        assertEquals("2h 20m", formatLimit(140))
        assertEquals("50m", formatLimit(50))
    }
}
