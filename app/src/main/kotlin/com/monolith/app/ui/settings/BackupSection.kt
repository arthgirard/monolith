package com.monolith.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.monolith.app.domain.model.TagCodeState
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.components.SettingsToggleRow
import com.monolith.app.ui.components.copySensitive
import com.monolith.app.ui.theme.mono
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatRelativeTime

/**
 * The encrypted backup: whether it runs, when it last did, the code that brings it back, and the
 * way in on a new phone. Restore follows the tag rule, since it replaces the blocked apps.
 */
@Composable
fun BackupSection(
    state: BackupUiState,
    isLocked: Boolean,
    onToggle: (Boolean) -> Unit,
    onRestore: () -> Unit,
    onSaveToTag: () -> Unit,
    /** Rows above the backup's own, inside the same group: the tag that carries its code. */
    leading: @Composable () -> Unit = {},
) {
    var showCode by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroup {
            leading()
            SettingsToggleRow(
                label = stringResource(R.string.backup_auto),
                checked = state.enabled,
                onCheckedChange = onToggle,
                enabled = !state.busy,
                icon = Icons.Filled.CloudUpload,
                // Under the label, where a toggle row keeps its explanation, so the caption lines
                // up with the label instead of hanging off the icon column on its own.
                supporting = if (state.enabled) backupCaption(state.lastBackupAt) else null,
            )
            state.recoveryCode?.let { code ->
                SettingsDivider()
                if (showCode) RecoveryCode(code) else SettingsRow(
                    icon = Icons.Filled.Key,
                    label = stringResource(R.string.backup_show_code),
                    onClick = { showCode = true },
                )
            }
            state.tagCode?.let { tagCode ->
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Filled.Contactless,
                    label = stringResource(R.string.backup_save_to_tag),
                    enabled = !isLocked,
                    locked = isLocked,
                    onClick = onSaveToTag,
                )
                Text(
                    stringResource(
                        when {
                            isLocked -> R.string.backup_restore_refused
                            tagCode == TagCodeState.STALE -> R.string.backup_tag_stale
                            else -> R.string.backup_tag_missing
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Under the row's label, past the icon column.
                    modifier = Modifier.padding(start = 36.dp, bottom = 16.dp),
                )
            }
            SettingsDivider()
            // Disabled the way Settings' other tag-only rows are: dimmed, with the lock.
            SettingsRow(
                icon = Icons.Filled.Restore,
                label = stringResource(R.string.backup_restore),
                enabled = !isLocked,
                locked = isLocked,
                onClick = onRestore,
            )
        }
        Text(
            stringResource(if (state.tagCarriesCode) R.string.backup_code_warning_tag else R.string.backup_code_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * "Last backed up 2 hours ago", all in the body face. The relative time is mostly words, and mono
 * spread them apart; Friends sets its synced-at time plain too.
 */
@Composable
private fun backupCaption(lastBackupAt: Long?): String {
    if (lastBackupAt == null) return stringResource(R.string.backup_never)
    val age = formatRelativeTime(lastBackupAt, System.currentTimeMillis(), appLocale())
    return stringResource(R.string.backup_last, age)
}

@Composable
private fun RecoveryCode(code: String) {
    val context = LocalContext.current
    val label = stringResource(R.string.friends_recovery_label)
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.friends_recovery_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(code, style = MaterialTheme.typography.bodyMedium.mono())
            }
            IconButton(onClick = { copySensitive(context, label, code) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.friends_copy))
            }
        }
    }
}
