package com.monolith.app.domain.screentime

/** What to do about suggesting an app to block at this moment. */
sealed interface SuggestionCheck {
    /** Ask about [packageName]; [week] is its time on each of the last seven days, today last. */
    data class Suggest(val packageName: String, val week: List<Long>) : SuggestionCheck {
        val heavyDays: Int get() = week.count { it >= AppSuggestionRule.HEAVY_DAY_MILLIS }
    }

    /** Nothing can be due before this long from now. */
    data class Wait(val millis: Long) : SuggestionCheck
}

/** An app is worth asking about once it has taken an hour on three days of a week, today among them. */
object AppSuggestionRule {
    const val HEAVY_DAY_MILLIS = 60 * 60_000L
    const val HEAVY_DAYS = 3

    /** Days looked back on besides today. */
    const val EARLIER_DAYS = 6

    /** Days from one suggestion to the next, whichever app it is about. */
    const val DAYS_BETWEEN = 7

    /**
     * [earlier] are the days before [today], oldest first. [candidates] are the apps it makes sense
     * to ask about: not blocked, never asked about, not one the phone is needed for.
     */
    fun check(today: ScreenTimeDay, earlier: List<ScreenTimeDay>, candidates: Set<String>, untilMidnight: Long): SuggestionCheck {
        val close = candidates.filter { app -> earlier.count { it.millisOf(app) >= HEAVY_DAY_MILLIS } >= HEAVY_DAYS - 1 }
        val top = close.maxByOrNull { today.millisOf(it) } ?: return SuggestionCheck.Wait(untilMidnight)
        val left = HEAVY_DAY_MILLIS - today.millisOf(top)
        if (left > 0) return SuggestionCheck.Wait(minOf(left, untilMidnight))
        return SuggestionCheck.Suggest(top, earlier.map { it.millisOf(top) } + today.millisOf(top))
    }
}
