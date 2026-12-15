package com.monolith.app.ui.losttag

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.monolith.app.R
import com.monolith.app.domain.model.StrictnessLevel
import com.monolith.app.ui.components.glass.GlassAlertDialog

/** Where a bypass exists, it is the gentler answer to a tag out of reach, so it is named first. */
fun asksBeforeLostTag(strictness: StrictnessLevel): Boolean = strictness.allowsEmergencyBypass

/** Before the way to turn Monolith off: keeping it is the bright choice, going on the quiet one. */
@Composable
fun LostTagConfirmDialog(onKeep: () -> Unit, onContinue: () -> Unit) {
    GlassAlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.lost_tag_confirm_title)) },
        text = { Text(stringResource(R.string.lost_tag_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onKeep) { Text(stringResource(R.string.lost_tag_confirm_keep)) }
        },
        dismissButton = {
            TextButton(onClick = onContinue) {
                Text(
                    stringResource(R.string.lost_tag_confirm_continue),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                )
            }
        },
    )
}
