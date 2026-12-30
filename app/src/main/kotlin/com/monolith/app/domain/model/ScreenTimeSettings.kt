package com.monolith.app.domain.model

import java.time.LocalDate
import kotlin.math.roundToInt

/** Monolith's two alerts: the break reminder with its limit, and the suggestion of apps to block. */
data class ScreenTimeSettings(
    /** The break reminder. */
    val enabled: Boolean = true,
    /** The day's limit on blocked apps, which the reminder comes just ahead of. */
    val limitMinutes: Int = DEFAULT_LIMIT_MINUTES,
    val remindAgain: RemindAgain = RemindAgain.OFF,
    /** Asking about apps used a lot that aren't blocked yet. */
    val suggestApps: Boolean = true,
) {
    companion object {
        const val DEFAULT_LIMIT_MINUTES = 120
        const val MIN_LIMIT_MINUTES = 30
        const val MAX_LIMIT_MINUTES = 240
        const val STEP_MINUTES = 15

        /** The limit nearest [hours]: a quarter hour, from half an hour to four. */
        fun snap(hours: Float): Int =
            ((hours * 60f / STEP_MINUTES).roundToInt() * STEP_MINUTES).coerceIn(MIN_LIMIT_MINUTES, MAX_LIMIT_MINUTES)
    }
}

/** How much more time on blocked apps brings the break reminder back the same day. */
enum class RemindAgain(val minutes: Int) {
    OFF(0),
    HALF_HOUR(30),
    HOUR(60);

    companion object {
        /** Off for anything unknown: a backup from a later version, say. */
        fun of(minutes: Int?): RemindAgain = entries.firstOrNull { it.minutes == minutes } ?: OFF
    }
}

/** The last break reminder: its [day], and that day's time on blocked apps when it came. */
data class LastAlert(val day: LocalDate, val totalMillis: Long)

/** The [apps] already asked about, which aren't asked about again, and when the last one was. */
data class SuggestedApps(val apps: Set<String> = emptySet(), val lastDay: LocalDate? = null)
