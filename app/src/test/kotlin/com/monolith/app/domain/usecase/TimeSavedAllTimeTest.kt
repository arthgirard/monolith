package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.BlockSession
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeSavedAllTimeTest {
    @Test fun all_time_adds_finished_and_ongoing_sessions() {
        val finished = listOf(BlockSession(0L, 60_000L), BlockSession(100_000L, 160_000L))
        val ongoing = listOf(BlockSession(200_000L, 230_000L))
        assertEquals(150_000L, TimeSavedCalculator.allTimeMillis(finished, ongoing))
    }

    @Test fun all_time_of_nothing_is_zero() {
        assertEquals(0L, TimeSavedCalculator.allTimeMillis(emptyList()))
    }
}
