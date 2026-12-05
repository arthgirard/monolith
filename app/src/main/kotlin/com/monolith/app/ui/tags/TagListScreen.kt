package com.monolith.app.ui.tags

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.components.glass.GlassAlertDialog
import com.monolith.app.ui.components.glass.GlassBottomSheet
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.nfclink.NfcLinkPurpose
import com.monolith.app.ui.theme.DisabledAlpha
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatSkeleton
import java.time.Instant
import java.time.ZoneId

/**
 * Every linked tag, and whether each carries this phone's data. Readable while Monolith is on;
 * every change waits until it's off, since a new tag would be a new way out.
 */
@Composable
fun TagListScreen(
    onBack: () -> Unit,
    onLink: (purpose: NfcLinkPurpose, uid: String?) -> Unit,
    viewModel: TagListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var unlinking by rememberSaveable { mutableStateOf<String?>(null) }
    // Locking in while the sheet is open closes it: nothing in it may change from then on.
    val open = selected?.takeUnless { state.locked }?.let { uid -> state.tags.firstOrNull { it.link.uid == uid } }

    SceneScaffold(
        title = stringResource(R.string.settings_tags),
        onBack = onBack,
        subtitle = stringResource(if (state.locked) R.string.tags_subtitle_locked else R.string.tags_subtitle),
        scrollable = false,
    ) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SettingsGroup {
                state.tags.forEach { row ->
                    TagRowItem(row, enabled = !state.locked, onClick = { selected = row.link.uid })
                    SettingsDivider()
                }
                SettingsRow(
                    icon = Icons.Filled.Add,
                    label = stringResource(R.string.tags_add),
                    enabled = !state.locked,
                    locked = state.locked,
                    onClick = { onLink(NfcLinkPurpose.ADD, null) },
                )
            }
            if (state.suggestSpare) {
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.tags_spare_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
    }

    open?.let { row ->
        TagSheet(
            row = row,
            canWriteCode = state.canWriteCode,
            onRename = { selected = null; renaming = row.link.uid },
            onMakeYours = { selected = null; onLink(NfcLinkPurpose.MAKE_YOURS, row.link.uid) },
            onRemoveData = { selected = null; onLink(NfcLinkPurpose.REMOVE_DATA, row.link.uid) },
            onUnlink = { selected = null; unlinking = row.link.uid },
            onDismiss = { selected = null },
        )
    }

    renaming?.let { uid ->
        val row = state.tags.firstOrNull { it.link.uid == uid }
        if (row == null || state.locked) {
            renaming = null
        } else {
            RenameDialog(
                current = row.link.name.orEmpty(),
                placeholder = tagDisplayName(row.link),
                onSave = { viewModel.rename(uid, it); renaming = null },
                onDismiss = { renaming = null },
            )
        }
    }

    unlinking?.let { uid ->
        val row = state.tags.firstOrNull { it.link.uid == uid }
        if (row == null || state.locked) {
            unlinking = null
        } else {
            GlassAlertDialog(
                onDismissRequest = { unlinking = null },
                title = { Text(tagDisplayName(row.link)) },
                text = { Text(stringResource(if (row.isYours) R.string.tag_unlink_confirm_yours else R.string.tag_unlink_confirm)) },
                confirmButton = {
                    TextButton(onClick = { viewModel.unlink(uid); unlinking = null }) {
                        Text(stringResource(R.string.tag_unlink))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { unlinking = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}

@Composable
private fun TagRowItem(row: TagRow, enabled: Boolean, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else DisabledAlpha
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Nfc,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                tagDisplayName(row.link),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            )
            Text(
                stringResource(R.string.tag_linked_on, linkedDate(row.link.linkedAtMillis)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
        Spacer(Modifier.width(8.dp))
        Pill(
            stringResource(
                when {
                    row.isOld -> R.string.tag_pill_old
                    row.isYours -> R.string.tag_pill_yours
                    else -> R.string.tag_pill_shared
                },
            ),
            strong = row.isYours,
            alpha = alpha,
        )
    }
}

/** A tag's kind, outlined; your own tags a shade brighter than shared ones. */
@Composable
private fun Pill(text: String, strong: Boolean, alpha: Float) {
    val base = MaterialTheme.colorScheme.onBackground
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = (if (strong) base else base.copy(alpha = 0.6f)).copy(alpha = alpha * if (strong) 1f else 0.6f),
        modifier = Modifier
            .border(1.dp, base.copy(alpha = (if (strong) 0.35f else 0.14f) * alpha), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagSheet(
    row: TagRow,
    canWriteCode: Boolean,
    onRename: () -> Unit,
    onMakeYours: () -> Unit,
    onRemoveData: () -> Unit,
    onUnlink: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(tagDisplayName(row.link), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(
                    when {
                        row.isOld -> R.string.tag_sheet_old
                        row.isYours -> R.string.tag_sheet_yours
                        else -> R.string.tag_sheet_shared
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            SheetAction(stringResource(R.string.tag_rename), onRename)
            if (row.canMakeYours && canWriteCode) {
                SettingsDivider(startInset = 0.dp)
                SheetAction(stringResource(R.string.tag_make_yours), onMakeYours)
            }
            if (row.isYours) {
                SettingsDivider(startInset = 0.dp)
                SheetAction(stringResource(R.string.tag_remove_data), onRemoveData)
            }
            SettingsDivider(startInset = 0.dp)
            SheetAction(stringResource(R.string.tag_unlink), onUnlink, muted = true)
        }
    }
}

@Composable
private fun SheetAction(label: String, onClick: () -> Unit, muted: Boolean = false) {
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp),
    )
}

@Composable
private fun RenameDialog(current: String, placeholder: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tag_rename)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(TAG_NAME_MAX_LENGTH) },
                    label = { Text(stringResource(R.string.tag_rename_hint)) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.trim() != current) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun linkedDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return formatSkeleton(date, "yMMMd", appLocale())
}

private const val TAG_NAME_MAX_LENGTH = 24
