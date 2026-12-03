package com.monolith.app.widget

import com.monolith.app.domain.model.BlockSession
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetWeekTest {

    private val today = LocalDate.of(2026, 12, 3)
    private val hour = 3_600_000L

    private fun at(day: LocalDate, h: Int): Long =
        LocalDateTime.of(day, java.time.LocalTime.of(h, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `a session today lands in the last day`() {
        val totals = WidgetWeek.dailyTotals(today, listOf(BlockSession(at(today, 10), at(today, 12))), emptyList())
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 0L, 2 * hour), totals)
    }

    @Test
    fun `a session across midnight is split between its two days`() {
        val start = at(today.minusDays(2), 23)
        val end = at(today.minusDays(1), 1)
        val totals = WidgetWeek.dailyTotals(today, listOf(BlockSession(start, end)), emptyList())
        assertEquals(hour, totals[4])
        assertEquals(hour, totals[5])
    }

    @Test
    fun `a session older than seven days is left out`() {
        val day = today.minusDays(8)
        val totals = WidgetWeek.dailyTotals(today, listOf(BlockSession(at(day, 9), at(day, 11))), emptyList())
        assertEquals(List(7) { 0L }, totals)
    }

    @Test
    fun `the running session counts toward today`() {
        val totals = WidgetWeek.dailyTotals(today, emptyList(), listOf(BlockSession(at(today, 8), at(today, 9))))
        assertEquals(hour, totals[6])
    }

    @Test
    fun `an empty week has no bars`() {
        assertEquals(List(7) { 0f }, WidgetWeek.fractions(List(7) { 0L }))
    }

    @Test
    fun `the biggest day fills its bar and the rest are shares of it`() {
        assertEquals(listOf(0.25f, 0.5f, 1f), WidgetWeek.fractions(listOf(1L, 2L, 4L)))
    }
}
