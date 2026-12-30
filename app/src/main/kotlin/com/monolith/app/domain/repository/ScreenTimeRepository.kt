package com.monolith.app.domain.repository

import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.screentime.ScreenTimeDay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ScreenTimeRepository {
    fun observeSettings(): Flow<ScreenTimeSettings>

    /** The day whose alert is over: sent, or skipped because the limit was picked too late for it. */
    fun observeAlertedDay(): Flow<LocalDate?>

    /** Saves [settings]. If today has already reached their limit, the alerts start tomorrow. */
    suspend fun saveSettings(settings: ScreenTimeSettings)

    suspend fun markAlerted(day: LocalDate)

    /** Today's screen time, read on the phone. Null without Usage Access. */
    suspend fun today(): ScreenTimeDay?
}
