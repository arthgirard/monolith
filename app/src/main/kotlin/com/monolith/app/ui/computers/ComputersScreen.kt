package com.monolith.app.ui.computers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.glass.SceneScaffold

/**
 * The computers that follow this phone's lock, the sites added on them, and the way to make the
 * extension hard to remove. Readable while locked in; unlinking waits for the tag.
 */
@Composable
fun ComputersScreen(
    onBack: () -> Unit,
    onOpenComputer: (id: String) -> Unit,
    onLink: () -> Unit,
    onInstallForGood: () -> Unit,
    viewModel: ComputersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    SceneScaffold(title = stringResource(R.string.settings_computers), onBack = onBack) {
        Text(
            stringResource(R.string.computers_explainer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )

        if (state.computers.isNotEmpty()) Label(stringResource(R.string.computers_linked))
        SettingsGroup {
            state.computers.forEach { row ->
                ComputerItem(row, state.now, onClick = { onOpenComputer(row.id) })
                SettingsDivider()
            }
            // Cobalt: the one thing to do here.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onLink)
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Text(
                    stringResource(R.string.computers_link),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        if (state.extraSites.isNotEmpty()) {
            Label(stringResource(R.string.computers_sites))
            SettingsGroup {
                state.extraSites.forEachIndexed { i, domain ->
                    if (i > 0) SettingsDivider()
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        SiteTile(domain)
                        Spacer(Modifier.width(16.dp))
                        Text(domain, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Text(
                stringResource(R.string.computers_sites_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (state.computers.isNotEmpty()) {
            Label(stringResource(R.string.computers_harder))
            TwoLineRow(
                icon = { Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                title = stringResource(R.string.computers_install),
                line = stringResource(R.string.computers_install_hint),
                onClick = onInstallForGood,
            )
        }
    }
}

@Composable
private fun ComputerItem(row: ComputerRow, now: Long, onClick: () -> Unit) {
    TwoLineRow(
        icon = { Icon(Icons.Outlined.Computer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        title = row.name,
        line = listLine(row, now),
        onClick = onClick,
    )
}

@Composable
internal fun TwoLineRow(icon: @Composable () -> Unit, title: String, line: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}
