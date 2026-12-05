package com.monolith.app.ui.onboarding

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.fillMaxWidth
import com.monolith.app.ui.components.stone.rememberStoneLight
import com.monolith.app.ui.components.stone.MonolithStone
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.theme.MonolithTheme
import com.monolith.app.ui.theme.Spacing
import kotlinx.coroutines.delay

// The first lock-in, shortened so the whole moment fits before the app moves on: the light
// climbs, the core comes on, and it holds lit for a beat.
private const val CLIMB_MILLIS = 1400
private const val CORE_MILLIS = 300
private const val AUTO_ADVANCE_DELAY_MILLIS = CLIMB_MILLIS + CORE_MILLIS + 900L

@Composable
fun OnboardingCompleteScreen(
    onFinished: () -> Unit,
    viewModel: NameViewModel = hiltViewModel(),
) {
    val name by viewModel.displayName.collectAsState()
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { lit = true }
    val light by rememberStoneLight(lit = lit, climbMillis = CLIMB_MILLIS, coreMillis = CORE_MILLIS)
    LaunchedEffect(Unit) {
        delay(AUTO_ADVANCE_DELAY_MILLIS)
        onFinished()
    }

    MonolithTheme(lockedIn = true) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            // The scene fills the screen: a sky boxed inside the page read as a framed picture,
            // its horizon a bright bar with hard ends. Full width, the sky runs into the status
            // bar (the top of the sky) and the ground is the page, so there are no edges at all.
            Column(modifier = Modifier.fillMaxSize()) {
                MonolithStone(
                    light = light,
                    breathing = false,
                    showSky = true,
                    topInset = Spacing.xxl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.xxl)
                        .padding(top = Spacing.lg, bottom = Spacing.xxl * 2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        when (val current = name) {
                            // Blank for the moment the name takes to read, not the plain title flashing first.
                            null -> ""
                            "" -> stringResource(R.string.onboarding_complete_title)
                            else -> stringResource(R.string.onboarding_complete_title_named, current)
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        stringResource(R.string.onboarding_complete_desc),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
