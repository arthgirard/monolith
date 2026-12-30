package com.monolith.app.ui.settings

import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.widget.TimeSavedWidgetRefresher
import com.monolith.app.ui.components.glass.GlassAlertDialog
import java.time.ZonedDateTime
import com.monolith.app.util.formatNextFire
import com.monolith.app.util.appLocale
import com.monolith.app.domain.model.earliestNextFire
import com.monolith.app.BuildConfig
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.height
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.monolith.app.ui.components.glass.SceneScaffold
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.domain.model.AppLanguage
import com.monolith.app.domain.model.DISPLAY_NAME_MAX_LENGTH
import com.monolith.app.domain.model.isValidDisplayName
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.GroupLabel
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.strictness.labelRes
import com.monolith.app.ui.losttag.LostTagConfirmDialog
import com.monolith.app.ui.losttag.asksBeforeLostTag
import com.monolith.app.ui.update.UpdateDialogs
import com.monolith.app.ui.update.UpdateUiState
import com.monolith.app.util.AppLocale
import com.monolith.app.util.formatLimit
import kotlinx.coroutines.launch

/**
 * The settings that are about Monolith itself rather than about what it blocks. Two of them
 * decide how hard it is to get out, so they follow the tag rule; the language and the update
 * check don't, and stay live either way.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEditStrictness: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPeople: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenComputers: () -> Unit,
    onOpenLostTag: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val backupState by viewModel.backupState.collectAsState()
    val displayName by viewModel.displayName.collectAsState()
    val nameBusy by viewModel.nameBusy.collectAsState()
    val computerCount by viewModel.computerCount.collectAsState()
    val screenTime by viewModel.screenTime.collectAsState()
    val screenTimeToday by viewModel.screenTimeToday.collectAsState()
    var showScreenTime by rememberSaveable { mutableStateOf(false) }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showRestore by rememberSaveable { mutableStateOf(false) }
    var showLostTagConfirm by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    // Read rather than collected: below API 33 the choice lives in SharedPreferences, and either
    // way the activity is recreated the moment it changes, which re-reads this.
    val language = remember(context) { AppLocale.selected(context) }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { error ->
            val text = if (error == LeaderboardError.NETWORK) R.string.friends_error_network else R.string.friends_error_generic
            snackbarHostState.showSnackbar(context.getString(text))
        }
    }

    LaunchedEffect(updateState) {
        when (val state = updateState) {
            UpdateUiState.UpToDate -> {
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.update_up_to_date)) }
                viewModel.dismissUpdateDialog()
            }
            // A failed download keeps its retry dialog; only a failed check goes to the snackbar.
            is UpdateUiState.Failed -> if (state.update == null) {
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.update_check_failed, state.message))
                }
                viewModel.dismissUpdateDialog()
            }
            else -> Unit
        }
    }

    SceneScaffold(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
        snackbarHost = { MonolithSnackbarHost(snackbarHostState) },
    ) {
        val summary = viewModel.summary.collectAsState().value
        val locale = appLocale()

        GroupLabel(stringResource(R.string.settings_group_lock), first = true)
        SettingsGroup {
            SettingsRow(
                icon = MonolithIcons.Apps,
                label = stringResource(R.string.manage_apps_cta),
                value = summary?.let { pluralStringResource(R.plurals.settings_apps_count, it.blockedCount, it.blockedCount) },
                locked = summary?.showsLock(SettingsEntry.BLOCKED_APPS) == true,
                onClick = onOpenApps,
            )
            SettingsDivider()
            // Beside the apps: it's about what closes, on the computer too.
            SettingsRow(
                icon = MonolithIcons.Computer,
                label = stringResource(R.string.settings_computers),
                value = computerCount.takeIf { it > 0 }?.toString(),
                onClick = onOpenComputers,
            )
            SettingsDivider()
            SettingsRow(
                icon = MonolithIcons.People,
                label = stringResource(R.string.manage_important_people_cta),
                value = summary?.peopleCount?.toString(),
                onClick = onOpenPeople,
            )
            SettingsDivider()
            SettingsRow(
                icon = MonolithIcons.Schedule,
                label = stringResource(R.string.schedules_cta),
                value = summary?.let { scheduleValue(it, locale) },
                // A schedule is a lock that arrives on its own; without a tag it would
                // arrive with nothing to open it, so the row waits for one.
                enabled = (summary?.tagCount ?: 0) > 0,
                onClick = onOpenSchedules,
            )
            SettingsDivider()
            // Never locked: it only ever asks, and closes nothing.
            SettingsRow(
                icon = MonolithIcons.Hourglass,
                label = stringResource(R.string.screen_time_title),
                value = screenTime?.let {
                    if (it.enabled) formatLimit(it.limitMinutes) else stringResource(R.string.screen_time_off)
                },
                onClick = { showScreenTime = true },
            )
            SettingsDivider()
            SettingsRow(
                icon = MonolithIcons.Lock,
                label = stringResource(R.string.strictness_title),
                value = stringResource(uiState.strictness.labelRes),
                enabled = !uiState.isLocked,
                locked = summary?.showsLock(SettingsEntry.STRICTNESS) == true,
                onClick = onEditStrictness,
            )
        }

        // One section for the tag and the backup it carries: a header holding a single row, then
        // a second header for the rest, read as two things that are really one.
        GroupLabel(stringResource(R.string.settings_group_tag))
        BackupSection(
            state = backupState,
            isLocked = uiState.isLocked,
            onToggle = viewModel::setBackupEnabled,
            onRestore = { showRestore = true },
            leading = {
                // Open while Monolith is on, like the block list: the list can be read, and every
                // change inside it is what stays locked.
                SettingsRow(
                    icon = MonolithIcons.Tag,
                    label = stringResource(R.string.settings_tags),
                    value = uiState.linkedTags.size.takeIf { it > 0 }?.toString()
                        ?: stringResource(R.string.settings_tag_not_linked),
                    onClick = onOpenTags,
                )
                SettingsDivider()
            },
            trailing = {
                SettingsDivider()
                // Never locked: it is the way out for someone whose tag is gone.
                SettingsRow(
                    icon = MonolithIcons.LifeRing,
                    label = stringResource(R.string.settings_lost_tag),
                    onClick = {
                        if (asksBeforeLostTag(uiState.strictness)) showLostTagConfirm = true else onOpenLostTag()
                    },
                )
            },
        )

        GroupLabel(stringResource(R.string.settings_group_app))
        SettingsGroup {
            // Not behind the tag: it only changes what friends see.
            SettingsRow(
                icon = MonolithIcons.Person,
                label = stringResource(R.string.settings_name),
                value = displayName.ifEmpty { stringResource(R.string.settings_name_unset) },
                onClick = { showNameDialog = true },
            )
            SettingsDivider()
            SettingsRow(
                icon = MonolithIcons.Language,
                label = stringResource(R.string.settings_language),
                value = language?.displayName ?: stringResource(R.string.settings_language_system),
                onClick = { showLanguagePicker = true },
            )
            SettingsDivider()
            SettingsRow(
                icon = MonolithIcons.Update,
                label = stringResource(R.string.update_check_cta),
                value = BuildConfig.VERSION_NAME,
                onClick = viewModel::checkForUpdates,
            )
        }

        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(R.string.copyright_notice),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }

    if (showLostTagConfirm) {
        LostTagConfirmDialog(
            onKeep = { showLostTagConfirm = false },
            onContinue = {
                showLostTagConfirm = false
                onOpenLostTag()
            },
        )
    }
    if (showRestore) {
        RestoreDialog(onDismiss = { showRestore = false })
    }

    val screenTimeNow = screenTime
    if (showScreenTime && screenTimeNow != null) {
        LaunchedEffect(Unit) { viewModel.readScreenTime() }
        ScreenTimeDialog(
            current = screenTimeNow,
            todayMillis = screenTimeToday,
            onSave = {
                viewModel.saveScreenTime(it)
                showScreenTime = false
            },
            onDismiss = { showScreenTime = false },
        )
    }

    if (showNameDialog) {
        NameDialog(
            current = displayName,
            busy = nameBusy,
            onSave = { name -> viewModel.setDisplayName(name, onSaved = { showNameDialog = false }) },
            onDismiss = { showNameDialog = false },
        )
    }

    if (showLanguagePicker) {
        LanguagePicker(
            selected = language,
            onSelect = { picked ->
                showLanguagePicker = false
                if (picked == language) return@LanguagePicker
                AppLocale.select(context, picked)
                // The widget is drawn outside the app and keeps its words until its next update.
                TimeSavedWidgetRefresher.refresh(context.applicationContext)
                // From API 33 the platform recreates the visible activities itself once the
                // per-app locale is set; below it, nothing does.
                if (AppLocale.needsManualRecreate) activity?.recreate()
            },
            onDismiss = { showLanguagePicker = false },
        )
    }

    UpdateDialogs(
        state = updateState,
        onDownload = viewModel::startDownload,
        onLater = viewModel::dismissUpdateDialog,
        onDismiss = viewModel::dismissUpdateDialog,
        onResume = viewModel::onUpdateResume,
    )
}

@Composable
private fun NameDialog(
    current: String,
    busy: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(current) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.name_caption),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(DISPLAY_NAME_MAX_LENGTH) },
                    label = { Text(stringResource(R.string.friends_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name) },
                enabled = !busy && isValidDisplayName(name) && name.trim() != current,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

/**
 * The language list. Every entry is written in its own language, including the app's own English,
 * so it stays readable from inside a language the reader can't -- which is the state anyone
 * opening this dialog a second time is most likely in.
 */
@Composable
private fun LanguagePicker(
    selected: AppLanguage?,
    onSelect: (AppLanguage?) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LanguageOption(
                    label = stringResource(R.string.settings_language_system),
                    selected = selected == null,
                    onClick = { onSelect(null) },
                )
                AppLanguage.entries.forEach { language ->
                    LanguageOption(
                        label = language.displayName,
                        selected = language == selected,
                        onClick = { onSelect(language) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (selected) MonolithIcons.Selected else MonolithIcons.Unselected,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The Activity behind a Compose context, which recreate() needs and LocalContext doesn't promise. */
private fun Context.findActivity(): Activity? = generateSequence(this) {
    (it as? ContextWrapper)?.baseContext
}.filterIsInstance<Activity>().firstOrNull()

/** The next time a schedule locks in, else how many there are, else none. */
@Composable
private fun scheduleValue(summary: SettingsSummary, locale: java.util.Locale): String {
    val next = summary.schedules.earliestNextFire(ZonedDateTime.now())
    return when {
        next != null -> formatNextFire(next, locale)
        summary.schedules.isNotEmpty() -> summary.schedules.size.toString()
        else -> stringResource(R.string.settings_schedules_none)
    }
}
