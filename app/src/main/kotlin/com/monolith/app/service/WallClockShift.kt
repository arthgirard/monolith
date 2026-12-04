package com.monolith.app.service

import android.os.SystemClock

/**
 * How far the wall clock has been moved by hand. The gap between the wall clock and the time
 * since boot only changes when the clock is set, so comparing it with the last one seen gives the
 * jump. Lives as long as the process: [mark] when it starts, [take] when the clock is set.
 */
object WallClockShift {

    @Volatile private var offset: Long? = null

    fun mark() {
        offset = current()
    }

    /** The jump since the last look, or null if the process started after it happened. */
    fun take(): Long? {
        val now = current()
        val before = offset
        offset = now
        return before?.let { now - it }
    }

    private fun current(): Long = System.currentTimeMillis() - SystemClock.elapsedRealtime()
}
