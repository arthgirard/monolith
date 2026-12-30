package com.monolith.app.domain.screentime

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSuggestionRuleTest {
    private fun day(vararg apps: Pair<String, Int>): ScreenTimeDay =
        apps.map { AppTime(it.first, it.second * MIN) }.sortedByDescending { it.millis }
            .let { list -> ScreenTimeDay(list.sumOf { it.millis }, list) }

    private val earlier = listOf(
        day("tok" to 22), day("tok" to 71, "news" to 90), day(), day("tok" to 95, "news" to 60), day("tok" to 38), day("news" to 10),
    )

    private fun check(today: ScreenTimeDay, candidates: Set<String> = setOf("tok", "news"), before: List<ScreenTimeDay> = earlier) =
        AppSuggestionRule.check(today, before, candidates, untilMidnight = 300 * MIN)

    @Test fun `an hour on a third day brings the question, with the week behind it`() {
        val suggestion = check(day("tok" to 60)) as SuggestionCheck.Suggest
        assertEquals("tok", suggestion.packageName)
        assertEquals(listOf(22, 71, 0, 95, 38, 0, 60).map { it * MIN }, suggestion.week)
        assertEquals(3, suggestion.heavyDays)
    }

    @Test fun `it waits for the rest of the hour, by the app closest to it`() {
        assertEquals(SuggestionCheck.Wait(20 * MIN), check(day("tok" to 40, "news" to 10)))
        assertEquals(SuggestionCheck.Wait(60 * MIN), check(day()))
    }

    @Test fun `two apps at once, it asks about the bigger one`() {
        assertEquals("news", (check(day("tok" to 61, "news" to 80)) as SuggestionCheck.Suggest).packageName)
    }

    @Test fun `one big day, or two, is not enough`() {
        assertEquals(SuggestionCheck.Wait(300 * MIN), check(day("tok" to 200), before = earlier.take(2)))
        assertEquals(SuggestionCheck.Wait(300 * MIN), check(day("tok" to 200), before = emptyList()))
    }

    @Test fun `an app that is blocked, needed or already asked about is left alone`() {
        assertEquals(SuggestionCheck.Wait(300 * MIN), check(day("tok" to 200, "news" to 200), candidates = setOf("other")))
        assertEquals("tok", (check(day("tok" to 60, "news" to 200), candidates = setOf("tok")) as SuggestionCheck.Suggest).packageName)
    }

    private companion object { const val MIN = 60_000L }
}
