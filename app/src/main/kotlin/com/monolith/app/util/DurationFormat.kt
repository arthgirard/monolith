package com.monolith.app.util

private const val MINUTE_MILLIS = 60_000L
private const val HOUR_MINUTES = 60L
private const val DAY_MINUTES = 24 * HOUR_MINUTES

/**
 * A held amount of time, as a stat: "42m", "8h 19m", and once it has lasted a whole day "4d 5h"
 * (or "2d" on the hour). Rounded down. Every figure that is read rather than watched goes through
 * here -- Home, Progress, Friends, the widget -- so one length of time is written one way.
 * A running timer is watched, and uses [formatClock].
 */
fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / MINUTE_MILLIS).coerceAtLeast(0)
    val days = totalMinutes / DAY_MINUTES
    val hours = (totalMinutes % DAY_MINUTES) / HOUR_MINUTES
    val minutes = totalMinutes % HOUR_MINUTES
    return when {
        days > 0 && hours > 0 -> "${days}d ${hours}h"
        days > 0 -> "${days}d"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

/** A limit the user picks, or one it leads to: "2h 30m", and "3h" with no minutes to speak of. */
fun formatLimit(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "${rest}m"
        rest == 0 -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}

/**
 * A running timer: mm:ss under an hour, h:mm:ss after, rounded down. The exact format Android's
 * Chronometer uses, so Home's "away" and the notification's timer always read the same.
 */
fun formatClock(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}
