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

    /** The shade's side margins and the card's padding, which the views never get. */
    private const val SHADE_INSET_DP = 64

    /**
     * Drawn at the screen's real density so lines and edges stay sharp, up to this width. Past it
     * (landscape, tablets) both sides shrink together and the shade scales the bitmap up a little.
     * The scene at the cap is about 1.7 MB of ARGB_8888, inside what Android accepts for a
     * notification's custom views.
     */
    private const val MAX_WIDTH_PX = 1080

    /**
     * A bitmap's size in pixels, at the shape its view will actually have: as wide as the shade
     * leaves it and [heightDp] tall. The views scale with fitXY, so a bitmap of any other shape
     * would stretch the slab.
     */
    fun bitmapSizePx(screenWidthDp: Int, density: Float, heightDp: Float): Pair<Int, Int> {
        val viewWidthDp = (screenWidthDp - SHADE_INSET_DP).coerceAtLeast(1).toFloat()
        val widthPx = (viewWidthDp * density).roundToInt().coerceIn(1, MAX_WIDTH_PX)
        val heightPx = (widthPx * heightDp / viewWidthDp).roundToInt().coerceAtLeast(1)
        return widthPx to heightPx
    }
}
