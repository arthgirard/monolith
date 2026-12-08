package com.monolith.app.ui.computers

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.ui.components.QuietLink
import com.monolith.app.ui.components.glass.GlassAlertDialog
import com.monolith.app.ui.components.glass.SceneScaffold

/**
 * Goes back the first time only. After an unlink, the refresh empties the row and the call
 * returns; both mean "done", and two pops would skip past the list.
 */
class LeaveOnce(private val onBack: () -> Unit) {
    private var left = false
    operator fun invoke() {
        if (left) return
        left = true
        onBack()
    }
}

/** One computer: how it's doing, and the quiet way to let it go once you're unlocked. */
@Composable
fun ComputerDetailScreen(
    id: String,
    onBack: () -> Unit,
    viewModel: ComputersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val row = state.computers.firstOrNull { it.id == id }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val leave = remember(onBack) { LeaveOnce(onBack) }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { error ->
            val text = when (error) {
                LeaderboardError.LOCKED_IN -> R.string.computers_error_locked
                LeaderboardError.NETWORK -> R.string.friends_error_network
                else -> R.string.friends_error_generic
            }
            snackbarHostState.showSnackbar(context.getString(text))
        }
    }

    // Gone (unlinked elsewhere, or just now): nothing left to show.
    LaunchedEffect(row == null, state.loaded) {
        if (state.loaded && row == null) leave()
    }
    if (row == null) return

    SceneScaffold(
        title = row.name,
        onBack = { leave() },
        subtitle = statusLine(row, state.now),
        snackbarHost = { MonolithSnackbarHost(snackbarHostState) },
    ) {
        if (row.forced) {
            Text(
                stringResource(R.string.computer_forced_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        if (state.canUnlink) {
            QuietLink(stringResource(R.string.computer_unlink), onClick = { confirming = true })
        } else {
            // Exits stay muted, and wait for the tag like every other way out.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.computer_unlink_locked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                )
            }
        }
    }

    if (confirming && state.canUnlink) {
        GlassAlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(row.name) },
            text = { Text(stringResource(R.string.computer_unlink_confirm, row.name)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; viewModel.unlink(id, onDone = { leave() }) }) {
                    Text(stringResource(R.string.computer_unlink_cta))
                }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
