package com.monolith.app.service

import com.monolith.app.domain.model.BlockHit
import com.monolith.app.domain.model.BlockSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationHorizonTest {

    private val start = 1_700_000_000_000L
    private val minute = 60_000L

    private fun at(minutes: Long) = start + minutes * minute

    private fun hit(atMillis: Long, packageName: String = "com.example.app") = BlockHit(packageName, atMillis)

    @Test
    fun `hits outside the cycle are not counted`() {
        val hits = listOf(hit(at(-5)), hit(at(10)), hit(at(70)))

        assertEquals(1, NotificationHorizon.reachesInCycle(hits, start, at(60)))
    }

    @Test
    fun `ticks sit where the hit happened`() {
        val hits = listOf(hit(at(45)), hit(at(15)))

        assertEquals(listOf(0.25f, 0.75f), NotificationHorizon.tickFractions(hits, start, at(60), minGap = 0.01f))
    }

    @Test
    fun `close ticks merge but still count`() {
        val hits = listOf(hit(at(30), "com.a"), hit(at(30) + 20_000, "com.b"))

        assertEquals(listOf(0.5f), NotificationHorizon.tickFractions(hits, start, at(60), minGap = 0.02f))
        assertEquals(2, NotificationHorizon.reachesInCycle(hits, start, at(60)))
    }

    @Test
    fun `an empty cycle has no ticks and no pause`() {
        assertTrue(NotificationHorizon.tickFractions(listOf(hit(start)), start, start, minGap = 0.01f).isEmpty())
        assertEquals(0L, NotificationHorizon.pausedMillis(start, start, emptyList()))
    }

    @Test
    fun `paused time is the cycle minus held time`() {
        val held = listOf(BlockSession(start, at(15)), BlockSession(at(19), at(60)))

        assertEquals(4 * minute, NotificationHorizon.pausedMillis(start, at(60), held))
    }

    @Test
    fun `a day-long cycle keeps paused time exact`() {
        val held = listOf(BlockSession(start, at(700)), BlockSession(at(703), at(1440)))

        assertEquals(3 * minute, NotificationHorizon.pausedMillis(start, at(1440), held))
    }

    @Test
    fun `overlapping held sessions do not count twice`() {
        val held = listOf(BlockSession(start, at(40)), BlockSession(at(30), at(60)))

        assertEquals(0L, NotificationHorizon.pausedMillis(start, at(60), held))
    }

    @Test
    fun `held time outside the cycle is ignored`() {
        val held = listOf(BlockSession(at(-30), at(10)), BlockSession(at(50), at(90)))

        assertEquals(40 * minute, NotificationHorizon.pausedMillis(start, at(60), held))
    }

    @Test
    fun `a bitmap keeps its view's shape`() {
        val (w, h) = NotificationHorizon.bitmapSizePx(viewWidthDp = 214f, density = 1f, heightDp = 28f)

        assertEquals(214, w)
        assertEquals(28, h)
    }

    @Test
    fun `a bitmap is drawn at the screen's real density`() {
        val (w, h) = NotificationHorizon.bitmapSizePx(viewWidthDp = 214f, density = 2.625f, heightDp = 28f)

        assertEquals(562, w)
        assertEquals(74, h)
    }

    @Test
    fun `a wide view keeps the shape while the width is capped`() {
        val (w, h) = NotificationHorizon.bitmapSizePx(viewWidthDp = 900f, density = 2.75f, heightDp = 28f)

        assertEquals(1080, w)
        assertEquals(34, h)
    }
}
