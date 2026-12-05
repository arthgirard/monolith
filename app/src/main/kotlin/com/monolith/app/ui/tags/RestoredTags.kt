package com.monolith.app.ui.tags

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.domain.model.NfcTagLink

/**
 * The tags a restore brought back, each with a way to drop it. Shown once, right after the
 * restore: a tag lost or given away since the backup would otherwise go on turning Monolith off.
 */
@Composable
fun RestoredTagsList(tags: List<NfcTagLink>, onRemove: (uid: String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        tags.forEach { link ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Nfc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tagDisplayName(link), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (link.carriesYourData) R.string.tag_pill_yours else R.string.tag_pill_shared),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onRemove(link.uid) }) {
                    Text(stringResource(R.string.tags_restored_remove))
                }
            }
        }
    }
}
