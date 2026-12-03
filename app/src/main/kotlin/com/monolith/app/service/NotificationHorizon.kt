package com.monolith.app.service

import com.monolith.app.domain.model.BlockHit
import com.monolith.app.domain.model.BlockSession
import kotlin.math.roundToInt

/**
 * The numbers behind the notification's horizon, kept free of Android like [SessionPortrait] so
 * they can be tested without a shade. Everything is measured against the cycle: from the moment
 * Monolith came on to now, the same span the horizon draws, so the counts below always agree with
 * what the picture shows.
 */
object NotificationHorizon {

    /** Every reach for a blocked app inside the cycle, including the ones that share a tick. */
    fun reachesInCycle(hits: List<BlockHit>, cycleStart: Long, now: Long): Int =
        hits.count { it.atMillis in cycleStart..now }

    /**
     * Where each reach sits along the horizon, 0 at the cycle's start and 1 at now. Reaches closer
     * than [minGap] fold into the first of them: two stems a pixel apart read as one thick smudge,
     * and the stat beside the picture still counts both.
     */
    fun tickFractions(hits: List<BlockHit>, cycleStart: Long, now: Long, minGap: Float): List<Float> {
        val total = now - cycleStart
        if (total <= 0L) return emptyList()
        val ticks = mutableListOf<Float>()
        hits.asSequence()
            .map { it.atMillis }
            .filter { it in cycleStart..now }
            .sorted()
            .map { (it - cycleStart).toFloat() / total }
            .forEach { fraction -> if (ticks.isEmpty() || fraction - ticks.last() >= minGap) ticks += fraction }
        return ticks
    }

    /**
     * Time inside the cycle when the wall was open: the cycle's length minus every held stretch in
     * it. Counted in milliseconds rather than read back off the portrait's float fractions, which
     * lose whole seconds over a day-long cycle.
     */
    fun pausedMillis(cycleStart: Long, now: Long, held: List<BlockSession>): Long {
        val total = now - cycleStart
        if (total <= 0L) return 0L
        val heldMillis = SessionPortrait.merge(
            held.mapNotNull { session ->
                val start = session.startMillis.coerceIn(cycleStart, now)
                val end = session.endMillis.coerceIn(cycleStart, now)
                if (end > start) start to end else null
            },
        ).sumOf { (start, end) -> end - start }
        return total - heldMillis
    }

    /** The horizon view's height in the layout (notification_enforcement.xml). */
    private const val HORIZON_HEIGHT_DP = 104f

    /** The shade's side margins and the card's padding, which the view never gets. */
    private const val SHADE_INSET_DP = 64

    /**
     * The bitmap rides the binder on every re-post, so it is capped: 600 x 190 ARGB_8888 is about
     * 450 KB. Wider views scale it up slightly, which the soft scene tolerates.
     */
    private const val MAX_WIDTH_PX = 600

    /**
     * The scene's size in pixels, at the shape the view will actually have: as wide as the shade
     * leaves it and 104dp tall. The view scales with fitXY, so a bitmap of any other shape would
     * stretch the slab; a capped width shrinks the height with it.
     */
    fun horizonSizePx(screenWidthDp: Int, density: Float): Pair<Int, Int> {
        val viewWidthDp = (screenWidthDp - SHADE_INSET_DP).coerceAtLeast(1).toFloat()
        val widthPx = (viewWidthDp * density).roundToInt().coerceIn(1, MAX_WIDTH_PX)
        val heightPx = (widthPx * HORIZON_HEIGHT_DP / viewWidthDp).roundToInt().coerceAtLeast(1)
        return widthPx to heightPx
    }
}
