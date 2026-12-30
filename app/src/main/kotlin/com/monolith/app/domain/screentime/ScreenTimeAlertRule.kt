package com.monolith.app.domain.screentime

import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.domain.model.ScreenTimeSettings

/** What to do about the break reminder at this moment. */
sealed interface ScreenTimeCheck {
    /** Send it now; [past] when the limit itself has gone by. */
    data class Alert(val past: Boolean) : ScreenTimeCheck

    /** Nothing can be due before this long from now. */
    data class Wait(val millis: Long) : ScreenTimeCheck

    /** Nothing to wait for until something else changes: Monolith going off, the setting. */
    data object Idle : ScreenTimeCheck
}

/**
 * When the break reminder comes. Every total is today's time on blocked apps, and `last` is that
 * total as it stood at today's last reminder (or when a limit was picked too late for today), null
 * when there was none.
 */
object ScreenTimeAlertRule {
    /** How far ahead of the limit the first reminder comes. */
    const val LEAD_MINUTES = 10

    private const val MINUTE_MILLIS = 60_000L

    /** The total that brings the next reminder today, or null when today's are over. */
    fun nextAt(settings: ScreenTimeSettings, last: Long?): Long? = when {
        last == null -> (settings.limitMinutes - LEAD_MINUTES) * MINUTE_MILLIS
        settings.remindAgain == RemindAgain.OFF -> null
        // From the limit, or from the last one if that came later: never two in quick succession.
        else -> maxOf(last, settings.limitMinutes * MINUTE_MILLIS) + settings.remindAgain.minutes * MINUTE_MILLIS
    }

    /**
     * The total never grows faster than the clock, so with some left before the reminder there is
     * nothing to look at until that much time has passed. Midnight cuts the wait short, for a
     * sitting that runs into a new day.
     */
    fun check(
        settings: ScreenTimeSettings,
        totalMillis: Long,
        monolithOn: Boolean,
        last: Long?,
        untilMidnight: Long,
    ): ScreenTimeCheck {
        if (!settings.enabled || monolithOn) return ScreenTimeCheck.Idle
        val next = nextAt(settings, last) ?: return ScreenTimeCheck.Wait(untilMidnight)
        val left = next - totalMillis
        if (left > 0) return ScreenTimeCheck.Wait(minOf(left, untilMidnight))
        return ScreenTimeCheck.Alert(past = totalMillis >= settings.limitMinutes * MINUTE_MILLIS)
    }

    /**
     * What `last` becomes when [new] replaces [old]. A limit today has already reached counts from
     * now: a reminder the moment you pick it is no use. Another limit still ahead starts afresh.
     */
    fun afterSaving(old: ScreenTimeSettings, new: ScreenTimeSettings, totalMillis: Long, last: Long?): Long? {
        val sameLimit = old.enabled == new.enabled && old.limitMinutes == new.limitMinutes
        return when {
            sameLimit && last == null -> null
            isDue(new, totalMillis, last = null) -> totalMillis
            sameLimit -> last
            else -> null
        }
    }

    /**
     * Whether blocking or unblocking apps alone took the total from [before] to a reminder's worth
     * at [after]. Time spent before an app was blocked is no reason to ask about it.
     */
    fun jumpedPast(settings: ScreenTimeSettings, before: Long, after: Long, last: Long?): Boolean =
        !isDue(settings, before, last) && isDue(settings, after, last)

    private fun isDue(settings: ScreenTimeSettings, totalMillis: Long, last: Long?): Boolean =
        nextAt(settings, last)?.let { totalMillis >= it } ?: false
}
