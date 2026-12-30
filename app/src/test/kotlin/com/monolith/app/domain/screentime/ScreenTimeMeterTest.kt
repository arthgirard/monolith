package com.monolith.app.domain.screentime

import com.monolith.app.domain.screentime.UsageKind.IN_FRONT
import com.monolith.app.domain.screentime.UsageKind.LEFT
import com.monolith.app.domain.screentime.UsageKind.SCREEN_OFF
import com.monolith.app.domain.screentime.UsageKind.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeMeterTest {
    private val dayStart = 1_000 * MIN
    private fun at(minute: Int) = dayStart + minute * MIN
    private fun event(minute: Int, kind: UsageKind, pkg: String = "", screen: String = "main") =
        UsageEvent(at(minute), kind, pkg, "$pkg/$screen")

    private fun day(events: List<UsageEvent>, now: Int, ignored: Set<String> = setOf("launcher")) =
        ScreenTimeMeter.measure(events, dayStart, at(now), ignored)

    @Test fun `time in each app adds up, the most used first`() {
        val day = day(
            listOf(
                event(0, IN_FRONT, "a"), event(10, LEFT, "a"),
                event(10, IN_FRONT, "b"), event(40, LEFT, "b"),
                event(50, IN_FRONT, "a"), event(55, LEFT, "a"),
            ),
            now = 60,
        )
        assertEquals(45 * MIN, day.totalMillis)
        assertEquals(listOf(AppTime("b", 30 * MIN), AppTime("a", 15 * MIN)), day.apps)
    }

    @Test fun `the app in front now counts up to now`() {
        assertEquals(25 * MIN, day(listOf(event(5, IN_FRONT, "a")), now = 30).totalMillis)
    }

    @Test fun `an app open since before midnight counts from midnight`() {
        assertEquals(20 * MIN, day(listOf(event(-90, IN_FRONT, "a"), event(20, LEFT, "a")), now = 60).totalMillis)
    }

    @Test fun `yesterday does not count`() {
        assertEquals(0L, day(listOf(event(-90, IN_FRONT, "a"), event(-20, LEFT, "a")), now = 60).totalMillis)
    }

    @Test fun `the launcher does not count`() {
        val day = day(listOf(event(0, IN_FRONT, "launcher"), event(10, LEFT, "launcher"), event(10, IN_FRONT, "a")), now = 15)
        assertEquals(5 * MIN, day.totalMillis)
        assertEquals(listOf("a"), day.apps.map { it.packageName })
    }

    @Test fun `the screen going off ends it, even with no word from the app`() {
        assertEquals(10 * MIN, day(listOf(event(0, IN_FRONT, "a"), event(10, SCREEN_OFF)), now = 60).totalMillis)
    }

    @Test fun `moving between screens of one app leaves no gap and counts once`() {
        val day = day(
            listOf(
                event(0, IN_FRONT, "a", "list"), event(10, LEFT, "a", "list"),
                event(10, IN_FRONT, "a", "page"), event(11, STOPPED, "a", "list"),
                event(30, LEFT, "a", "page"),
            ),
            now = 60,
        )
        assertEquals(30 * MIN, day.totalMillis)
    }

    @Test fun `the old copy of a screen stopping does not end the new one`() {
        val day = day(
            listOf(event(0, IN_FRONT, "a"), event(5, LEFT, "a"), event(5, IN_FRONT, "a"), event(6, STOPPED, "a")),
            now = 20,
        )
        assertEquals(20 * MIN, day.totalMillis)
    }

    @Test fun `an app that crashed stops counting`() {
        assertEquals(5 * MIN, day(listOf(event(0, IN_FRONT, "a"), event(5, STOPPED, "a")), now = 20).totalMillis)
    }

    @Test fun `two apps side by side are one stretch of screen time`() {
        val day = day(
            listOf(event(0, IN_FRONT, "a"), event(10, IN_FRONT, "b"), event(20, LEFT, "b"), event(30, LEFT, "a")),
            now = 60,
        )
        assertEquals(30 * MIN, day.totalMillis)
        assertEquals(listOf(AppTime("a", 20 * MIN), AppTime("b", 10 * MIN)), day.apps)
    }

    @Test fun `no events, no time`() {
        assertEquals(ScreenTimeDay(), day(emptyList(), now = 60))
    }

    private companion object { const val MIN = 60_000L }
}
