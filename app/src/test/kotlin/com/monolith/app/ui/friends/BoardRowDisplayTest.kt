package com.monolith.app.ui.friends

import com.monolith.app.domain.model.BoardRow
import com.monolith.app.domain.model.SharedApp
import com.monolith.app.domain.model.StoneColor
import com.monolith.app.ui.components.stone.StoneLightFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardRowDisplayTest {
    private val hidden = BoardRow(
        name = "Alex",
        isMe = false,
        rank = null,
        savedMillis = null,
        streakVisible = false,
        streakStartedAt = null,
        bypassCount = null,
        unlockCount = null,
        lastSyncAt = null,
    )

    @Test
    fun `a member hiding every stat shares none`() {
        assertTrue(sharesNoStats(hidden))
    }

    @Test
    fun `any one visible stat counts as sharing`() {
        assertFalse(sharesNoStats(hidden.copy(savedMillis = 0)))
        assertFalse(sharesNoStats(hidden.copy(streakVisible = true)))
        assertFalse(sharesNoStats(hidden.copy(bypassCount = 0)))
        assertFalse(sharesNoStats(hidden.copy(unlockCount = 0)))
    }

    @Test
    fun `blocked apps alone are not a stat`() {
        assertTrue(sharesNoStats(hidden.copy(blockedApps = emptyList())))
    }

    @Test
    fun `live dot follows active even when nothing else is shared`() {
        assertTrue(showsLiveDot(hidden.copy(active = true, savedMillis = 1L)))
        assertFalse(showsLiveDot(hidden.copy(active = false, savedMillis = 1L)))
        assertTrue(showsLiveDot(hidden.copy(active = true)))
    }

    @Test
    fun `row opens apps only when they are shared`() {
        assertFalse(boardRowOpensApps(hidden))
        assertTrue(boardRowOpensApps(hidden.copy(blockedApps = emptyList())))
    }

    @Test
    fun `details say not sharing and nothing else`() {
        org.junit.Assert.assertEquals(
            listOf(RowDetail.NotSharing),
            boardRowDetails(hidden, nowMillis = 1_000_000L),
        )
    }

    @Test
    fun `details list what is shared, skipping a streak that is not running`() {
        val row = hidden.copy(
            savedMillis = 0, streakVisible = true, streakStartedAt = null,
            bypassCount = 2, unlockCount = 0, lastSyncAt = 1_000_000L,
            blockedApps = List(3) { com.monolith.app.domain.model.SharedApp("p$it", "App $it") },
        )
        org.junit.Assert.assertEquals(
            listOf(RowDetail.Bypasses(2), RowDetail.Unlocks(0), RowDetail.Apps(3)),
            boardRowDetails(row, nowMillis = 1_000_000L),
        )
    }

    @Test
    fun `a running streak leads the details`() {
        val row = hidden.copy(streakVisible = true, streakStartedAt = 400_000L, lastSyncAt = 1_000_000L)
        org.junit.Assert.assertEquals(listOf(RowDetail.Streak(600_000L)), boardRowDetails(row, nowMillis = 1_000_000L))
    }

    private val now = 10_000_000L

    @Test
    fun `primary fact is not sharing for a hidden member`() {
        assertEquals(RowDetail.NotSharing, boardRowPrimaryFact(hidden, now))
    }

    @Test
    fun `primary fact skips a stopped streak`() {
        val row = hidden.copy(streakVisible = true, streakStartedAt = null, bypassCount = 2, lastSyncAt = now)
        assertEquals(RowDetail.Bypasses(2), boardRowPrimaryFact(row, now))
    }

    @Test
    fun `primary fact puts a running streak first`() {
        val row = hidden.copy(streakVisible = true, streakStartedAt = now - 1_000L, bypassCount = 2, lastSyncAt = now)
        assertEquals(RowDetail.Streak(1_000L), boardRowPrimaryFact(row, now))
    }

    @Test
    fun `a hidden member does not expand`() {
        assertFalse(boardRowExpands(hidden.copy(blockedApps = listOf(SharedApp("a", "A"))), now))
        assertTrue(boardRowExpandedFacts(hidden, now).isEmpty())
    }

    @Test
    fun `one fact and no apps does not expand`() {
        assertFalse(boardRowExpands(hidden.copy(savedMillis = 1L, bypassCount = 1, lastSyncAt = now), now))
    }

    @Test
    fun `several facts expand, each on its own line, minus the one under the name`() {
        val row = hidden.copy(savedMillis = 1L, bypassCount = 1, unlockCount = 3, lastSyncAt = now)
        assertTrue(boardRowExpands(row, now))
        assertEquals(RowDetail.Bypasses(1), boardRowPrimaryFact(row, now))
        assertEquals(listOf(RowDetail.Unlocks(3)), boardRowExpandedFacts(row, now))
    }

    @Test
    fun `shared apps alone make a row expand`() {
        val row = hidden.copy(savedMillis = 1L, lastSyncAt = now, blockedApps = listOf(SharedApp("a", "A")))
        assertTrue(boardRowExpands(row, now))
    }

    @Test
    fun `circle label says you for me`() {
        assertEquals("You", circleLabel(hidden.copy(isMe = true), you = "You"))
        assertEquals("Alex", circleLabel(hidden, you = "You"))
    }

    @Test
    fun `expanded member survives a reorder`() {
        val lea = hidden.copy(name = "Léa", savedMillis = 5L)
        val sam = hidden.copy(name = "Sam", savedMillis = 9L)
        assertEquals("Léa", expandedAfterRefresh("Léa", listOf(sam, lea)))
    }

    @Test
    fun `expanded member who left collapses`() {
        assertNull(expandedAfterRefresh("Léa", listOf(hidden)))
    }

    @Test
    fun `toggling opens one row at a time`() {
        assertEquals("Léa", toggleExpanded(null, "Léa"))
        assertEquals("Sam", toggleExpanded("Léa", "Sam"))
        assertNull(toggleExpanded("Sam", "Sam"))
    }

    @Test
    fun `my key does not collide with a member named me`() {
        assertEquals(memberKey(hidden.copy(isMe = true, name = "Alex")), memberKey(hidden.copy(isMe = true, name = "Alex")))
        assertFalse(memberKey(hidden.copy(isMe = true, name = "Alex")) == memberKey(hidden.copy(name = "me")))
    }

    @Test
    fun `picking a colour changes only this member's stone`() {
        val rows = listOf(hidden.copy(isMe = true), hidden.copy(name = "Sam", color = StoneColor.MINT))
        assertEquals(listOf(StoneColor.VIOLET, StoneColor.MINT), rows.withMyColor(StoneColor.VIOLET).map { it.color })
    }

    @Test
    fun `only this member's dark stone lights for the preview`() {
        val me = hidden.copy(isMe = true)
        assertEquals(StoneLightFrame.Dark, memberLight(me, preview = 0f))
        assertEquals(StoneLightFrame.Lit, memberLight(me, preview = 1f))
        assertEquals(StoneLightFrame.Dark, memberLight(hidden, preview = 1f))
        assertEquals(StoneLightFrame.Lit, memberLight(hidden.copy(active = true), preview = 0f))
        val climbing = memberLight(me, preview = 0.4f)
        assertEquals(0.5f, climbing.climb, 0.001f)
        assertEquals(0f, climbing.core, 0.001f)
    }
}
