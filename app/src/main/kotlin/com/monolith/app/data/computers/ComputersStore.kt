package com.monolith.app.data.computers

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.monolith.app.data.leaderboard.ComputerDto
import com.monolith.app.data.leaderboard.LeaderboardJson
import com.monolith.app.data.leaderboard.toDomain
import com.monolith.app.data.leaderboard.toDto
import com.monolith.app.domain.model.Computer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import javax.inject.Inject
import javax.inject.Singleton

/** The last list of computers, so Home and the syncer know about them offline. */
interface ComputersStore {
    val computers: Flow<List<Computer>>
    val extraSites: Flow<List<String>>
    suspend fun save(computers: List<Computer>, sites: List<String>)
    suspend fun clear()
}

// Its own file: nothing here belongs with the block state or the friends identity. A corrupt
// file starts over empty; the next refresh fills it again.
private val Context.computersStore by preferencesDataStore(
    name = "computers_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class DataStoreComputersStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : ComputersStore {

    override val computers: Flow<List<Computer>> = context.computersStore.data.map { prefs ->
        prefs[COMPUTERS]?.let { json ->
            runCatching { LeaderboardJson.decodeFromString<List<ComputerDto>>(json).map(ComputerDto::toDomain) }.getOrNull()
        }.orEmpty()
    }

    override val extraSites: Flow<List<String>> = context.computersStore.data.map { prefs ->
        prefs[SITES]?.let { json -> runCatching { LeaderboardJson.decodeFromString<List<String>>(json) }.getOrNull() }.orEmpty()
    }

    override suspend fun save(computers: List<Computer>, sites: List<String>) {
        context.computersStore.edit {
            it[COMPUTERS] = LeaderboardJson.encodeToString(computers.map(Computer::toDto))
            it[SITES] = LeaderboardJson.encodeToString(sites)
        }
    }

    override suspend fun clear() {
        context.computersStore.edit { it.clear() }
    }

    private companion object {
        val COMPUTERS = stringPreferencesKey("computers")
        val SITES = stringPreferencesKey("sites")
    }
}
