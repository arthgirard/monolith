package com.monolith.app.service

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.monolith.app.domain.model.LastAlert
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.screentime.AppSuggestionRule
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.domain.screentime.ScreenTimeCheck
import com.monolith.app.domain.screentime.ScreenTimeDay
import com.monolith.app.domain.screentime.SuggestionCheck
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Sends Monolith's two alerts when they are due: the break reminder, and the suggestion of an app
 * to block. Runs inside the accessibility service, the one part of Monolith that is always there
 * while the phone is in use.
 *
 * Each sleeps through the time that has to pass before it can be due, then measures again, so it
 * catches the moment even in the middle of one long video and costs next to nothing before.
 */
class ScreenTimeWatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val screenTime: ScreenTimeRepository,
    private val blockRepository: BlockRepository,
    private val apps: AppRepository,
    private val breakNotifier: ScreenTimeNotifier,
    private val suggestionNotifier: AppSuggestionNotifier,
) {
    private data class BreakWatch(
        val settings: ScreenTimeSettings,
        val lastAlert: LastAlert?,
        val monolithOn: Boolean,
        val blocked: Set<String>,
    )

    /** Counts the times the screen came on, went off or was unlocked: each is a reason to look again. */
    private val screenChanges = MutableStateFlow(0)

    /** The blocked apps as last measured, to tell time spent from apps just added. */
    private var measuredBlocked: Set<String>? = null

    /** The days before the first of the pair, which don't change until the next one. */
    private var earlierDays: Pair<LocalDate, List<ScreenTimeDay>>? = null

    fun onScreenChanged() = screenChanges.update { it + 1 }

    fun start(scope: CoroutineScope) {
        val monolithOn = blockRepository.observeBlockState().map { it.isActive }.distinctUntilChanged()
        scope.launch { watchBreaks(monolithOn) }
        scope.launch { watchSuggestions(monolithOn) }
    }

    private suspend fun watchBreaks(monolithOn: Flow<Boolean>) {
        val blocked = apps.observeBlockedPackages().distinctUntilChanged()
        combine(screenTime.observeSettings(), screenTime.observeLastAlert(), monolithOn, blocked, screenChanges) { settings, last, on, packages, _ ->
            BreakWatch(settings, last, on, packages)
        }.collectLatest { watch ->
            // Asking about a break makes no sense once one has begun.
            if (watch.monolithOn) breakNotifier.cancel()
            whileInUse { remindOfBreak(watch) }
        }
    }

    /** How long to sleep before looking again, or null when there is nothing left to wait for. */
    private suspend fun remindOfBreak(watch: BreakWatch): Long? {
        val everything = screenTime.today() ?: return null
        val day = everything.only(watch.blocked)
        val (today, untilMidnight) = clock()
        val last = watch.lastAlert?.takeIf { it.day == today }?.totalMillis

        val before = measuredBlocked
        measuredBlocked = watch.blocked
        if (before != null && before != watch.blocked) {
            val totalBefore = everything.only(before).totalMillis
            if (ScreenTimeAlertRule.jumpedPast(watch.settings, totalBefore, day.totalMillis, last)) {
                // Storing it restarts this watch, which then waits for the next one.
                screenTime.markAlerted(LastAlert(today, day.totalMillis))
                return null
            }
        }

        return when (val check = ScreenTimeAlertRule.check(watch.settings, day.totalMillis, watch.monolithOn, last, untilMidnight)) {
            ScreenTimeCheck.Idle -> null
            is ScreenTimeCheck.Wait -> check.millis
            is ScreenTimeCheck.Alert -> {
                if (!inUse()) return null
                // Marking the day restarts this very watch; the reminder still has to go out.
                withContext(NonCancellable) {
                    screenTime.markAlerted(LastAlert(today, day.totalMillis))
                    breakNotifier.notify(day, watch.settings.limitMinutes, check.past, untilMidnight)
                }
                null
            }
        }
    }

    private suspend fun watchSuggestions(monolithOn: Flow<Boolean>) {
        val wanted = screenTime.observeSettings().map { it.suggestApps }.distinctUntilChanged()
        combine(wanted, monolithOn, screenChanges) { on, locked, _ -> on && !locked }.collectLatest { due ->
            if (due) whileInUse { suggestApp() }
        }
    }

    /** As [remindOfBreak]. */
    private suspend fun suggestApp(): Long? {
        val (today, untilMidnight) = clock()
        val asked = screenTime.observeSuggestedApps().first()
        if (asked.lastDay?.plusDays(AppSuggestionRule.DAYS_BETWEEN.toLong())?.isAfter(today) == true) return untilMidnight
        val earlier = earlierDays?.takeIf { it.first == today }?.second
            ?: screenTime.earlierDays(AppSuggestionRule.EARLIER_DAYS)?.also { earlierDays = today to it }
            ?: return null
        val day = screenTime.today() ?: return null
        val leftAlone = asked.apps + apps.observeBlockedPackages().first() + apps.getEssentialPackages() + apps.getNavigationPackages()
        // Installed ones only: the list of apps to block has no others.
        val candidates = apps.installedPackages() - leftAlone

        return when (val check = AppSuggestionRule.check(day, earlier, candidates, untilMidnight)) {
            is SuggestionCheck.Wait -> check.millis
            is SuggestionCheck.Suggest -> {
                if (!inUse()) return null
                withContext(NonCancellable) {
                    screenTime.markSuggested(check.packageName, today)
                    suggestionNotifier.notify(check)
                }
                untilMidnight
            }
        }
    }

    /** Runs [look] now and again after each wait it asks for, while someone is there to ask. */
    private suspend fun whileInUse(look: suspend () -> Long?) {
        while (inUse()) {
            // Unlocking the phone or Monolith has its own moment on screen first.
            delay(SETTLE_MILLIS)
            delay(look() ?: return)
        }
    }

    /** Today, and how long it has left. */
    private fun clock(): Pair<LocalDate, Long> {
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        return today to Duration.between(now, today.plusDays(1).atStartOfDay(now.zone)).toMillis()
    }

    /** Screen on and unlocked. */
    private fun inUse(): Boolean =
        context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private companion object {
        const val SETTLE_MILLIS = 2_000L
    }
}
