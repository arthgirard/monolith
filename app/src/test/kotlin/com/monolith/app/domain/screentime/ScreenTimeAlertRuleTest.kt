package com.monolith.app.domain.screentime

import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeAlertRuleTest {
    private val halfPastTwo = ScreenTimeSettings(enabled = true, limitMinutes = 150)
    private val everyHalfHour = halfPastTwo.copy(remindAgain = RemindAgain.HALF_HOUR)

    private fun check(total: Long, settings: ScreenTimeSettings = halfPastTwo, on: Boolean = false, last: Long? = null, midnightIn: Long = 600 * MIN) =
        ScreenTimeAlertRule.check(settings, total, monolithOn = on, last = last, untilMidnight = midnightIn)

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
        assertEquals(ScreenTimeCheck.Idle, check(400 * MIN, settings = everyHalfHour, on = true, last = 140 * MIN))
    }

    @Test fun `never when switched off`() {
        assertEquals(ScreenTimeCheck.Idle, check(400 * MIN, settings = halfPastTwo.copy(enabled = false)))
    }

    @Test fun `once a day, then it looks again after midnight`() {
        assertEquals(ScreenTimeCheck.Wait(30 * MIN), check(400 * MIN, last = 140 * MIN, midnightIn = 30 * MIN))
    }

    @Test fun `asked to, it comes back past the limit, half an hour of use at a time`() {
        assertEquals(ScreenTimeCheck.Wait(30 * MIN), check(150 * MIN, settings = everyHalfHour, last = 140 * MIN))
        assertEquals(ScreenTimeCheck.Alert(past = true), check(180 * MIN, settings = everyHalfHour, last = 140 * MIN))
        // Held back until late, the next still leaves the full half hour.
        assertEquals(ScreenTimeCheck.Wait(28 * MIN), check(200 * MIN, settings = everyHalfHour, last = 198 * MIN))
        assertEquals(210 * MIN, ScreenTimeAlertRule.nextAt(halfPastTwo.copy(remindAgain = RemindAgain.HOUR), 140 * MIN))
    }

    @Test fun `the day turning over is looked at even in one long sitting`() {
        assertEquals(ScreenTimeCheck.Wait(5 * MIN), check(100 * MIN, midnightIn = 5 * MIN))
    }

    @Test fun `a limit today has already reached starts tomorrow, or a while from now`() {
        fun picked(new: ScreenTimeSettings, total: Long) = ScreenTimeAlertRule.afterSaving(ScreenTimeSettings(), new, total, last = null)
        assertEquals(140 * MIN, picked(halfPastTwo, 140 * MIN))
        assertEquals(200 * MIN, picked(halfPastTwo, 200 * MIN))
        assertNull(picked(halfPastTwo, 139 * MIN))
        assertEquals(230 * MIN, ScreenTimeAlertRule.nextAt(everyHalfHour, picked(everyHalfHour, 200 * MIN)))
    }

    @Test fun `a later limit asks again, another setting changes nothing about today`() {
        fun saved(new: ScreenTimeSettings, total: Long, last: Long?) = ScreenTimeAlertRule.afterSaving(halfPastTwo, new, total, last)
        assertNull(saved(halfPastTwo.copy(limitMinutes = 240), 145 * MIN, last = 140 * MIN))
        // Still waiting for Monolith to go off.
        assertNull(saved(everyHalfHour, 145 * MIN, last = null))
        // Turned on long after the reminder: from now, not at once.
        assertEquals(300 * MIN, saved(everyHalfHour, 300 * MIN, last = 140 * MIN))
    }

    @Test fun `blocking an app used all day is no reason to ask at once`() {
        assertTrue(ScreenTimeAlertRule.jumpedPast(halfPastTwo, before = 60 * MIN, after = 170 * MIN, last = null))
        assertFalse(ScreenTimeAlertRule.jumpedPast(halfPastTwo, before = 60 * MIN, after = 100 * MIN, last = null))
        assertFalse(ScreenTimeAlertRule.jumpedPast(halfPastTwo, before = 145 * MIN, after = 170 * MIN, last = null))
        assertFalse(ScreenTimeAlertRule.jumpedPast(halfPastTwo, before = 60 * MIN, after = 170 * MIN, last = 140 * MIN))
    }

    @Test fun `limits are quarter hours from half an hour to four`() {
        assertEquals(150, ScreenTimeSettings.snap(2.45f))
        assertEquals(165, ScreenTimeSettings.snap(2.7f))
        assertEquals(30, ScreenTimeSettings.snap(0.1f))
        assertEquals(240, ScreenTimeSettings.snap(9f))
        assertEquals(ScreenTimeSettings(true, 120, RemindAgain.OFF, true), ScreenTimeSettings())
        assertEquals(RemindAgain.HOUR, RemindAgain.of(60))
        assertEquals(RemindAgain.OFF, RemindAgain.of(45))
        assertEquals(RemindAgain.OFF, RemindAgain.of(null))
    }

    private companion object { const val MIN = 60_000L }
}
