package com.monolith.app.domain.screentime

import com.monolith.app.domain.model.ScreenTimeSettings

/** What to do about the alert at this moment. */
sealed interface ScreenTimeCheck {
    /** Send it now; [past] when the limit itself has gone by. */
    data class Alert(val past: Boolean) : ScreenTimeCheck

    /** Nothing can be due before this long from now. */
    data class Wait(val millis: Long) : ScreenTimeCheck

    /** Nothing to wait for until something else changes: Monolith going off, the setting. */
    data object Idle : ScreenTimeCheck
}

object ScreenTimeAlertRule {
    /** How far ahead of the limit the alert comes. */
    const val LEAD_MINUTES = 10

    private const val MINUTE_MILLIS = 60_000L

    fun alertMinutes(limitMinutes: Int): Int = limitMinutes - LEAD_MINUTES

    /**
     * Screen time never grows faster than the clock, so with some left before the alert there is
     * nothing to look at until that much time has passed. Midnight cuts the wait short, for a
     * sitting that runs into a new day.
     */
    fun check(
        settings: ScreenTimeSettings,
        totalMillis: Long,
        monolithOn: Boolean,
        doneToday: Boolean,
        untilMidnight: Long,
    ): ScreenTimeCheck {
        if (!settings.enabled || monolithOn) return ScreenTimeCheck.Idle
        if (doneToday) return ScreenTimeCheck.Wait(untilMidnight)
        val left = alertMinutes(settings.limitMinutes) * MINUTE_MILLIS - totalMillis
        if (left > 0) return ScreenTimeCheck.Wait(minOf(left, untilMidnight))
        return ScreenTimeCheck.Alert(past = totalMillis >= settings.limitMinutes * MINUTE_MILLIS)
    }

    /** Whether picking [settings] now is too late for today: an alert the moment you save is no use. */
    fun startsTomorrow(settings: ScreenTimeSettings, totalMillis: Long): Boolean =
        totalMillis >= alertMinutes(settings.limitMinutes) * MINUTE_MILLIS
}
