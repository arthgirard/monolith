package com.monolith.app.ui.alerts

import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlertsScreenTest {
    private val twoAndAHalf = ScreenTimeSettings(enabled = true, limitMinutes = 150)
    private val everyHalfHour = twoAndAHalf.copy(remindAgain = RemindAgain.HALF_HOUR)
    private fun minutes(m: Int) = m * 60_000L

    private fun note(
        shown: ScreenTimeSettings,
        today: Long?,
        stored: ScreenTimeSettings = shown,
        last: Long? = null,
        on: Boolean = false,
        blocked: Int = 4,
    ) = breakNote(shown, stored, today, last, monolithOn = on, blockedCount = blocked)

    @Test fun `the sentence says when it asks`() {
        assertEquals(BreakNote.At(140), note(twoAndAHalf, minutes(112)))
        assertEquals(BreakNote.At(140), note(twoAndAHalf, null))
        assertEquals(BreakNote.Off, note(twoAndAHalf.copy(enabled = false), minutes(300)))
        assertEquals(BreakNote.NothingBlocked, note(twoAndAHalf, 0L, blocked = 0))
    }

    @Test fun `after today's reminder it is done, or says when it asks again`() {
        assertEquals(BreakNote.Tomorrow, note(twoAndAHalf, minutes(145), last = minutes(140)))
        assertEquals(BreakNote.AgainAt(180), note(everyHalfHour, minutes(145), last = minutes(140)))
        // Rounded up: at the minute it names, it does ask.
        assertEquals(BreakNote.AgainAt(191), note(everyHalfHour, minutes(161), last = minutes(160) + 1))
    }

    @Test fun `a limit being picked too late for today says so before it is let go`() {
        val stored = twoAndAHalf.copy(limitMinutes = 240)
        assertEquals(BreakNote.Tomorrow, note(twoAndAHalf, minutes(145), stored = stored))
        assertEquals(BreakNote.Tomorrow, note(twoAndAHalf, minutes(145), stored = stored, on = true))
        assertEquals(BreakNote.AgainAt(180), note(everyHalfHour, minutes(145), stored = stored))
        assertEquals(BreakNote.At(230), note(stored, minutes(145), stored = twoAndAHalf, last = minutes(140)))
    }

    @Test fun `a reminder held back by Monolith is said to be waiting`() {
        assertEquals(BreakNote.Waiting, note(twoAndAHalf, minutes(145), on = true))
        assertEquals(BreakNote.At(140), note(twoAndAHalf, minutes(112), on = true))
        assertEquals(BreakNote.Tomorrow, note(twoAndAHalf, minutes(145), on = true, last = minutes(140)))
    }

    @Test fun `the stone stands where it was put, on the quarter hour`() {
        val at = xOfHours(2.5f, start = 20f, end = 820f)
        assertEquals(520f, at, 0.01f)
        assertEquals(150, ScreenTimeSettings.snap(hoursAt(at, 20f, 820f)))
        assertEquals(150, ScreenTimeSettings.snap(hoursAt(at + 20f, 20f, 820f)))
        assertEquals(165, ScreenTimeSettings.snap(hoursAt(at + 30f, 20f, 820f)))
        assertEquals(30, ScreenTimeSettings.snap(hoursAt(-50f, 20f, 820f)))
        assertEquals(240, ScreenTimeSettings.snap(hoursAt(2_000f, 20f, 820f)))
    }

    @Test fun `a tap counts on the scale, not beside it`() {
        assertEquals(3f, tappedHours(620f, start = 20f, end = 820f)!!, 0.001f)
        assertEquals(4f, tappedHours(820f, start = 20f, end = 820f)!!, 0.001f)
        assertEquals(240, ScreenTimeSettings.snap(tappedHours(840f, start = 20f, end = 820f)!!))
        assertNull(tappedHours(850f, start = 20f, end = 820f))
        assertNull(tappedHours(10f, start = 20f, end = 820f))
    }

    @Test fun `taken by its edge, the stone doesn't jump under the finger`() {
        assertEquals(2.5f, draggedHours(530f, grip = 10f, start = 20f, end = 820f), 0.001f)
        assertEquals(3f, draggedHours(630f, grip = 10f, start = 20f, end = 820f), 0.001f)
        assertEquals(0.5f, draggedHours(0f, grip = 0f, start = 20f, end = 820f), 0.001f)
        assertEquals(4f, draggedHours(5_000f, grip = 0f, start = 20f, end = 820f), 0.001f)
    }
}
