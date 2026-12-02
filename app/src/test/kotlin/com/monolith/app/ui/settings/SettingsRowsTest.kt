package com.monolith.app.ui.settings

import com.monolith.app.domain.model.StrictnessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRowsTest {
    private val base = SettingsSummary(
        blockedCount = 0, peopleCount = 0, schedules = emptyList(), strictness = StrictnessLevel.STANDARD,
        tagLinked = false, lastBackupAt = null, lockedIn = false,
    )

    @Test fun protected_rows_lock_while_on() {
        assertEquals(
            setOf(SettingsEntry.BLOCKED_APPS, SettingsEntry.STRICTNESS, SettingsEntry.TAG),
            SettingsEntry.entries.filter { it.isLockedWhileOn() }.toSet(),
        )
    }

    @Test fun tag_row_not_linked() {
        assertFalse(base.tagLinked)
        assertFalse(base.showsLock(SettingsEntry.TAG))
    }

    @Test fun lock_shows_only_while_on() {
        assertTrue(base.copy(lockedIn = true).showsLock(SettingsEntry.STRICTNESS))
        assertFalse(base.copy(lockedIn = true).showsLock(SettingsEntry.SCHEDULES))
        assertFalse(base.showsLock(SettingsEntry.STRICTNESS))
    }
}
