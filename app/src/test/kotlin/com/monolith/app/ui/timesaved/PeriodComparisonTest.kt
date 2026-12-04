package com.monolith.app.ui.timesaved

import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodComparisonTest {
    @Test fun more_than_before() = assertEquals(PeriodComparison.More(2_400_000), periodComparison(8_820_000, 6_420_000))

    @Test fun less_than_before() = assertEquals(PeriodComparison.Less(900_000), periodComparison(60_000, 960_000))

    @Test fun same_minutes_is_same() = assertEquals(PeriodComparison.Same, periodComparison(600_000, 630_000))

    @Test fun nothing_on_either_side_says_nothing() = assertEquals(PeriodComparison.None, periodComparison(0, 30_000))

    // Nothing before to compare with: the line would only repeat the total.
    @Test fun an_empty_period_before_says_nothing() = assertEquals(PeriodComparison.None, periodComparison(18_000_000, 0))

    // Different minute on the clock, but under a minute apart: "0m more" would say nothing.
    @Test fun under_a_minute_apart_is_same() {
        assertEquals(PeriodComparison.Same, periodComparison(660_000, 659_000))
        assertEquals(PeriodComparison.Same, periodComparison(585_000, 630_000))
    }
}
