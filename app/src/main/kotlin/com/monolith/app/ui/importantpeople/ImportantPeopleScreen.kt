package com.monolith.app.ui.importantpeople

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.monolith.app.ui.components.glass.GlassFab
import com.monolith.app.ui.components.EmptyState
import com.monolith.app.ui.components.glass.GlassAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.monolith.app.ui.components.glass.SceneScaffold
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.domain.model.AppInfo
import com.monolith.app.domain.model.ImportantPerson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportantPeopleScreen(
    onBack: () -> Unit,
    viewModel: ImportantPeopleViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var personBeingEdited by remember { mutableStateOf<ImportantPerson?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.errors.collect { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }

    SceneScaffold(
        title = stringResource(R.string.important_people_title),
        onBack = onBack,
        subtitle = stringResource(R.string.important_people_subtitle),
        scrollable = false,
        snackbarHost = { MonolithSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // Held back until the apps resolve: opened any sooner, the dialog's picker would be empty.
            AnimatedVisibility(visible = !uiState.isLoading && uiState.people.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                GlassFab(
                    icon = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.important_people_add_cta),
                    onClick = { showAddDialog = true },
                )
            }
        },
    ) {
        // Rows wait for the installed apps: drawn before them, each one would show a bare package
        // name and no icon, then jump once the labels arrive.
        Crossfade(targetState = uiState.isLoading, modifier = Modifier.weight(1f), label = "people") { loading ->
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (uiState.people.isEmpty()) {
                        EmptyState(
                            text = stringResource(R.string.important_people_empty),
                            action = stringResource(R.string.important_people_add_title),
                            onAction = { showAddDialog = true },
                        )
                    }

                    LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(uiState.people, key = { it.packageName + it.name + it.handle }) { person ->
                            val app = uiState.installedApps.firstOrNull { it.packageName == person.packageName }
                            PersonRow(
                                person = person,
                                app = app,
                                isAppBlocked = person.packageName in uiState.blockedPackages,
                                onEdit = { personBeingEdited = person },
                                onRemove = { viewModel.removePerson(person) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        PersonDialog(
            apps = uiState.blockableApps,
            editing = null,
            editingApp = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { packageName, name, handle ->
                viewModel.addPerson(packageName, name, handle)
                showAddDialog = false
            },
        )
    }

    personBeingEdited?.let { person ->
        PersonDialog(
            apps = uiState.blockableApps,
            editing = person,
            // Looked up in the full installed list, not the blockable one: an entry whose app has
            // since been dropped from the block list still shows which app it was made against.
            editingApp = uiState.installedApps.firstOrNull { it.packageName == person.packageName },
            onDismiss = { personBeingEdited = null },
            onConfirm = { packageName, name, handle ->
                viewModel.updatePerson(person, packageName, name, handle)
                personBeingEdited = null
            },
        )
    }
}

@Composable
private fun PersonRow(
    person: ImportantPerson,
    app: AppInfo?,
    isAppBlocked: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val contentAlpha = if (isAppBlocked) 1f else 0.4f

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (app != null) {
            val bitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                alpha = contentAlpha,
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = listOfNotNull(person.name, person.handle?.let { "@$it" }).joinToString("  •  "),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            )
            Text(
                text = (app?.label ?: person.packageName).let { label ->
                    if (isAppBlocked) label else stringResource(R.string.important_people_not_blocked, label)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            )
        }
        // Muted outlines, like every other icon on a list row: two solid black glyphs on each row
        // outweighed the name they belong to.
        val actionTint = MaterialTheme.colorScheme.onSurfaceVariant
        Row {
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.important_people_edit_cta), tint = actionTint)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.important_people_remove_cta), tint = actionTint)
            }
        }
    }
}

/**
 * Add and edit share one dialog: the fields are identical, and [editing] only decides what it is
 * seeded with and what the wording says. [editingApp] is the entry's app resolved against every
 * installed app, so an entry made against an app that has since left the block list still opens
 * showing that app rather than an empty picker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonDialog(
    apps: List<AppInfo>,
    editing: ImportantPerson?,
    editingApp: AppInfo?,
    onDismiss: () -> Unit,
    onConfirm: (packageName: String, name: String?, handle: String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf(editingApp) }
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var handle by remember { mutableStateOf(editing?.handle.orEmpty()) }

    // An entry whose app is no longer installed keeps working off its stored package name: the
    // picker can't resolve a label for it, but nothing here needs one to save a corrected handle.
    val packageName = selectedApp?.packageName ?: editing?.packageName
    val canConfirm = packageName != null && (name.isNotBlank() || handle.isNotBlank())

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editing != null) {
                        R.string.important_people_edit_title
                    } else {
                        R.string.important_people_add_title
                    },
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedApp?.label ?: editing?.packageName.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.important_people_app_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        apps.forEach { app ->
                            DropdownMenuItem(
                                text = { Text(app.label) },
                                onClick = {
                                    selectedApp = app
                                    expanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.important_people_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.removePrefix("@") },
                    label = { Text(stringResource(R.string.important_people_handle_label)) },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.important_people_field_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canConfirm,
                onClick = { onConfirm(packageName!!, name.ifBlank { null }, handle.ifBlank { null }) },
            ) {
                Text(
                    stringResource(
                        if (editing != null) {
                            R.string.important_people_save_cta
                        } else {
                            R.string.important_people_add_cta
                        },
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
