package com.monolith.app.ui.losttag

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.monolith.app.R
import com.monolith.app.ui.components.glass.GlassAlertDialog

/** The tag is the way out, so the dialog leads with it: staying is the bright choice and the bypass the quiet one. */
@Composable
fun BypassConfirmDialog(onKeepGoing: () -> Unit, onBypass: () -> Unit) {
    GlassAlertDialog(
        onDismissRequest = onKeepGoing,
        title = { Text(stringResource(R.string.bypass_confirm_title)) },
        text = { Text(stringResource(R.string.bypass_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onKeepGoing) { Text(stringResource(R.string.bypass_keep_going)) }
        },
        dismissButton = {
            TextButton(onClick = onBypass) {
                Text(
                    stringResource(R.string.bypass_confirm_start),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                )
            }
        },
    )
}
