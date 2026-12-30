package com.monolith.app.domain.screentime

import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeAlertRuleTest {
    private val halfPastTwo = ScreenTimeSettings(enabled = true, limitMinutes = 150)
    private fun check(total: Long, settings: ScreenTimeSettings = halfPastTwo, on: Boolean = false, done: Boolean = false, midnightIn: Long = 600 * MIN) =
        ScreenTimeAlertRule.check(settings, total, monolithOn = on, doneToday = done, untilMidnight = midnightIn)

    @Test fun `it comes ten minutes before the limit`() {
        assertEquals(ScreenTimeCheck.Wait(1L), check(140 * MIN - 1))
        assertEquals(ScreenTimeCheck.Alert(past = false), check(140 * MIN))
    }

    @Test fun `it says so when the limit has passed`() {
        assertEquals(ScreenTimeCheck.Alert(past = false), check(150 * MIN - 1))
        assertEquals(ScreenTimeCheck.Alert(past = true), check(150 * MIN))
    }

    @Test fun `it waits for the time left`() {
        assertEquals(ScreenTimeCheck.Wait(40 * MIN), check(100 * MIN))
    }

    @Test fun `never while Monolith is on`() {
        assertEquals(ScreenTimeCheck.Idle, check(145 * MIN, on = true))
        assertEquals(ScreenTimeCheck.Idle, check(400 * MIN, on = true))
    }

    @Test fun `never when switched off`() {
        assertEquals(ScreenTimeCheck.Idle, check(400 * MIN, settings = halfPastTwo.copy(enabled = false)))
    }

    @Test fun `once a day, then it looks again after midnight`() {
        assertEquals(ScreenTimeCheck.Wait(30 * MIN), check(400 * MIN, done = true, midnightIn = 30 * MIN))
    }

    @Test fun `the day turning over is looked at even in one long sitting`() {
        assertEquals(ScreenTimeCheck.Wait(5 * MIN), check(100 * MIN, midnightIn = 5 * MIN))
    }

    @Test fun `a limit today has already reached starts tomorrow`() {
        assertTrue(ScreenTimeAlertRule.startsTomorrow(halfPastTwo, 140 * MIN))
        assertTrue(ScreenTimeAlertRule.startsTomorrow(halfPastTwo, 200 * MIN))
        assertFalse(ScreenTimeAlertRule.startsTomorrow(halfPastTwo, 139 * MIN))
    }

    @Test fun `limits are half hours from one to eight`() {
        assertEquals(150, ScreenTimeSettings.snap(2.4f))
        assertEquals(180, ScreenTimeSettings.snap(2.8f))
        assertEquals(60, ScreenTimeSettings.snap(0.1f))
        assertEquals(480, ScreenTimeSettings.snap(9f))
        assertEquals(180, ScreenTimeSettings().limitMinutes)
        assertTrue(ScreenTimeSettings().enabled)
    }

    private companion object { const val MIN = 60_000L }
}
