package com.monolith.app.ui.computers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.app.R
import com.monolith.app.util.formatDuration

/** The line under a computer's name in Home's sheet and the detail screen. */
@Composable
fun statusLine(row: ComputerRow, now: Long): String = when (row.status) {
    ComputerStatus.LOCKED_IN_WITH_YOU -> stringResource(R.string.computer_status_locked_in)
    ComputerStatus.ASLEEP -> stringResource(R.string.computer_status_asleep)
    ComputerStatus.LAST_SEEN -> stringResource(R.string.computer_status_last_seen, formatDuration(now - row.lastSeenAt))
    ComputerStatus.QUIET -> stringResource(R.string.computer_status_quiet, formatDuration(now - row.lastSeenAt))
    ComputerStatus.REMOVED -> stringResource(R.string.computer_status_removed, browserOf(row.name))
    ComputerStatus.READY -> stringResource(R.string.computer_status_ready)
}

/**
 * The list's line: the last check-in while free ("Ready" says nothing there), the status while
 * locked in, and "can't be removed" after it for a computer installed for good.
 */
@Composable
fun listLine(row: ComputerRow, now: Long): String {
    val main = if (row.status == ComputerStatus.READY) {
        val ago = now - row.lastSeenAt
        if (ago < 60_000) stringResource(R.string.computer_checked_now)
        else stringResource(R.string.computer_checked_ago, formatDuration(ago))
    } else {
        statusLine(row, now)
    }
    return if (row.forced) "$main · ${stringResource(R.string.computer_cant_remove)}" else main
}

/** A site's first letter on a soft tile: the phone has no image loader, and needs none for this. */
@Composable
fun SiteTile(domain: String, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .size(20.dp)
            .background(ink.copy(alpha = 0.08f), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            domain.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = ink.copy(alpha = 0.6f),
        )
    }
}
