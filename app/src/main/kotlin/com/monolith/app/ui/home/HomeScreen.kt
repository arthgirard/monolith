package com.monolith.app.ui.home

import com.monolith.app.ui.theme.MonolithBrandStyle
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.service.EnforcementStatus
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.ui.components.stone.MonolithStone
import com.monolith.app.ui.components.stone.rememberStoneLight
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.MonolithButtonShape
import com.monolith.app.ui.theme.mono
import com.monolith.app.ui.theme.tabular
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatClock
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatNextFire
import kotlinx.coroutines.launch

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/**
 * Home is the monolith and nothing else: the stone on its horizon, one headline, one line of
 * status, two numbers, and the one thing you can do from here. Everything you configure lives
 * behind the gear; progress and friends are their own tabs.
 */
@Composable
fun HomeScreen(
    onLinkTag: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showBypassConfirm by remember { mutableStateOf(false) }
    var showActivateConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val message = context.getString(
                when (event) {
                    HomeEvent.UnknownTag -> R.string.snack_tag_unknown
                    HomeEvent.NoTagLinked -> R.string.snack_tag_none_linked
                    HomeEvent.BypassStarted -> R.string.snack_bypass_started
                    HomeEvent.BypassEnded -> R.string.snack_bypass_ended
                    HomeEvent.Resumed -> R.string.snack_blocking_resumed
                    is HomeEvent.Toggled ->
                        if (event.nowActive) R.string.snack_tag_locked else R.string.snack_tag_unlocked
                },
            )
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    val status = homeStatus(uiState)
    // Until the first real state arrives, an empty page. Drawing the default state would show
    // "no tag" for a frame and, when locked in, start the stone dark and replay the climb.
    if (status == HomeStatus.Loading) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val isActive = uiState.blockState.isActive
    val light by rememberStoneLight(lit = isActive)
    // Above the stone the sky's top colour continues, so the header and the sky are one surface.
    val headerColor by animateColorAsState(
        if (isActive) MidnightPalette.skyTop else Color.Transparent,
        label = "header",
    )

    Scaffold(
        snackbarHost = { MonolithSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(start = 24.dp, end = 8.dp)
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_wordmark),
                    style = MonolithBrandStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            MonolithStone(
                light = light,
                // Breathing starts once the core is fully on, so the first breath begins at full.
                breathing = light.core >= 1f,
                showSky = isActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (status is HomeStatus.LockedIn || status is HomeStatus.Paused) {
                            R.string.home_locked_title
                        } else {
                            R.string.home_ready_title
                        },
                    ),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                StatusLine(status, uiState, onLinkTag)
                Chips(
                    todayMillis = uiState.todaySavedMillis,
                    streakMillis = uiState.streakMillis,
                    onClick = onOpenProgress,
                )
                Spacer(Modifier.height(8.dp))
                when (status) {
                    HomeStatus.Loading -> Unit
                    HomeStatus.Ready -> PrimaryAction(stringResource(R.string.home_lock_in_cta)) { showActivateConfirm = true }
                    HomeStatus.NoTag -> PrimaryAction(stringResource(R.string.link_tag_cta), onLinkTag)
                    is HomeStatus.LockedIn -> EmergencyLine(
                        showLink = status.showEmergency,
                        showSpentCaption = uiState.strictness.allowsEmergencyBypass && uiState.blockState.bypassUsed,
                        onClick = { showBypassConfirm = true },
                    )
                    is HomeStatus.Paused -> PauseRow(status.pause, uiState.nowMillis, viewModel::resumeBlocking)
                }
            }
        }
    }

    if (showBypassConfirm) {
        AlertDialog(
            onDismissRequest = { showBypassConfirm = false },
            title = { Text(stringResource(R.string.bypass_confirm_title)) },
            text = { Text(stringResource(R.string.bypass_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.startEmergencyBypass()
                    showBypassConfirm = false
                }) {
                    Text(stringResource(R.string.bypass_confirm_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBypassConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showActivateConfirm) {
        AlertDialog(
            onDismissRequest = { showActivateConfirm = false },
            title = { Text(stringResource(R.string.activate_confirm_title)) },
            // Turning on is free, turning off costs a tap. Worth one deliberate confirmation so
            // nobody locks themselves out of their phone by brushing a button.
            text = { Text(stringResource(R.string.activate_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.activate()
                    showActivateConfirm = false
                }) {
                    Text(stringResource(R.string.activate_confirm_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivateConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** One line under the headline: what to do, how long you've been away, or what's coming. */
@Composable
private fun StatusLine(status: HomeStatus, state: HomeUiState, onLinkTag: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
    val style = MaterialTheme.typography.bodyMedium
    when (status) {
        HomeStatus.Loading -> Unit
        HomeStatus.NoTag -> Text(
            stringResource(R.string.block_mode_needs_tag_desc),
            style = style,
            color = secondary,
            modifier = Modifier.clickable(onClick = onLinkTag),
        )
        HomeStatus.Ready -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.home_ready_body), style = style, color = secondary)
            state.nextScheduledFire?.let { fire ->
                Text(
                    "${stringResource(R.string.next_scheduled_prefix)} ${formatNextFire(fire, appLocale())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                )
            }
        }
        is HomeStatus.LockedIn -> Text(
            stringResource(R.string.home_locked_body, formatClock(status.awayMillis)),
            style = style.mono(),
            color = secondary,
        )
        is HomeStatus.Paused -> Text(
            stringResource(R.string.home_locked_body, formatClock(state.nowMillis - (state.sessionStartMillis ?: state.nowMillis))),
            style = style.mono(),
            color = secondary,
        )
    }
}

/** Time gained today and the streak. Both open Progress. */
@Composable
private fun Chips(todayMillis: Long, streakMillis: Long, onClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(stringResource(R.string.home_chip_today, formatDuration(todayMillis)), onClick)
        val days = (streakMillis / DAY_MILLIS).toInt()
        val streak = if (days >= 1) {
            pluralStringResource(R.plurals.home_chip_streak_days, days, days)
        } else {
            formatDuration(streakMillis)
        }
        Chip(streak, onClick)
    }
}

@Composable
private fun Chip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium.mono(), color = MaterialTheme.colorScheme.onBackground)
    }
}

/** The one thing to do from Home while off, in the thumb zone. */
@Composable
private fun PrimaryAction(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = MonolithButtonShape,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * While locked in, the way out stays quiet: a text link, not a red button. Once the bypass is
 * spent the rule takes its place, so the escape never just disappears without a word.
 */
@Composable
private fun EmergencyLine(showLink: Boolean, showSpentCaption: Boolean, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
    when {
        showLink -> Text(
            stringResource(R.string.home_emergency_link),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
        )
        showSpentCaption -> Text(
            stringResource(R.string.bypass_used_caption),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

/**
 * A running pause: what is let through and for how long, with Resume as the trailing action.
 * The whole row is the target.
 */
@Composable
private fun PauseRow(pause: EnforcementStatus, nowMillis: Long, onResume: () -> Unit) {
    val contentColor = MaterialTheme.colorScheme.onBackground
    val remaining = formatCountdown(((pause.expiresAtMillis ?: nowMillis) - nowMillis).coerceAtLeast(0L))
    val label = when (pause) {
        is EnforcementStatus.AppUnlocked ->
            stringResource(R.string.home_pause_unlock, rememberAppLabel(pause.packageName), remaining)
        else -> stringResource(R.string.home_pause_bypass, remaining)
    }

    Column {
        HorizontalDivider(thickness = Dp.Hairline, color = contentColor.copy(alpha = 0.15f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onResume),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.resume_short),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** m:ss, rounded down: the notification's chronometer reads the same second the same way. */
private fun formatCountdown(millis: Long): String {
    val seconds = millis / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/** The name the user knows the app by; the package name if it's gone since it was unlocked. */
@Composable
private fun rememberAppLabel(packageName: String): String {
    val packageManager = LocalContext.current.packageManager
    return remember(packageName) {
        runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }
}
