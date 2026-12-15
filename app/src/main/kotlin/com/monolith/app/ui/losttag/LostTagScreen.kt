package com.monolith.app.ui.losttag

import android.content.ActivityNotFoundException
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.components.GroupLabel
import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.theme.mono
import com.monolith.app.util.formatDuration
import kotlinx.coroutines.delay

/**
 * Where someone who lost their tag finds a way out, gentlest first: the bypass while one is left,
 * safe mode, then the developer. Reached from Home while locked in and from Settings at any time,
 * so it can be read before it is needed.
 */
@Composable
fun LostTagScreen(
    onBack: () -> Unit,
    onOpenSafeMode: () -> Unit,
    viewModel: LostTagViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var confirmBypass by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is LostTagEvent.OpenMail -> try {
                    context.startActivity(event.mail.intent())
                } catch (e: ActivityNotFoundException) {
                    viewModel.mailUnavailable()
                }
                LostTagEvent.BypassStarted -> onBack()
            }
        }
    }

    SceneScaffold(title = stringResource(R.string.lost_tag_title), onBack = onBack) {
        val code = state.code
        if (code == null) {
            Text(
                stringResource(R.string.lost_tag_lede),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            GroupLabel(stringResource(R.string.lost_tag_group))
            SettingsGroup {
                if (state.bypassLeft) {
                    SettingsRow(
                        icon = MonolithIcons.Hourglass,
                        label = stringResource(R.string.lost_tag_bypass),
                        supporting = stringResource(R.string.lost_tag_bypass_sub),
                        onClick = { confirmBypass = true },
                    )
                    SettingsDivider()
                }
                SafeModeRow(onOpenSafeMode)
                SettingsDivider()
                SettingsRow(
                    icon = MonolithIcons.Mail,
                    label = stringResource(R.string.lost_tag_email),
                    supporting = stringResource(R.string.lost_tag_email_sub),
                    enabled = !state.busy,
                    onClick = viewModel::emailDeveloper,
                )
            }
            Problems(state)
            Text(
                stringResource(R.string.lost_tag_foot),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            WaitingCard(code, state.checkedAt)
            GroupLabel(stringResource(R.string.lost_tag_meanwhile))
            SettingsGroup {
                SafeModeRow(onOpenSafeMode)
                SettingsDivider()
                SettingsRow(
                    icon = MonolithIcons.Mail,
                    label = stringResource(R.string.lost_tag_email_again),
                    enabled = !state.busy,
                    onClick = viewModel::emailDeveloper,
                )
            }
            Problems(state)
        }
    }

    if (confirmBypass) {
        BypassConfirmDialog(
            onKeepGoing = { confirmBypass = false },
            onBypass = {
                confirmBypass = false
                viewModel.bypass()
            },
        )
    }
}

@Composable
private fun SafeModeRow(onOpenSafeMode: () -> Unit) {
    SettingsRow(
        icon = MonolithIcons.SafeMode,
        label = stringResource(R.string.lost_tag_safe_mode),
        supporting = stringResource(R.string.lost_tag_safe_mode_sub),
        onClick = onOpenSafeMode,
    )
}

/** Offline, or no mail app: one quiet line, never a colour. */
@Composable
private fun Problems(state: LostTagUiState) {
    val line = when {
        state.error -> stringResource(R.string.lost_tag_offline)
        state.noMail && state.code != null -> stringResource(R.string.lost_tag_no_mail, SUPPORT_ADDRESS, formatCode(state.code))
        else -> null
    } ?: return
    Text(
        line,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** The code waiting on the developer, and when the phone last asked. */
@Composable
private fun WaitingCard(code: String, checkedAt: Long?) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(stringResource(R.string.lost_tag_waiting), style = MaterialTheme.typography.bodyMedium, color = muted)
        Text(
            formatCode(code),
            style = MaterialTheme.typography.headlineMedium.mono(),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            if (checkedAt == null) stringResource(R.string.lost_tag_not_checked)
            else stringResource(R.string.lost_tag_checked, formatDuration(now - checkedAt)),
            style = MaterialTheme.typography.bodySmall.mono(),
            color = muted.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            stringResource(R.string.lost_tag_waiting_body),
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}
