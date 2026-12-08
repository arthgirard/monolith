package com.monolith.app.ui.computers

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.components.glass.SegmentedPicker
import com.monolith.app.ui.theme.MonolithMonoFamily

enum class DesktopOs { LINUX, WINDOWS, MAC }

private const val SCRIPTS = "https://raw.githubusercontent.com/arthgirard/monolith/main/extension/install"
private const val SCRIPTS_PAGE = "https://github.com/arthgirard/monolith/tree/main/extension/install"

/** What to run on each system: one line to copy, or the profile's link on a Mac. */
fun installCommand(os: DesktopOs): String = when (os) {
    DesktopOs.LINUX -> "curl -fsSL $SCRIPTS/linux.sh | sudo bash"
    DesktopOs.WINDOWS ->
        "irm $SCRIPTS/windows.ps1 -OutFile \$env:TEMP\\monolith.ps1; powershell -ExecutionPolicy Bypass -File \$env:TEMP\\monolith.ps1"
    DesktopOs.MAC -> "$SCRIPTS/macos.mobileconfig"
}

/**
 * The setup scripts that put the extension in browser policy. Said up front: it also turns
 * incognito off, which is the part people would not expect.
 */
@Composable
fun InstallForGoodScreen(onBack: () -> Unit) {
    var os by rememberSaveable { mutableStateOf(DesktopOs.LINUX) }
    var copied by rememberSaveable { mutableStateOf<DesktopOs?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val command = installCommand(os)

    SceneScaffold(title = stringResource(R.string.install_title), onBack = onBack) {
        Body(stringResource(R.string.install_body))
        Body(stringResource(R.string.install_incognito))
        Body(stringResource(R.string.install_first))
        Spacer(Modifier.height(16.dp))
        SegmentedPicker(
            items = DesktopOs.entries,
            selected = os,
            label = {
                stringResource(
                    when (it) {
                        DesktopOs.LINUX -> R.string.install_linux
                        DesktopOs.WINDOWS -> R.string.install_windows
                        DesktopOs.MAC -> R.string.install_mac
                    },
                )
            },
            onSelect = { os = it },
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(
                when (os) {
                    DesktopOs.LINUX -> R.string.install_linux_hint
                    DesktopOs.WINDOWS -> R.string.install_windows_hint
                    DesktopOs.MAC -> R.string.install_mac_hint
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                .padding(12.dp),
        ) {
            SelectionContainer {
                Text(command, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonolithMonoFamily))
            }
        }
        TextButton(onClick = { clipboard.setText(AnnotatedString(command)); copied = os }) {
            Text(stringResource(if (copied == os) R.string.install_copied else R.string.install_copy))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.install_undo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SCRIPTS_PAGE))) }) {
            Text(stringResource(R.string.install_scripts))
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp),
    )
}
