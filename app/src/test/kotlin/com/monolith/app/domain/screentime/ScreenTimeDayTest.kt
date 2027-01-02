package com.monolith.app.domain.screentime

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeDayTest {
    private fun day(vararg minutes: Int): ScreenTimeDay {
        val apps = minutes.mapIndexed { i, m -> AppTime("app$i", m * 60_000L) }
        return ScreenTimeDay(apps.sumOf { it.millis }, apps)
    }

    private fun top(day: ScreenTimeDay) = day.topApps().map { it.packageName }

    @Test fun `three at most`() = assertEquals(listOf("app0", "app1", "app2"), top(day(50, 40, 30, 20)))

    @Test fun `apps under five minutes are left out`() = assertEquals(listOf("app0", "app1"), top(day(50, 5, 4)))

    @Test fun `none is fine`() = assertEquals(emptyList<String>(), top(day(4, 1)))

    private fun parts(day: ScreenTimeDay) = day.breakdown().let { b -> b.top.map { it.packageName } to b.othersMillis / 60_000L }

    @Test fun `three apps are named and the others share the rest`() {
        assertEquals(listOf("app0", "app1", "app2") to 18L, parts(day(38, 26, 14, 9, 6, 3)))
    }

    @Test fun `a light day still names three`() {
        assertEquals(listOf("app0", "app1", "app2") to 4L, parts(day(38, 4, 3, 2, 2)))
    }

    @Test fun `three apps or fewer leave no others`() {
        assertEquals(listOf("app0", "app1", "app2") to 0L, parts(day(38, 4, 1)))
        assertEquals(emptyList<String>() to 0L, parts(day()))
    }

    @Test fun `apps under a minute go with the others, once those make a minute`() {
        fun seconds(vararg s: Int) = s.mapIndexed { i, n -> AppTime("app$i", n * 1_000L) }.let { ScreenTimeDay(it.sumOf { app -> app.millis }, it) }
        assertEquals(DayBreakdown(listOf(AppTime("app0", 600_000L)), 0L), seconds(600, 50).breakdown())
        assertEquals(DayBreakdown(listOf(AppTime("app0", 600_000L)), 90_000L), seconds(600, 50, 40).breakdown())
    }

    @Test fun `only the blocked apps count, and the total follows`() {
        val blocked = day(50, 40, 30).only(setOf("app0", "app2", "gone"))
        assertEquals(80 * 60_000L, blocked.totalMillis)
        assertEquals(listOf("app0", "app2"), blocked.apps.map { it.packageName })
        assertEquals(ScreenTimeDay(), day(50).only(emptySet()))
    }
}
