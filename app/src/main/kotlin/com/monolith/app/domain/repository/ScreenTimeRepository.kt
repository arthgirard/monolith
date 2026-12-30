package com.monolith.app.domain.repository

import com.monolith.app.domain.model.LastAlert
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.model.SuggestedApps
import com.monolith.app.domain.screentime.ScreenTimeDay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ScreenTimeRepository {
    fun observeSettings(): Flow<ScreenTimeSettings>

    /** The last break reminder, or the moment a limit was picked too late for its day. */
    fun observeLastAlert(): Flow<LastAlert?>

    /** Saves [settings]. If today has already reached their limit, the reminders count from now. */
    suspend fun saveSettings(settings: ScreenTimeSettings)

    suspend fun markAlerted(alert: LastAlert)

    fun observeSuggestedApps(): Flow<SuggestedApps>

    suspend fun markSuggested(packageName: String, day: LocalDate)

    /** Today's use of every app, read on the phone. Null without Usage Access. */
    suspend fun today(): ScreenTimeDay?

    /** The [count] days before today, oldest first; empty ones where Android kept nothing. Null without Usage Access. */
    suspend fun earlierDays(count: Int): List<ScreenTimeDay>?

    /** Whether the stone on the Alerts page has already shown that it moves. */
    fun observeLimitHintShown(): Flow<Boolean>

    suspend fun markLimitHintShown()
}
