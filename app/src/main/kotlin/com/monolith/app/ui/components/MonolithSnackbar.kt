package com.monolith.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.components.glass.GlassSurface
import com.monolith.app.ui.theme.GlassPanelShape

/**
 * Monolith's snackbar: a short glass panel floating over the screen, the message in the screen's
 * own ink and the action in the accent. It blurs the scene where there is one.
 */
@Composable
fun MonolithSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier = modifier) { data: SnackbarData ->
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = GlassPanelShape,
        ) {
            Row(
                modifier = Modifier.heightIn(min = 52.dp).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                )
                val action = data.visuals.actionLabel
                if (action != null) {
                    TextButton(onClick = data::performAction) {
                        Text(action, color = MaterialTheme.colorScheme.secondary)
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }
        }
    }
}
