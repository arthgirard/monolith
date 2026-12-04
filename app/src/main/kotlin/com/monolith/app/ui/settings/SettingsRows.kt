package com.monolith.app.ui.settings

import com.monolith.app.domain.model.BlockSchedule
import com.monolith.app.domain.model.StrictnessLevel

/** Everything the Settings rows show on their right, read in one place. */
data class SettingsSummary(
    val blockedCount: Int,
    val peopleCount: Int,
    val schedules: List<BlockSchedule>,
    val strictness: StrictnessLevel,
    val tagLinked: Boolean,
    val lastBackupAt: Long?,
    val lockedIn: Boolean,
) {
    /** A lock replaces the row's arrow while Monolith is on and the row is the tag's to change. */
    fun showsLock(row: SettingsEntry): Boolean = lockedIn && row.isLockedWhileOn()
}

/** The rows of Settings, grouped as Your lock, Tag and backup, App. */
enum class SettingsEntry {
    BLOCKED_APPS, IMPORTANT_PEOPLE, SCHEDULES, STRICTNESS, TAG, BACKUP, NAME, LANGUAGE, UPDATES;

    /**
     * The rows that can't be opened while Monolith is on: the level and the tag wait for the tag
     * to turn Monolith off. The blocked-app list stays open, since it still takes additions.
     * Backup keeps its own rules inside (restore is refused while on, and shows the same lock).
     */
    fun isLockedWhileOn(): Boolean = this == STRICTNESS || this == TAG
}
