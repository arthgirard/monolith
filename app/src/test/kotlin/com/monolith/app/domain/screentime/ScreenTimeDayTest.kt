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

    @Test fun `only the blocked apps count, and the total follows`() {
        val blocked = day(50, 40, 30).only(setOf("app0", "app2", "gone"))
        assertEquals(80 * 60_000L, blocked.totalMillis)
        assertEquals(listOf("app0", "app2"), blocked.apps.map { it.packageName })
        assertEquals(ScreenTimeDay(), day(50).only(emptySet()))
    }
}
