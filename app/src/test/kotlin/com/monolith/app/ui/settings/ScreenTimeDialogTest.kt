package com.monolith.app.ui.settings

import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeDialogTest {
    private val twoAndAHalf = ScreenTimeSettings(enabled = true, limitMinutes = 150)
    private fun minutes(m: Int) = m * 60_000L

    @Test fun `the note says when the alert comes, or that today is too late for it`() {
        assertEquals(ScreenTimeNote.NEXT, screenTimeNote(twoAndAHalf, minutes(112)))
        assertEquals(ScreenTimeNote.TOMORROW, screenTimeNote(twoAndAHalf, minutes(145)))
        assertEquals(ScreenTimeNote.TOMORROW, screenTimeNote(twoAndAHalf, minutes(300)))
        assertEquals(ScreenTimeNote.NEXT_UNKNOWN, screenTimeNote(twoAndAHalf, null))
        assertEquals(ScreenTimeNote.OFF, screenTimeNote(twoAndAHalf.copy(enabled = false), minutes(300)))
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
