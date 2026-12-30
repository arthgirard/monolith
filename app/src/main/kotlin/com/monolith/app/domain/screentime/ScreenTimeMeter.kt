package com.monolith.app.domain.screentime

enum class UsageKind {
    /** A screen of an app came to the front. */
    IN_FRONT,

    /** It left the front. */
    LEFT,

    /** It is gone. Follows [LEFT], except when the app died in front. */
    STOPPED,

    /** The screen went off, or the phone shut down. */
    SCREEN_OFF,
}

/** One thing Android noted about [packageName]; [screen] tells its screens apart. */
data class UsageEvent(val atMillis: Long, val kind: UsageKind, val packageName: String, val screen: String)

data class AppTime(val packageName: String, val millis: Long)

/** The day so far: the total, and what it went to, the most used app first. */
data class ScreenTimeDay(val totalMillis: Long = 0L, val apps: List<AppTime> = emptyList())

/** Turns Android's log of apps coming and going into the day's screen time. */
object ScreenTimeMeter {

    /**
     * Screen time from [dayStart] to [now]. [events] are in order and may reach back before
     * [dayStart], so an app already open at midnight is known. While an app in [ignored] is the
     * one in front (the launcher, Monolith) nothing counts. Two apps side by side count once, for
     * the one opened last.
     */
    fun measure(events: List<UsageEvent>, dayStart: Long, now: Long, ignored: Set<String>): ScreenTimeDay {
        val perApp = HashMap<String, Long>()
        // The screens in front, oldest first; the last one is what the user is on.
        val inFront = LinkedHashMap<String, String>()
        // Screens whose leaving is already noted: their stop says nothing new, and may arrive
        // after a new copy of the same screen has opened.
        val left = HashSet<String>()
        var since = dayStart

        fun countUntil(at: Long) {
            val until = at.coerceIn(dayStart, now)
            val app = inFront.values.lastOrNull()
            if (app != null && app !in ignored && until > since) perApp.merge(app, until - since, Long::plus)
            since = maxOf(since, until)
        }

        events.forEach { event ->
            countUntil(event.atMillis)
            when (event.kind) {
                UsageKind.IN_FRONT -> {
                    inFront.remove(event.screen)
                    inFront[event.screen] = event.packageName
                }
                UsageKind.LEFT -> if (inFront.remove(event.screen) != null) left += event.screen
                UsageKind.STOPPED -> if (!left.remove(event.screen)) inFront.remove(event.screen)
                UsageKind.SCREEN_OFF -> inFront.clear()
            }
        }
        countUntil(now)

        val apps = perApp.map { AppTime(it.key, it.value) }
            .sortedWith(compareByDescending<AppTime> { it.millis }.thenBy { it.packageName })
        return ScreenTimeDay(apps.sumOf { it.millis }, apps)
    }
}
