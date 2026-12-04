package com.monolith.app.ui.timesaved

/** How the period shown compares with the one before it, to the minute. */
sealed interface PeriodComparison {
    data class More(val deltaMillis: Long) : PeriodComparison
    data class Less(val deltaMillis: Long) : PeriodComparison
    data object Same : PeriodComparison

    /**
     * The period before has no minute in it: nothing to compare against. "310h more than the
     * year before" for a year Monolith wasn't installed only repeats the total.
     */
    data object None : PeriodComparison
}

private const val MINUTE = 60_000L

fun periodComparison(currentMillis: Long, previousMillis: Long): PeriodComparison {
    val delta = currentMillis - previousMillis
    return when {
        previousMillis < MINUTE -> PeriodComparison.None
        // Under a minute apart reads as no change: the delta would print as "0m".
        kotlin.math.abs(delta) < MINUTE -> PeriodComparison.Same
        currentMillis > previousMillis -> PeriodComparison.More(currentMillis - previousMillis)
        else -> PeriodComparison.Less(previousMillis - currentMillis)
    }
}
