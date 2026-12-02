package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.TimePeriodType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TimeSavedPreviousPeriodTest {
    private val anchor = LocalDate.of(2026, 12, 2)

    @Test fun day_before() = assertEquals(LocalDate.of(2026, 12, 1), TimeSavedCalculator.previousAnchor(TimePeriodType.DAY, anchor))

    @Test fun week_before() = assertEquals(LocalDate.of(2026, 11, 25), TimeSavedCalculator.previousAnchor(TimePeriodType.WEEK, anchor))

    @Test fun month_before() = assertEquals(LocalDate.of(2026, 11, 2), TimeSavedCalculator.previousAnchor(TimePeriodType.MONTH, anchor))

    @Test fun year_before() = assertEquals(LocalDate.of(2025, 12, 2), TimeSavedCalculator.previousAnchor(TimePeriodType.YEAR, anchor))
}
