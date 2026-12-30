package com.monolith.app.ui.screentime

import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeScreenTest {
    private val twoAndAHalf = ScreenTimeSettings(enabled = true, limitMinutes = 150)
    private fun minutes(m: Int) = m * 60_000L

    private fun note(
        shown: ScreenTimeSettings,
        today: Long?,
        stored: ScreenTimeSettings = shown,
        done: Boolean = false,
        on: Boolean = false,
    ) = screenTimeNote(shown, stored, today, doneToday = done, monolithOn = on)

    @Test fun `the note says when the alert comes, or that today is too late for it`() {
        assertEquals(ScreenTimeNote.NEXT, note(twoAndAHalf, minutes(112)))
        assertEquals(ScreenTimeNote.TOMORROW, note(twoAndAHalf, minutes(145)))
        assertEquals(ScreenTimeNote.TOMORROW, note(twoAndAHalf, minutes(300)))
        assertEquals(ScreenTimeNote.NEXT_UNKNOWN, note(twoAndAHalf, null))
        assertEquals(ScreenTimeNote.OFF, note(twoAndAHalf.copy(enabled = false), minutes(300)))
    }

    @Test fun `an alert held back by Monolith is said to be waiting`() {
        assertEquals(ScreenTimeNote.WAITING, note(twoAndAHalf, minutes(145), on = true))
        assertEquals(ScreenTimeNote.NEXT, note(twoAndAHalf, minutes(112), on = true))
        assertEquals(ScreenTimeNote.TOMORROW, note(twoAndAHalf, minutes(145), on = true, done = true))
        // Another limit, picked too late for today: saving it skips today.
        assertEquals(ScreenTimeNote.TOMORROW, note(twoAndAHalf, minutes(145), stored = twoAndAHalf.copy(limitMinutes = 180), on = true))
    }

    @Test fun `the stone stands where it was put, on the half hour`() {
        val at = xOfHours(2.5f, start = 20f, end = 820f)
        assertEquals(270f, at, 0.01f)
        assertEquals(150, ScreenTimeSettings.snap(hoursAt(at, 20f, 820f)))
        assertEquals(150, ScreenTimeSettings.snap(hoursAt(at + 20f, 20f, 820f)))
        assertEquals(180, ScreenTimeSettings.snap(hoursAt(at + 30f, 20f, 820f)))
        assertEquals(60, ScreenTimeSettings.snap(hoursAt(-50f, 20f, 820f)))
        assertEquals(480, ScreenTimeSettings.snap(hoursAt(2_000f, 20f, 820f)))
    }
}
