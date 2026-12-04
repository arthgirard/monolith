package com.monolith.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.monolith.app.domain.usecase.EndPausesOnClockRollbackUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores the schedule alarm after any event that invalidates it. Alarms don't survive a reboot
 * or a package replace, and a clock or timezone change silently moves every rule's real instant --
 * without this, a schedule would quietly stop firing and the user would never be told.
 *
 * A clock set by hand is also how a pause would be stretched, so that case ends any pause the
 * clock was turned back on (see [EndPausesOnClockRollbackUseCase]).
 *
 * Kept separate from [BootCompletedReceiver], whose single job is nagging about a disabled
 * accessibility service.
 */
@AndroidEntryPoint
class ScheduleRearmReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduleTrigger: ScheduleTrigger
    @Inject lateinit var endPausesOnClockRollback: EndPausesOnClockRollbackUseCase

    override fun onReceive(context: Context, intent: Intent) {
        // All four are protected broadcasts only the system can send, and the allowlist keeps it
        // that way even though the receiver has to be exported to hear them.
        if (intent.action !in HANDLED_ACTIONS) return

        // Read at once, against the process's last look: the jump is the clock having been set.
        val clockSet = intent.action == Intent.ACTION_TIME_CHANGED
        val shift = if (clockSet) WallClockShift.take() else null
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (clockSet) endPausesOnClockRollback(shift)
                // Catch-up happens inside reconcile: a reboot straddling a scheduled fire should
                // still switch Monolith on, or powering the phone off at 21:59 would defeat a
                // 22:00 rule.
                scheduleTrigger.reconcile()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}
