package com.monolith.app.ui.nfclink

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.components.QuietLink
import com.monolith.app.ui.components.glass.GlassAlertDialog
import com.monolith.app.ui.components.glass.GlassButton
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.tags.RestoredTagsList
import com.monolith.app.util.formatDateTime

/**
 * Links a tag, or changes what one carries. Every write takes the tag against the phone, so a
 * choice that writes (making a tag yours) asks for it again rather than guessing it's still there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcLinkScreen(
    onBack: () -> Unit,
    purpose: NfcLinkPurpose = NfcLinkPurpose.ADD,
    tagUid: String? = null,
    onboardingStep: Pair<Int, Int>? = null,
    onboardingSubtitle: String? = null,
    onSkip: (() -> Unit)? = null,
    onLinked: (() -> Unit)? = null,
    offersRestore: Boolean = false,
    onRestored: (() -> Unit)? = null,
    viewModel: NfcLinkViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsState()
    var confirmFresh by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.begin(purpose, tagUid, offersRestore) }
    LaunchedEffect(status) {
        val restored = status as? NfcLinkStatus.Restored ?: return@LaunchedEffect
        // A backup brings the whole setup back; friends alone still need it walked through.
        if (restored.hasBackup) onRestored?.invoke() else onLinked?.invoke()
        viewModel.restoreHandled()
    }
    val done = onLinked ?: onBack

    SceneScaffold(
        title = stringResource(
            when {
                onboardingStep != null -> R.string.onboarding_configuration_title
                purpose == NfcLinkPurpose.ADD -> R.string.nfc_link_add_title
                else -> R.string.settings_tags
            },
        ),
        onBack = onBack,
        subtitle = onboardingSubtitle,
        step = onboardingStep,
        scrollable = false,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (val current = status) {
                    NfcLinkStatus.NfcUnsupported -> Body(stringResource(R.string.nfc_not_supported))

                    NfcLinkStatus.WaitingForTap -> HoldTag(stringResource(R.string.nfc_link_instructions))
                    NfcLinkStatus.HoldAgainToMakeYours -> HoldTag(stringResource(R.string.tag_hold_again_yours))
                    NfcLinkStatus.HoldToRemoveData -> HoldTag(stringResource(R.string.tag_hold_remove))
                    is NfcLinkStatus.WrongTag -> HoldTag(stringResource(R.string.tag_wrong))

                    NfcLinkStatus.Writing -> Busy(stringResource(R.string.nfc_link_writing))
                    NfcLinkStatus.Checking -> Busy(stringResource(R.string.tag_restore_checking))
                    NfcLinkStatus.Restoring, is NfcLinkStatus.Restored -> Busy(stringResource(R.string.tag_restore_restoring))

                    is NfcLinkStatus.Linked -> {
                        Title(stringResource(R.string.tag_linked))
                        val note = when {
                            current.askYourData -> R.string.tag_ask_your_data
                            current.carriesYourData -> R.string.nfc_link_carries_code
                            current.uidOnly -> R.string.tag_uid_only_shared
                            else -> null
                        }
                        note?.let { Note(stringResource(it)) }
                        Spacer(Modifier.height(24.dp))
                        if (current.askYourData) {
                            GlassButton(text = stringResource(R.string.tag_link_my_data), onClick = viewModel::linkToMyData, modifier = Modifier.fillMaxWidth())
                            TextButton(onClick = viewModel::keepShared, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.tag_keep_shared))
                            }
                        } else {
                            GlassButton(text = stringResource(R.string.onboarding_continue), onClick = done, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    is NfcLinkStatus.SomeonesData -> {
                        Title(stringResource(R.string.tag_someones_title))
                        Note(stringResource(R.string.tag_someones_body))
                        Spacer(Modifier.height(24.dp))
                        // Sharing is the bright choice: it writes nothing and takes nothing from them.
                        GlassButton(text = stringResource(R.string.tag_use_shared), onClick = viewModel::useAsShared, modifier = Modifier.fillMaxWidth())
                        if (current.canMakeYours) QuietLink(stringResource(R.string.tag_make_yours), onClick = viewModel::makeYours)
                    }

                    NfcLinkStatus.TooSmall -> Finished(stringResource(R.string.tag_too_small), done)
                    NfcLinkStatus.DataRemoved -> Finished(stringResource(R.string.tag_data_removed), done)

                    is NfcLinkStatus.OfferRestore -> {
                        val context = LocalContext.current
                        Title(stringResource(R.string.tag_restore_title))
                        Note(
                            if (current.hasBackup) {
                                stringResource(R.string.tag_restore_body, current.backupAt?.let { formatDateTime(context, it) }.orEmpty())
                            } else {
                                stringResource(R.string.tag_restore_friends_body)
                            },
                        )
                        Note(stringResource(R.string.tag_restore_not_yours))
                        Spacer(Modifier.height(24.dp))
                        GlassButton(text = stringResource(R.string.tag_restore_cta), onClick = viewModel::restore, modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = viewModel::useAsShared, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.tag_not_mine))
                        }
                        QuietLink(stringResource(R.string.tag_start_fresh_mine), onClick = viewModel::makeYours)
                    }

                    is NfcLinkStatus.ReviewTags -> {
                        Title(stringResource(R.string.tags_restored_title))
                        Note(stringResource(R.string.tags_restored_body))
                        Spacer(Modifier.height(16.dp))
                        RestoredTagsList(current.tags, onRemove = viewModel::removeRestoredTag)
                        Spacer(Modifier.height(24.dp))
                        GlassButton(text = stringResource(R.string.onboarding_continue), onClick = viewModel::restoredTagsReviewed, modifier = Modifier.fillMaxWidth())
                    }

                    NfcLinkStatus.CheckFailed -> {
                        Body(stringResource(R.string.tag_check_failed))
                        Spacer(Modifier.height(16.dp))
                        GlassButton(text = stringResource(R.string.tag_try_again), onClick = viewModel::tryAgain)
                        // The code on the tag could not be checked: overwriting it may lose the only way back.
                        TextButton(onClick = { confirmFresh = true }) {
                            Text(stringResource(R.string.tag_start_fresh))
                        }
                    }

                    NfcLinkStatus.Unreadable -> {
                        Body(stringResource(R.string.backup_restore_unreadable))
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = viewModel::makeYours) {
                            Text(stringResource(R.string.tag_start_fresh))
                        }
                    }

                    NfcLinkStatus.Locked -> Body(stringResource(R.string.nfc_link_locked), error = true)

                    NfcLinkStatus.Error -> {
                        Body(stringResource(R.string.nfc_link_error), error = true)
                        Spacer(Modifier.height(16.dp))
                        GlassButton(text = stringResource(R.string.cancel), onClick = viewModel::retry)
                    }
                }
            }
        }

        val settled = status is NfcLinkStatus.Linked || status is NfcLinkStatus.Restored ||
            status is NfcLinkStatus.ReviewTags || status == NfcLinkStatus.Restoring
        if (onSkip != null && !settled) {
            // Plain: while the screen waits for a tap there is nothing to press, so nothing floats.
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.not_now_cta))
            }
        }
    }

    if (confirmFresh) {
        GlassAlertDialog(
            onDismissRequest = { confirmFresh = false },
            text = { Text(stringResource(R.string.tag_start_fresh_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmFresh = false
                    viewModel.makeYours()
                }) { Text(stringResource(R.string.tag_start_fresh)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFresh = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun HoldTag(text: String) {
    Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(96.dp), tint = MaterialTheme.colorScheme.secondary)
    Spacer(Modifier.height(24.dp))
    Body(text)
}

@Composable
private fun Busy(text: String) {
    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
    Spacer(Modifier.height(24.dp))
    Body(text)
}

@Composable
private fun Finished(text: String, onDone: () -> Unit) {
    Body(text)
    Spacer(Modifier.height(24.dp))
    GlassButton(text = stringResource(R.string.onboarding_continue), onClick = onDone, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Note(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Body(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        // Not `error`: that role is the bypass button's fill and stays the deep red, which only
        // manages 3:1 as text on the dark ground.
        color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
    )
}
