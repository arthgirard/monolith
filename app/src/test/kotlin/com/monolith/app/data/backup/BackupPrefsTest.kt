package com.monolith.app.data.backup

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.monolith.app.data.datastore.applySnapshot
import com.monolith.app.data.datastore.readScreenTimeSettings
import com.monolith.app.data.datastore.readSnapshot
import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.domain.model.ScreenTimeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPrefsTest {

    private val snapshot = BackupSnapshot(
        createdAt = 1_000,
        sessions = listOf(BackupSnapshot.SessionEntry(10, 20), BackupSnapshot.SessionEntry(30, 90)),
        blockedPackages = listOf("com.a", "com.b"),
        importantPeople = listOf(BackupSnapshot.PersonEntry("com.a", name = "Sam")),
        schedules = listOf(BackupSnapshot.ScheduleEntry("s1", true, listOf("MONDAY"), 540)),
        strictness = "STRICT",
        uninstallGuard = false,
        screenTimeAlert = false,
        screenTimeLimitMinutes = 150,
        screenTimeRemindMinutes = 30,
        suggestApps = false,
        suggestedApps = listOf("tok"),
        tags = listOf(BackupSnapshot.TagEntry(uid = "desk", mode = "SMART_NDEF", linkedAt = 5, code = "mine", yours = true, name = "Desk")),
    )

    @Test
    fun `apply then read round trips the included data`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot)
        val read = readSnapshot(prefs, now = 2_000)
        assertEquals(snapshot.copy(createdAt = 2_000, blockedPackages = snapshot.blockedPackages.sorted()), read.copy(blockedPackages = read.blockedPackages.sorted()))
    }

    @Test
    fun `restore leaves excluded keys untouched`() {
        val tag = stringPreferencesKey("tag_uid")
        val active = booleanPreferencesKey("block_mode_active")
        val started = longPreferencesKey("session_started_at")
        val pauses = stringPreferencesKey("pause_log")
        val prefs = mutablePreferencesOf(tag to "uid", active to true, started to 5L, pauses to "[]")
        applySnapshot(prefs, snapshot.copy(tags = null))
        assertEquals("uid", prefs[tag])
        assertEquals(true, prefs[active])
        assertEquals(5L, prefs[started])
        assertEquals("[]", prefs[pauses])
    }

    @Test
    fun `a running session is backed up as ending at the backup`() {
        val active = booleanPreferencesKey("block_mode_active")
        val started = longPreferencesKey("session_started_at")
        val prefs = mutablePreferencesOf(active to true, started to 100L)
        applySnapshot(prefs, snapshot)
        val read = readSnapshot(prefs, now = 500)
        assertEquals(snapshot.sessions + BackupSnapshot.SessionEntry(100, 500), read.sessions)
    }

    @Test
    fun `a running session leaves out its bypass, and one not started yet adds nothing`() {
        val active = booleanPreferencesKey("block_mode_active")
        val started = longPreferencesKey("session_started_at")
        val bypass = longPreferencesKey("bypass_expires_at")
        val bypassLength = com.monolith.app.domain.model.BlockState.BYPASS_DURATION_MILLIS
        val prefs = mutablePreferencesOf(active to true, started to 0L, bypass to bypassLength + 1_000)
        val read = readSnapshot(prefs, now = bypassLength + 5_000)
        assertEquals(
            listOf(BackupSnapshot.SessionEntry(0, 1_000), BackupSnapshot.SessionEntry(bypassLength + 1_000, bypassLength + 5_000)),
            read.sessions,
        )
        // An app unlock pushes the session start past now: nothing has accrued.
        val unlocked = mutablePreferencesOf(active to true, started to 900L)
        assertEquals(emptyList<BackupSnapshot.SessionEntry>(), readSnapshot(unlocked, now = 500).sessions)
    }

    @Test
    fun `restore replaces rather than merges sessions and apps`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot)
        applySnapshot(prefs, snapshot.copy(sessions = emptyList(), blockedPackages = emptyList(), strictness = null, uninstallGuard = null))
        val read = readSnapshot(prefs, now = 0)
        assertEquals(emptyList<BackupSnapshot.SessionEntry>(), read.sessions)
        assertEquals(emptyList<String>(), read.blockedPackages)
        assertEquals(null, read.strictness)
        assertEquals(null, read.uninstallGuard)
    }

    @Test
    fun `codec round trips and rejects an unknown version`() {
        assertEquals(snapshot, BackupSnapshotCodec.decode(BackupSnapshotCodec.encode(snapshot)))
        val future = BackupSnapshotCodec.encode(snapshot.copy(version = 2))
        assertThrows(BackupCryptoException::class.java) { BackupSnapshotCodec.decode(future) }
    }

    @Test
    fun `encoded snapshot always carries its version`() {
        val json = BackupSnapshotCodec.encode(snapshot).toString(Charsets.UTF_8)
        assertTrue(json, json.contains("\"version\":1"))
    }

    @Test
    fun `restored tags join the linked ones, which stay as they are`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot.copy(tags = listOf(BackupSnapshot.TagEntry(uid = "car", mode = "FALLBACK_UID", linkedAt = 1))))
        applySnapshot(prefs, snapshot)
        val tags = readSnapshot(prefs, now = 0).tags.orEmpty()
        assertEquals(listOf("car", "desk"), tags.map { it.uid })
        assertEquals("desk took the next free number", listOf(1, 2), tags.map { it.number })
    }

    @Test
    fun `a backup from before tags leaves the linked ones alone`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot)
        applySnapshot(prefs, snapshot.copy(tags = null))
        assertEquals(listOf("desk"), readSnapshot(prefs, now = 0).tags.orEmpty().map { it.uid })
    }

    @Test
    fun `an old blob without tags still decodes`() {
        val old = """{"version":1,"createdAt":1,"sessions":[],"blockedPackages":[],"importantPeople":[],"schedules":[],"strictness":null}"""
        assertEquals(null, BackupSnapshotCodec.decode(old.toByteArray()).tags)
    }

    @Test
    fun `a tag stored before the list survives a restore that adds tags`() {
        val prefs = mutablePreferencesOf(stringPreferencesKey("tag_uid") to "old")
        applySnapshot(prefs, snapshot)
        assertEquals(listOf("old", "desk"), readSnapshot(prefs, now = 0).tags.orEmpty().map { it.uid })
    }

    @Test
    fun `an older backup restores the screen time alert as it starts out`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot)
        assertEquals(ScreenTimeSettings(enabled = false, limitMinutes = 150, remindAgain = RemindAgain.HALF_HOUR, suggestApps = false), readScreenTimeSettings(prefs))
        applySnapshot(prefs, snapshot.copy(screenTimeAlert = null, screenTimeLimitMinutes = null, screenTimeRemindMinutes = null, suggestApps = null, suggestedApps = null))
        assertEquals(ScreenTimeSettings(enabled = true, limitMinutes = 120), readScreenTimeSettings(prefs))
        // What was already asked about stays asked about.
        assertEquals(listOf("tok"), readSnapshot(prefs, now = 0).suggestedApps)
    }

    @Test
    fun `apps asked about on either phone are not asked about again`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot)
        applySnapshot(prefs, snapshot.copy(suggestedApps = listOf("news")))
        assertEquals(setOf("tok", "news"), readSnapshot(prefs, now = 0).suggestedApps?.toSet())
    }

    @Test
    fun `a limit from nowhere on the scale is brought onto it`() {
        val prefs = mutablePreferencesOf()
        applySnapshot(prefs, snapshot.copy(screenTimeLimitMinutes = 7))
        assertEquals(30, readScreenTimeSettings(prefs).limitMinutes)
    }
}
