package com.monolith.app.ui.timesaved

/** How the period shown compares with the one before it, in whole minutes. */
sealed interface PeriodComparison {
    data class More(val deltaMillis: Long) : PeriodComparison
    data class Less(val deltaMillis: Long) : PeriodComparison
    data object Same : PeriodComparison

    /** Neither period has a minute in it: nothing worth saying. */
    data object None : PeriodComparison
}

private const val MINUTE = 60_000L

fun periodComparison(currentMillis: Long, previousMillis: Long): PeriodComparison {
    val current = currentMillis / MINUTE
    val previous = previousMillis / MINUTE
    return when {
        current == 0L && previous == 0L -> PeriodComparison.None
        current == previous -> PeriodComparison.Same
        currentMillis > previousMillis -> PeriodComparison.More(currentMillis - previousMillis)
        else -> PeriodComparison.Less(previousMillis - currentMillis)
    }
}
