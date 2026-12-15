package com.monolith.app.data.rescue

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** The code mailed to the developer while it waits, and when a release last came. */
interface RescueStore {
    val code: Flow<String?>
    val checkedAt: Flow<Long?>
    val releasedAt: Flow<Long?>

    /** A new code goes out: nothing has been checked for it yet. */
    suspend fun open(code: String)
    suspend fun checked(at: Long)

    /** The developer released the code: it is done with, and Home has something to say. */
    suspend fun released(at: Long)

    /** The code is gone without a release (the server lost it). */
    suspend fun forget()
    suspend fun clearReleased()
}

// Its own file: a corrupt one starts over empty, which at worst means mailing a new code.
private val Context.rescueStore by preferencesDataStore(
    name = "rescue_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class DataStoreRescueStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : RescueStore {

    override val code: Flow<String?> = context.rescueStore.data.map { it[CODE] }
    override val checkedAt: Flow<Long?> = context.rescueStore.data.map { it[CHECKED_AT] }
    override val releasedAt: Flow<Long?> = context.rescueStore.data.map { it[RELEASED_AT] }

    override suspend fun open(code: String) {
        context.rescueStore.edit {
            it[CODE] = code
            it.remove(CHECKED_AT)
        }
    }

    override suspend fun checked(at: Long) {
        context.rescueStore.edit { it[CHECKED_AT] = at }
    }

    override suspend fun released(at: Long) {
        context.rescueStore.edit {
            it.remove(CODE)
            it.remove(CHECKED_AT)
            it[RELEASED_AT] = at
        }
    }

    override suspend fun forget() {
        context.rescueStore.edit {
            it.remove(CODE)
            it.remove(CHECKED_AT)
        }
    }

    override suspend fun clearReleased() {
        context.rescueStore.edit { it.remove(RELEASED_AT) }
    }

    private companion object {
        val CODE = stringPreferencesKey("code")
        val CHECKED_AT = longPreferencesKey("checked_at")
        val RELEASED_AT = longPreferencesKey("released_at")
    }
}
