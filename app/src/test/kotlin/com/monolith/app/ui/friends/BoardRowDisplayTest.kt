package com.monolith.app.ui.friends

import com.monolith.app.domain.model.BoardRow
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
}
