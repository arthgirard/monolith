package com.monolith.app.widget

import com.monolith.app.domain.model.BlockSession
import com.monolith.app.domain.model.TimePeriodType
import com.monolith.app.domain.usecase.TimeSavedCalculator
import java.time.LocalDate

/**
 * The week the widget's bars stand for: the past seven days, today last, so today's bar always
 * stands in the same place. Each day goes through [TimeSavedCalculator], the same sum Home and
 * Progress use, so the bars can't disagree with either.
 */
object WidgetWeek {

    const val DAYS = 7

    /** Time held on each of the seven days ending [today], oldest first. */
    fun dailyTotals(today: LocalDate, sessions: List<BlockSession>, ongoing: List<BlockSession>): List<Long> =
        (DAYS - 1 downTo 0).map { back ->
            TimeSavedCalculator.bucketsFor(TimePeriodType.DAY, today.minusDays(back.toLong()), sessions, ongoing)
                .sumOf { it.durationMillis }
        }

    /** Each day's height as a share of the biggest day; all zero when nothing was held. */
    fun fractions(totals: List<Long>): List<Float> {
        val max = totals.maxOrNull() ?: 0L
        if (max <= 0L) return totals.map { 0f }
        return totals.map { it.toFloat() / max }
    }
}
