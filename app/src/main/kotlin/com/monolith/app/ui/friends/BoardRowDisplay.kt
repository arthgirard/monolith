package com.monolith.app.ui.friends

import com.monolith.app.domain.model.BoardRow

/** Every stat on [row] is hidden from this viewer: the row says so once instead of a run of dashes. */
fun sharesNoStats(row: BoardRow): Boolean =
    row.savedMillis == null && !row.streakVisible && row.bypassCount == null && row.unlockCount == null

/** Whether [row] shows the "locked in now" dot. Being on is shared with every group, always. */
fun showsLiveDot(row: BoardRow): Boolean = row.active

/** The row is a way into the member's blocked apps only when they share them. */
fun boardRowOpensApps(row: BoardRow): Boolean = row.blockedApps != null

/** One fact on the muted line under a member's name. */
sealed interface RowDetail {
    data object NotSharing : RowDetail
    data class Streak(val millis: Long) : RowDetail
    data class Bypasses(val count: Int) : RowDetail
    data class Unlocks(val count: Int) : RowDetail
    data class Apps(val count: Int) : RowDetail
    data object NeverSynced : RowDetail
    data class SyncedAt(val atMillis: Long) : RowDetail
}

/**
 * What the line under a member's name says, in order. A member who shares nothing gets that, once.
 * Otherwise the shared facts (a streak only while it runs: a dash says nothing in a sentence),
 * then how stale the numbers are when they are.
 */
fun boardRowDetails(row: BoardRow, nowMillis: Long): List<RowDetail> {
    if (sharesNoStats(row)) return listOf(RowDetail.NotSharing)
    return buildList {
        if (row.streakVisible) row.streakStartedAt?.let { add(RowDetail.Streak((nowMillis - it).coerceAtLeast(0L))) }
        row.bypassCount?.let { add(RowDetail.Bypasses(it)) }
        row.unlockCount?.let { add(RowDetail.Unlocks(it)) }
        row.blockedApps?.let { add(RowDetail.Apps(it.size)) }
        if (showSyncAge(row.lastSyncAt, nowMillis)) {
            add(row.lastSyncAt?.let { RowDetail.SyncedAt(it) } ?: RowDetail.NeverSynced)
        }
    }
}

/**
 * The one fact a row shows under the name: "not sharing" when nothing is shared, otherwise the
 * first detail (a running streak first, then bypasses, unlocks, apps, how stale the numbers are).
 */
fun boardRowPrimaryFact(row: BoardRow, nowMillis: Long): RowDetail? = boardRowDetails(row, nowMillis).firstOrNull()

/** Everything an expanded row lists, one fact per line. Nothing for a member who shares nothing. */
fun boardRowExpandedFacts(row: BoardRow, nowMillis: Long): List<RowDetail> =
    if (sharesNoStats(row)) emptyList() else boardRowDetails(row, nowMillis)

/** Whether tapping the row opens it: more than its one fact to show, or apps to go to. */
fun boardRowExpands(row: BoardRow, nowMillis: Long): Boolean =
    !sharesNoStats(row) && (boardRowExpandedFacts(row, nowMillis).size > 1 || boardRowOpensApps(row))

/** The name under a member's stone: "you" for this member. */
fun circleLabel(row: BoardRow, you: String): String = if (row.isMe) you else row.name

/** Which member a row is, across refreshes and reorders. Names are unique within a group. */
fun memberKey(row: BoardRow): String = if (row.isMe) "\u0000me" else row.name

/** The open row after the board refreshes: still open if that member is still there. */
fun expandedAfterRefresh(expanded: String?, rows: List<BoardRow>): String? =
    expanded?.takeIf { key -> rows.any { memberKey(it) == key } }

/** One row open at a time: tapping the open one closes it, tapping another moves there. */
fun toggleExpanded(current: String?, key: String): String? = if (current == key) null else key
