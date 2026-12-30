package com.monolith.app.data.repository

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.monolith.app.data.datastore.MonolithPreferences
import com.monolith.app.domain.model.LastAlert
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.model.SuggestedApps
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
import kotlinx.coroutines.flow.first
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

    override fun observeLastAlert(): Flow<LastAlert?> = preferences.lastBreakAlert

    override suspend fun saveSettings(settings: ScreenTimeSettings) {
        val total = today()?.only(preferences.blockedPackages.first())?.totalMillis ?: 0L
        val today = LocalDate.now()
        val last = preferences.lastBreakAlert.first()?.takeIf { it.day == today }?.totalMillis
        val lastNow = ScreenTimeAlertRule.afterSaving(preferences.screenTimeSettings.first(), settings, total, last)
        preferences.setScreenTimeSettings(settings, lastNow?.let { LastAlert(today, it) })
    }

    override suspend fun markAlerted(alert: LastAlert) = preferences.setLastBreakAlert(alert)

    override fun observeSuggestedApps(): Flow<SuggestedApps> = preferences.suggestedApps

    override suspend fun markSuggested(packageName: String, day: LocalDate) = preferences.addSuggestedApp(packageName, day)

    override fun observeLimitHintShown(): Flow<Boolean> = preferences.limitHintShown

    override suspend fun markLimitHintShown() = preferences.setLimitHintShown()

    override suspend fun today(): ScreenTimeDay? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val dayStart = startOf(LocalDate.now())
        val events = events(dayStart, now) ?: return@withContext null
        ScreenTimeMeter.measure(events, dayStart, now, ignoredPackages())
    }

    override suspend fun earlierDays(count: Int): List<ScreenTimeDay>? = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val days = (count downTo 1).map { today.minusDays(it.toLong()) }
        val events = events(startOf(days.first()), startOf(today)) ?: return@withContext null
        val ignored = ignoredPackages()
        days.map { ScreenTimeMeter.measure(events, startOf(it), startOf(it.plusDays(1)), ignored) }
    }

    private fun startOf(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Android's log from a little before [from] to [until], or null without Usage Access. */
    private fun events(from: Long, until: Long): List<UsageEvent>? {
        if (!PermissionUtils.hasUsageAccess(context)) return null
        return runCatching {
            context.getSystemService(UsageStatsManager::class.java).queryEvents(from - LOOK_BACK_MILLIS, until)
        }.getOrNull()?.read()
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
