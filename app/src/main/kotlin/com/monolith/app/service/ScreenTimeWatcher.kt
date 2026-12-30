package com.monolith.app.service

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.domain.screentime.ScreenTimeCheck
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Sends the screen time alert when it is due. Runs inside the accessibility service, the one part
 * of Monolith that is always there while the phone is in use.
 *
 * It sleeps through the time that has to pass before the alert can be due, then measures again,
 * so it catches the moment even in the middle of one long video and costs next to nothing before.
 */
class ScreenTimeWatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val screenTime: ScreenTimeRepository,
    private val blockRepository: BlockRepository,
    private val notifier: ScreenTimeNotifier,
) {
    private data class Watch(val settings: ScreenTimeSettings, val alertedDay: LocalDate?, val monolithOn: Boolean)

    /** Counts the times the screen came on, went off or was unlocked: each is a reason to look again. */
    private val screenChanges = MutableStateFlow(0)

    fun onScreenChanged() = screenChanges.update { it + 1 }

    fun start(scope: CoroutineScope) {
        scope.launch {
            val monolithOn = blockRepository.observeBlockState().map { it.isActive }.distinctUntilChanged()
            combine(screenTime.observeSettings(), screenTime.observeAlertedDay(), monolithOn, screenChanges) { settings, day, on, _ ->
                Watch(settings, day, on)
            }.collectLatest { watch(it) }
        }
    }

    private suspend fun watch(watch: Watch) {
        // Asking about a break makes no sense once one has begun.
        if (watch.monolithOn) notifier.cancel()
        while (inUse()) {
            // Unlocking the phone or Monolith has its own moment on screen first.
            delay(SETTLE_MILLIS)
            val day = screenTime.today() ?: return
            val now = ZonedDateTime.now()
            val today = now.toLocalDate()
            val untilMidnight = Duration.between(now, today.plusDays(1).atStartOfDay(now.zone)).toMillis()
            val check = ScreenTimeAlertRule.check(
                settings = watch.settings,
                totalMillis = day.totalMillis,
                monolithOn = watch.monolithOn,
                doneToday = watch.alertedDay == today,
                untilMidnight = untilMidnight,
            )
            when (check) {
                ScreenTimeCheck.Idle -> return
                is ScreenTimeCheck.Wait -> delay(check.millis)
                is ScreenTimeCheck.Alert -> {
                    if (!inUse()) return
                    // Marking the day restarts this very watch; the alert still has to go out.
                    withContext(NonCancellable) {
                        screenTime.markAlerted(today)
                        notifier.notify(day, watch.settings.limitMinutes, check.past, untilMidnight)
                    }
                    return
                }
            }
        }
    }

    /** Screen on and unlocked: someone is there to ask. */
    private fun inUse(): Boolean =
        context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private companion object {
        const val SETTLE_MILLIS = 2_000L
    }
}
