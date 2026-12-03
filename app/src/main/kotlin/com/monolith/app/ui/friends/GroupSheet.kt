package com.monolith.app.ui.friends

import com.monolith.app.ui.components.glass.GlassAlertDialog
import com.monolith.app.ui.components.glass.GlassBottomSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.domain.model.GroupInfo
import com.monolith.app.domain.model.Identity
import com.monolith.app.domain.model.ShareSettings
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.theme.mono

/** Settings for the selected [group]. The member's own name lives in the app settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSheet(
    identity: Identity,
    group: GroupInfo,
    busy: Boolean,
    message: FriendsMessage?,
    onRenameGroup: (String) -> Unit,
    onShareChange: (ShareSettings) -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Leaving the last group deletes the member on the server, so it gets the stronger wording.
    val lastGroup = identity.groups.size <= 1
    var confirmLeave by rememberSaveable { mutableStateOf(false) }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            message?.let {
                Text(stringResource(it.text), color = MaterialTheme.colorScheme.error)
            }

            SectionHeader(stringResource(R.string.friends_section_group))
            InviteCodeCard(group.inviteCode)
            GroupNameField(group, busy, onRenameGroup)

            SectionHeader(stringResource(R.string.friends_share_heading_group))
            ShareToggles(group.share, busy = busy, failed = message != null, onChange = onShareChange)

            TextButton(
                onClick = { confirmLeave = true },
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(if (lastGroup) R.string.friends_leave else R.string.friends_leave_group))
            }
        }
    }

    if (confirmLeave) {
        GlassAlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = {
                Text(stringResource(if (lastGroup) R.string.friends_leave_confirm_title else R.string.friends_leave_group_confirm_title))
            },
            text = {
                Text(stringResource(if (lastGroup) R.string.friends_leave_confirm_body else R.string.friends_leave_group_confirm_body))
            },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; onLeave() }, enabled = !busy) { Text(stringResource(R.string.friends_leave_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun InviteCodeCard(inviteCode: String) {
    val context = LocalContext.current
    val copier = rememberInviteCopier()
    SettingsGroup {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.friends_invite_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(inviteCode, style = MaterialTheme.typography.headlineSmall.mono())
            }
            IconButton(onClick = { copier.copy(inviteCode) }) {
                Icon(
                    if (copier.copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(if (copier.copied) R.string.friends_copied else R.string.friends_copy),
                )
            }
            IconButton(onClick = { shareInvite(context, inviteCode) }) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.friends_invite_share))
            }
        }
    }
}

/** Only groups of three or more have a name; smaller ones go by who's in them. */
@Composable
private fun GroupNameField(group: GroupInfo, busy: Boolean, onSave: (String) -> Unit) {
    if (group.memberCount < 3) return
    var name by rememberSaveable(group.id) { mutableStateOf(group.name.orEmpty()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            label = { Text(stringResource(R.string.friends_group_name_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        // Empty is allowed: it clears the name and the group goes back to its members' names.
        OutlinedButton(
            onClick = { onSave(name) },
            enabled = !busy && name.trim() != group.name.orEmpty(),
        ) { Text(stringResource(R.string.friends_rename)) }
    }
}
