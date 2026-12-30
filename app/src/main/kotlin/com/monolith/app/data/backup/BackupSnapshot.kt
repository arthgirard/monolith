package com.monolith.app.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * History and setup that survive a reinstall. Device-bound state (block state, bypasses) is never
 * in here. The linked tags are: the blob is sealed with the key on your own tag, so the server
 * never sees a tag's UID, and a new phone answers to every tag at once instead of one per tap.
 */
@Serializable
data class BackupSnapshot(
    val version: Int = 1,
    val createdAt: Long,
    val sessions: List<SessionEntry>,
    val blockedPackages: List<String>,
    val importantPeople: List<PersonEntry>,
    val schedules: List<ScheduleEntry>,
    val strictness: String?,
    /** Absent in backups made before the setting existed, which restore as the default (on). */
    val uninstallGuard: Boolean? = null,
    /** Absent in backups made before the break reminder, which restore as the default (on, 2 hours). */
    val screenTimeAlert: Boolean? = null,
    val screenTimeLimitMinutes: Int? = null,
    /** Absent in backups made before each existed: no second reminder, suggestions on, nothing asked yet. */
    val screenTimeRemindMinutes: Int? = null,
    val suggestApps: Boolean? = null,
    val suggestedApps: List<String>? = null,
    /** Absent in backups made before tags were backed up, which leave this phone's tags alone. */
    val tags: List<TagEntry>? = null,
) {
    @Serializable
    data class SessionEntry(val start: Long, val end: Long)

    @Serializable
    data class PersonEntry(val packageName: String, val name: String? = null, val handle: String? = null)

    @Serializable
    data class ScheduleEntry(val id: String, val enabled: Boolean, val days: List<String>, val startMinuteOfDay: Int)

    /**
     * A linked tag. [code] is only kept on your own tags: a shared tag can carry someone else's
     * recovery code, and that is theirs, not something to keep in your backup.
     */
    @Serializable
    data class TagEntry(
        val uid: String,
        val mode: String,
        val ndefUri: String? = null,
        val linkedAt: Long,
        val dispatchTech: String? = null,
        val code: String? = null,
        val codeFits: Boolean = true,
        val number: Int = 1,
        val name: String? = null,
        val yours: Boolean = false,
    )
}

object BackupSnapshotCodec {
    // Defaults written too, so every blob says which version it is.
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(snapshot: BackupSnapshot): ByteArray =
        json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): BackupSnapshot {
        val snapshot = try {
            json.decodeFromString<BackupSnapshot>(bytes.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            throw BackupCryptoException("unreadable snapshot", e)
        }
        if (snapshot.version != 1) throw BackupCryptoException("unsupported version")
        return snapshot
    }
}
