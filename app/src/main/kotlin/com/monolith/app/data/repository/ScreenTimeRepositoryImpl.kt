package com.monolith.app.data.repository

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.monolith.app.data.datastore.MonolithPreferences
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.domain.screentime.ScreenTimeDay
import com.monolith.app.domain.screentime.ScreenTimeMeter
import com.monolith.app.domain.screentime.UsageEvent
import com.monolith.app.domain.screentime.UsageKind
import com.monolith.app.util.PermissionUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScreenTimeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: MonolithPreferences,
) : ScreenTimeRepository {

    override fun observeSettings(): Flow<ScreenTimeSettings> = preferences.screenTimeSettings

    override fun observeAlertedDay(): Flow<LocalDate?> = preferences.screenTimeAlertedDay

    override suspend fun saveSettings(settings: ScreenTimeSettings) {
        val total = today()?.totalMillis ?: 0L
        val skipToday = ScreenTimeAlertRule.startsTomorrow(settings, total)
        preferences.setScreenTimeSettings(settings, alertedDay = LocalDate.now().takeIf { skipToday })
    }

    override suspend fun markAlerted(day: LocalDate) = preferences.setScreenTimeAlertedDay(day)

    override suspend fun today(): ScreenTimeDay? = withContext(Dispatchers.IO) {
        if (!PermissionUtils.hasUsageAccess(context)) return@withContext null
        val now = System.currentTimeMillis()
        val dayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = runCatching {
            context.getSystemService(UsageStatsManager::class.java).queryEvents(dayStart - LOOK_BACK_MILLIS, now)
        }.getOrNull() ?: return@withContext null
        ScreenTimeMeter.measure(events.read(), dayStart, now, ignoredPackages())
    }

    private fun UsageEvents.read(): List<UsageEvent> = buildList {
        val event = UsageEvents.Event()
        while (getNextEvent(event)) {
            val kind = kindOf(event.eventType) ?: continue
            val packageName = event.packageName.orEmpty()
            add(UsageEvent(event.timeStamp, kind, packageName, "$packageName/${event.className}"))
        }
    }

    // The numbers are fixed parts of the platform; some only got their names after API 26, and an
    // older phone never sends those.
    private fun kindOf(type: Int): UsageKind? = when (type) {
        ACTIVITY_RESUMED -> UsageKind.IN_FRONT
        ACTIVITY_PAUSED -> UsageKind.LEFT
        ACTIVITY_STOPPED -> UsageKind.STOPPED
        SCREEN_NON_INTERACTIVE, DEVICE_SHUTDOWN -> UsageKind.SCREEN_OFF
        else -> null
    }

    /** Monolith itself, and the home screen: passing through it is not using the phone for anything. */
    private fun ignoredPackages(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return setOfNotNull(context.packageName, launcher)
    }

    private companion object {
        /** How far before midnight to look for an app that was already open then. */
        const val LOOK_BACK_MILLIS = 6 * 60 * 60 * 1000L

        const val ACTIVITY_RESUMED = 1
        const val ACTIVITY_PAUSED = 2
        const val SCREEN_NON_INTERACTIVE = 16
        const val ACTIVITY_STOPPED = 23
        const val DEVICE_SHUTDOWN = 26
    }
}
