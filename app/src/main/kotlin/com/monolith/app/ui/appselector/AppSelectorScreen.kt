package com.monolith.app.ui.appselector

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
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                Button(
                    shape = MonolithButtonShape,
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
                ) {
                    Text(stringResource(R.string.onboarding_continue))
                }
            }
        },
    ) {
        if (uiState.isLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(MaterialTheme.colorScheme.errorContainer, MonolithButtonShape)
                    .padding(12.dp),
            ) {
                Text(
                    stringResource(R.string.app_selector_locked_banner),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        OutlinedTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.app_selector_search_hint)) },
            singleLine = true,
            enabled = !uiState.isLocked,
        )

        // Both bulk actions read the app list: run against the empty one still loading, select all
        // and dumb phone mode would each save an empty selection and wipe the block list.
        val bulkEnabled = !uiState.isLocked && !uiState.isLoading
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                shape = MonolithButtonShape,
                onClick = viewModel::toggleSelectAll,
                enabled = bulkEnabled,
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
                enabled = bulkEnabled,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.dumb_phone_mode_cta))
            }
        }

        Spacer(Modifier.height(8.dp))

        Crossfade(targetState = uiState.isLoading, modifier = Modifier.weight(1f), label = "apps") { loading ->
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(uiState.filteredApps, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            isChecked = app.packageName in uiState.blockedPackages,
                            enabled = !uiState.isLocked,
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

@Composable
private fun AppRow(
    app: AppInfo,
    isChecked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val bitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = isChecked,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
        )
    }
}
