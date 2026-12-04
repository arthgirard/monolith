package com.monolith.app.ui.appselector

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.monolith.app.ui.components.glass.GlassButton
import com.monolith.app.ui.components.glass.GlassAlertDialog
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.monolith.app.ui.components.glass.SceneScaffold
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.domain.model.AppInfo
import com.monolith.app.ui.theme.MonolithButtonShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelectorScreen(
    onBack: () -> Unit,
    onContinue: (() -> Unit)? = null,
    onboardingStep: Pair<Int, Int>? = null,
    onboardingSubtitle: String? = null,
    viewModel: AppSelectorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDumbPhoneConfirm by remember { mutableStateOf(false) }

    SceneScaffold(
        title = stringResource(if (onboardingStep != null) R.string.onboarding_configuration_title else R.string.app_selector_title),
        onBack = onBack,
        subtitle = onboardingSubtitle,
        step = onboardingStep,
        scrollable = false,
        bottomBar = {
            if (onContinue != null) {
                GlassButton(
                    text = stringResource(R.string.onboarding_continue),
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                )
            }
        },
    ) {
        if (uiState.isLocked) {
            // A state, not an error: said in the page's own quiet voice, not the error container.
            Text(
                stringResource(R.string.app_selector_locked_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MonolithButtonShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        OutlinedTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.app_selector_search_hint)) },
            singleLine = true,
        )

        // Both bulk actions read the app list: run against the empty one still loading, select all
        // and dumb phone mode would each save an empty selection and wipe the block list. While
        // locked, "select all" can still add everything; dumb phone mode would unblock the
        // essentials, and "deselect all" unblocks everything, so both wait for the tag.
        val selectAllEnabled = !uiState.isLoading && !(uiState.isLocked && uiState.allSelected)
        val dumbPhoneEnabled = !uiState.isLocked && !uiState.isLoading
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                shape = MonolithButtonShape,
                onClick = viewModel::toggleSelectAll,
                enabled = selectAllEnabled,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (uiState.allSelected) R.string.deselect_all_cta else R.string.select_all_cta,
                    ),
                )
            }
            OutlinedButton(
                shape = MonolithButtonShape,
                onClick = { showDumbPhoneConfirm = true },
                enabled = dumbPhoneEnabled,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.dumb_phone_mode_cta))
            }
        }

        Spacer(Modifier.height(8.dp))

        // What was blocked when the list loaded leads it, so the apps you chose are the first thing
        // you see instead of five names scattered through a hundred. Taken once, not live: a row
        // that jumped between sections the moment it was ticked would slide out from under the finger.
        val pinned = remember(uiState.isLoading) { uiState.blockedPackages }
        val (blockedApps, otherApps) = uiState.filteredApps.partition { it.packageName in pinned }

        Crossfade(targetState = uiState.isLoading, modifier = Modifier.weight(1f), label = "apps") { loading ->
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (blockedApps.isNotEmpty()) {
                        item(key = "blocked-label") { SectionLabel(stringResource(R.string.app_selector_section_blocked, blockedApps.size)) }
                        items(blockedApps, key = { it.packageName }) { app ->
                            AppRow(
                                app = app,
                                isChecked = app.packageName in uiState.blockedPackages,
                                enabled = uiState.canToggle(app.packageName),
                                onToggle = { viewModel.toggleApp(app.packageName) },
                            )
                        }
                        if (otherApps.isNotEmpty()) {
                            item(key = "others-label") { SectionLabel(stringResource(R.string.app_selector_section_others)) }
                        }
                    }
                    items(otherApps, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            isChecked = app.packageName in uiState.blockedPackages,
                            enabled = uiState.canToggle(app.packageName),
                            onToggle = { viewModel.toggleApp(app.packageName) },
                        )
                    }
                }
            }
        }
    }

    if (showDumbPhoneConfirm) {
        GlassAlertDialog(
            onDismissRequest = { showDumbPhoneConfirm = false },
            title = { Text(stringResource(R.string.dumb_phone_mode_confirm_title)) },
            text = { Text(stringResource(R.string.dumb_phone_mode_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.applyDumbPhoneMode()
                    showDumbPhoneConfirm = false
                }) {
                    Text(stringResource(R.string.dumb_phone_mode_confirm_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDumbPhoneConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** A list section's name, in the type and spacing Settings uses for its group labels. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun AppRow(
    app: AppInfo,
    isChecked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val bitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }

    // The whole row is the target, not just the 48dp box at its end.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = isChecked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
        )
    }
}
