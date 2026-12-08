package com.monolith.app.ui.computers

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.BuildConfig
import com.monolith.app.R
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.ui.components.glass.GlassButton
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.theme.MonolithMonoFamily
import kotlinx.coroutines.delay

/**
 * Steps up top, the code in the middle, and the one action at the bottom where the thumb is:
 * sending the extension's link to the computer through Android's own share sheet. The link is
 * the same for both browsers; the code is never shared, it's for your eyes.
 */
@Composable
fun LinkComputerScreen(onBack: () -> Unit, viewModel: LinkComputerViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.link_share_title)

    LaunchedEffect(state.linkedName) {
        if (state.linkedName != null) {
            delay(1_200)
            onBack()
        }
    }

    SceneScaffold(
        title = stringResource(R.string.link_title),
        onBack = onBack,
        // Fixed: the privacy line sits just above the button, under the room the code leaves.
        scrollable = false,
        bottomBar = {
            if (state.linkedName == null) {
                GlassButton(
                    text = stringResource(R.string.link_send),
                    leadingIcon = Icons.Outlined.Share,
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${BuildConfig.LEADERBOARD_URL.trimEnd('/')}/get")
                            .putExtra(Intent.EXTRA_TITLE, shareTitle)
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 32.dp),
                )
            }
        },
    ) {
        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Step(1, stringResource(R.string.link_step_1))
            Step(2, stringResource(R.string.link_step_2))
        }
        Spacer(Modifier.height(40.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                state.linkedName != null -> Text(
                    stringResource(R.string.link_linked, state.linkedName!!),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                state.error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(if (state.error == LeaderboardError.TOO_MANY_COMPUTERS) R.string.link_too_many else R.string.link_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (state.error != LeaderboardError.TOO_MANY_COMPUTERS) {
                        TextButton(onClick = viewModel::newCode) { Text(stringResource(R.string.link_retry)) }
                    }
                }
                state.code != null -> CodeBlock(state.code!!, state.secondsLeft, onNewCode = viewModel::newCode)
                else -> Spacer(Modifier.height(64.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.link_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun CodeBlock(code: String, secondsLeft: Int, onNewCode: () -> Unit) {
    val expired = secondsLeft == 0
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            code,
            fontFamily = MonolithMonoFamily,
            fontSize = 32.sp,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (expired) 0.3f else 1f),
        )
        Spacer(Modifier.height(8.dp))
        if (expired) {
            Text(stringResource(R.string.link_expired), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onNewCode) { Text(stringResource(R.string.link_new_code)) }
        } else {
            val clock = "%d:%02d".format(secondsLeft / 60, secondsLeft % 60)
            Text(
                stringResource(R.string.link_works_for, clock),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(n.toString(), fontSize = 11.sp, fontFamily = MonolithMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
