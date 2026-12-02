package com.monolith.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {
    @Test fun clock_reads_hours_minutes_seconds() {
        assertEquals("1:12:40", formatClock(4_360_000L))
    }

    @Test fun clock_under_an_hour_drops_the_hours() {
        assertEquals("4:05", formatClock(245_000L))
        assertEquals("0:09", formatClock(9_999L))
    }

    @Test fun clock_never_goes_negative() {
        assertEquals("0:00", formatClock(-5L))
    }
}
