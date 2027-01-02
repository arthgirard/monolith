package com.monolith.app.ui.alerts

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.monolith.app.R
import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.components.SettingsToggleRow
import com.monolith.app.ui.components.glass.OptionPicker
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.theme.DisabledAlpha
import com.monolith.app.ui.theme.mono
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatLimit

/** The screen's side margin. */
private val PageMargin = 24.dp

/**
 * Everything Monolith asks by itself. The break reminder has the sky: its switch, and its limit as
 * a stone standing on the page's own horizon, with the day so far walking up to it. Under the
 * ground line, how it repeats and what it counts. The suggestion of apps to block stands apart.
 * Kept as it is changed.
 */
@Composable
fun AlertsScreen(
    onBack: () -> Unit,
    onOpenApps: () -> Unit,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val todayApps by viewModel.todayApps.collectAsState()
    val showsHint by viewModel.showsHint.collectAsState()
    var picksRemindAgain by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.refreshWhileVisible() }
    }

    val state = uiState
    SceneScaffold(
        title = stringResource(R.string.alerts_title),
        onBack = onBack,
        scene = {
            if (state != null) {
                Box(Modifier.padding(horizontal = PageMargin)) {
                    SettingsToggleRow(
                        label = stringResource(R.string.screen_time_title),
                        checked = state.settings.enabled,
                        onCheckedChange = viewModel::setEnabled,
                        supporting = sentence(state.note),
                        // It changes as the stone moves; the stone mustn't move for that.
                        supportingMinLines = 2,
                    )
                }
                LimitHorizon(
                    limitMinutes = state.settings.limitMinutes,
                    todayMillis = state.todayMillis,
                    enabled = state.settings.enabled,
                    showsHint = showsHint,
                    onHintShown = viewModel::onHintShown,
                    onMove = viewModel::moveLimit,
                    onDone = viewModel::save,
                    modifier = Modifier.alpha(if (state.settings.enabled) 1f else DisabledAlpha),
                )
            }
        },
        sceneFoot = HoursHeight,
    ) {
        if (state == null) return@SceneScaffold

        SettingsRow(
            icon = MonolithIcons.Restore,
            label = stringResource(R.string.remind_again_title),
            value = remindAgainLabel(state.settings.remindAgain),
            enabled = state.settings.enabled,
            onClick = { picksRemindAgain = true },
        )
        SettingsDivider(startInset = 0.dp)

        if (state.todayMillis != null && state.blockedCount > 0) {
            Today(state.todayMillis, todayApps)
        }
        SettingsRow(
            icon = MonolithIcons.Apps,
            label = stringResource(if (state.blockedCount > 0) R.string.manage_apps_cta else R.string.alerts_choose_apps),
            value = state.blockedCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_apps_count, it, it) },
            locked = state.monolithOn,
            onClick = onOpenApps,
        )
        SettingsDivider(startInset = 0.dp)

        // Another alert altogether, so it keeps its distance.
        Spacer(Modifier.height(16.dp))
        SettingsToggleRow(
            label = stringResource(R.string.suggest_title),
            checked = state.settings.suggestApps,
            onCheckedChange = viewModel::setSuggestApps,
            supporting = stringResource(R.string.suggest_supporting),
        )
    }

    if (picksRemindAgain && state != null) {
        OptionPicker(
            title = stringResource(R.string.remind_again_title),
            supporting = stringResource(R.string.remind_again_supporting),
            options = RemindAgain.entries,
            selected = state.settings.remindAgain,
            label = { remindAgainLabel(it) },
            onSelect = {
                picksRemindAgain = false
                viewModel.setRemindAgain(it)
            },
            onDismiss = { picksRemindAgain = false },
        )
    }
}

@Composable
private fun sentence(note: BreakNote): String = when (note) {
    BreakNote.Off -> stringResource(R.string.screen_time_says_off)
    BreakNote.NothingBlocked -> stringResource(R.string.screen_time_says_nothing_blocked)
    is BreakNote.At -> stringResource(R.string.screen_time_says_next, formatLimit(note.minutes))
    is BreakNote.AgainAt -> stringResource(R.string.screen_time_says_again, formatLimit(note.minutes))
    BreakNote.Tomorrow -> stringResource(R.string.screen_time_says_tomorrow)
    BreakNote.Waiting -> stringResource(R.string.screen_time_says_waiting)
}

@Composable
private fun remindAgainLabel(remindAgain: RemindAgain): String = stringResource(
    when (remindAgain) {
        RemindAgain.OFF -> R.string.screen_time_off
        RemindAgain.HALF_HOUR -> R.string.remind_again_half_hour
        RemindAgain.HOUR -> R.string.remind_again_hour
    },
)

/** The day on blocked apps, marked with a piece of the horizon's own line, and what it went to. */
@Composable
private fun Today(totalMillis: Long, apps: TodayApps) {
    val line = MaterialTheme.colorScheme.tertiary
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(width = 12.dp, height = 3.dp).background(line))
            Text(
                stringResource(R.string.time_saved_today),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            Text(
                formatDuration(totalMillis),
                style = MaterialTheme.typography.bodyLarge.mono(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(4.dp))
        // Against the longest row, which the others together may well be.
        val longest = maxOf(apps.top.firstOrNull()?.millis ?: 0L, apps.othersMillis).toFloat()
        apps.top.forEach { app ->
            TodayRow(app.label, app.millis, share = app.millis / longest) {
                val icon = remember(app.icon) { app.icon?.asImageBitmap() }
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            }
        }
        if (apps.othersMillis > 0) {
            TodayRow(stringResource(R.string.alerts_others), apps.othersMillis, share = apps.othersMillis / longest) {
                Icon(MonolithIcons.More, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TodayRow(label: String, millis: Long, share: Float, icon: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(24.dp)) { icon() }
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(92.dp),
        )
        Box(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).height(3.dp).background(MaterialTheme.colorScheme.tertiary))
        }
        Text(
            formatDuration(millis),
            style = MaterialTheme.typography.bodyMedium.mono(),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 56.dp),
        )
    }
}
