package com.monolith.app.ui.losttag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.components.QuietLink
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.theme.mono

private data class Step(val label: Int, val sub: Int)

private val MostPhones = listOf(
    Step(R.string.safe_mode_most_1, R.string.safe_mode_most_1_sub),
    Step(R.string.safe_mode_most_2, R.string.safe_mode_most_2_sub),
)
private val Samsung = listOf(
    Step(R.string.safe_mode_samsung_1, R.string.safe_mode_samsung_1_sub),
    Step(R.string.safe_mode_samsung_2, R.string.safe_mode_samsung_2_sub),
)
private val Finish = listOf(
    Step(R.string.safe_mode_remove, R.string.safe_mode_remove_sub),
    Step(R.string.safe_mode_restart, R.string.safe_mode_restart_sub),
)

/** Safe mode starts the phone without Monolith's service, so the guard is down and it can be removed. */
@Composable
fun SafeModeScreen(onBack: () -> Unit) {
    var samsung by rememberSaveable { mutableStateOf(false) }
    var computer by rememberSaveable { mutableStateOf(false) }

    SceneScaffold(title = stringResource(R.string.safe_mode_title), onBack = onBack) {
        Text(
            stringResource(R.string.safe_mode_lede),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)) {
            Chip(stringResource(R.string.safe_mode_most), selected = !samsung) { samsung = false }
            Chip(stringResource(R.string.safe_mode_samsung), selected = samsung) { samsung = true }
        }
        val steps = (if (samsung) Samsung else MostPhones) + Finish
        steps.forEachIndexed { i, step ->
            if (i > 0) SettingsDivider()
            StepRow(i + 1, stringResource(step.label), stringResource(step.sub))
        }
        Text(
            stringResource(R.string.safe_mode_foot),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
        QuietLink(stringResource(R.string.safe_mode_computer), onClick = { computer = !computer }, modifier = Modifier.padding(top = 8.dp))
        if (computer) {
            StepRow(1, stringResource(R.string.safe_mode_computer_1), stringResource(R.string.safe_mode_computer_1_sub))
            SettingsDivider()
            StepRow(2, stringResource(R.string.safe_mode_computer_2), "adb uninstall com.monolith.app", subMono = true)
        }
    }
}

/** The schedule's day chips: the chosen one filled with the light, the other an outline. */
@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondary,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = MaterialTheme.colorScheme.secondary,
        ),
    )
}

@Composable
private fun StepRow(number: Int, label: String, sub: String, subMono: Boolean = false) {
    Row(Modifier.padding(vertical = 14.dp)) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.titleMedium.mono(),
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                sub,
                style = if (subMono) MaterialTheme.typography.bodyMedium.mono() else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
