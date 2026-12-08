package com.monolith.app.data.computers

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.monolith.app.domain.model.Computer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** A computer's current silence, as "id:lastSeenAt": a new check-in makes a new silence. */
private fun keyOf(computer: Computer) = "${computer.id}:${computer.lastSeenAt}"

private fun Computer.wentQuiet() = quiet || removedAt != null

/** The silences the person has already seen in Home's sheet. Only those, so the set stays small. */
fun seenKeys(computers: List<Computer>): Set<String> = computers.filter { it.wentQuiet() }.map(::keyOf).toSet()

/** Locked in, with a computer gone quiet (or removed) whose silence hasn't been seen yet. */
fun unseenQuiet(computers: List<Computer>, seen: Set<String>): Boolean =
    computers.any { it.wentQuiet() && keyOf(it) !in seen }

/** Phone-only memory of which silences Home's dot already told the person about. */
interface SeenQuietStore {
    val seen: Flow<Set<String>>
    suspend fun markSeen(computers: List<Computer>)
}

private val Context.seenQuietStore by preferencesDataStore(
    name = "computers_seen",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class DataStoreSeenQuietStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : SeenQuietStore {
    override val seen: Flow<Set<String>> = context.seenQuietStore.data.map { it[SEEN].orEmpty() }

    override suspend fun markSeen(computers: List<Computer>) {
        context.seenQuietStore.edit { it[SEEN] = seenKeys(computers) }
    }

    private companion object {
        val SEEN = stringSetPreferencesKey("seen")
    }
}
