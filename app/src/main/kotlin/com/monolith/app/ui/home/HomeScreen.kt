package com.monolith.app.ui.home

import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.ui.components.glass.GlassButton
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.monolith.app.ui.components.glass.PlainIconButton
import com.monolith.app.ui.components.glass.SceneBox
import com.monolith.app.ui.components.glass.TabBarReservedHeight
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.glass.LocalHoldNight
import com.monolith.app.ui.components.glass.holdInk
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StoneTiming
import com.monolith.app.ui.components.stone.rememberStoneSceneDraw
import com.monolith.app.ui.components.stone.stoneSlabRect
import com.monolith.app.ui.theme.MonolithBrandStyle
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.monolith.app.R
import com.monolith.app.ui.components.MonolithLockup
import com.monolith.app.ui.components.dottedUnderline
import com.monolith.app.service.EnforcementStatus
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.ui.components.stone.rememberStoneLight
import com.monolith.app.ui.theme.mono
import com.monolith.app.ui.theme.tabular
import com.monolith.app.ui.losttag.BypassConfirmDialog
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatClock
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatNextFire
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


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
    onOpenComputers: () -> Unit,
    onHoldingStone: (Boolean) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    computersViewModel: HomeComputersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showBypassConfirm by remember { mutableStateOf(false) }
    val computers by computersViewModel.state.collectAsState()
    var showComputers by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { computersViewModel.refreshWhileVisible() }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val notice = homeEventNotice(event) ?: return@collect
            scope.launch { snackbarHostState.showSnackbar(context.getString(notice)) }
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

    // The light: a hold's own frames while one runs; after a hold that locked in, lit until the
    // lock state catches up (and then no second climb); otherwise the lock state's light.
    var holdLight by remember { mutableStateOf<StoneLightFrame?>(null) }
    var heldLit by remember { mutableStateOf(false) }
    // The light follows the stone, not the lock: a bypass drains it and its end climbs it back,
    // while the sky and the theme keep following the lock.
    val lockLight by rememberStoneLight(lit = uiState.stoneLit, snapNext = heldLit)
    // A hold already climbed the light, so the lock coming on snaps to lit instead of replaying.
    // Cleared a frame after the lock lands, once the stone light has read it.
    // The night the hold brought stays until the sky and the theme have caught up with the lock.
    var holdNight by LocalHoldNight.current
    LaunchedEffect(isActive) {
        if (isActive) {
            withFrameMillis { }
            heldLit = false
            delay(StoneTiming.SkyMillis.toLong())
        }
        holdNight = 0f
    }
    DisposableEffect(Unit) { onDispose { holdNight = 0f } }
    val light = holdLight ?: if (heldLit && !isActive) StoneLightFrame.Lit else lockLight

    // The stone stands in its room, its foot on the horizon; the words sit on the ground below.
    var stoneArea by remember { mutableStateOf(Rect.Zero) }
    val sceneDraw = rememberStoneSceneDraw(
        light = light,
        breathing = light.core >= 1f,
        showSky = isActive,
        daySky = true,
        nightAtLeast = holdNight,
        slabIn = { canvas -> homeSlab(stoneArea, canvas, StoneTopGap.toPx()) },
    )
    val holdLabel = stringResource(R.string.home_lock_in_cta)

    Scaffold(
        snackbarHost = { MonolithSnackbarHost(snackbarHostState, Modifier.padding(bottom = TabBarReservedHeight)) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        // Everything on the scene is written in this ink, so it stays readable as the hold's night comes.
        MaterialTheme(MaterialTheme.colorScheme.copy(onBackground = holdInk())) {
            SceneBox(draw = sceneDraw, modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp)
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonolithLockup(
                            text = stringResource(R.string.home_wordmark),
                            style = MonolithBrandStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.weight(1f))
                        if (computers.showButton) {
                            ComputerButton(
                                showDot = computers.showDot,
                                onClick = { showComputers = true; computersViewModel.sheetOpened() },
                            )
                        }
                        PlainIconButton(
                            icon = MonolithIcons.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            onClick = onOpenSettings,
                        )
                    }

                    // The stone's room. The stone itself is drawn by the scene behind; this box is
                    // where it stands and what a hold presses on.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .onGloballyPositioned { stoneArea = it.boundsInParent() }
                            .holdToLock(
                                enabled = status is HomeStatus.Ready,
                                onFrame = {
                                    holdLight = it
                                    if (it != null) holdNight = it.climb else if (!heldLit && !isActive) holdNight = 0f
                                },
                                onActivate = { onResult ->
                                    // Set before the lock turns on: the state can flip before activate returns.
                                    heldLit = true
                                    viewModel.activate { on ->
                                        if (!on) heldLit = false
                                        onResult(on)
                                    }
                                },
                                onClickLabel = holdLabel,
                                onSteady = onHoldingStone,
                            ),
                    )

                    // On the ground, no panel. The top gap clears the glow at the stone's foot.
                    Column(
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = GroundTopGap),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HomePanel(status, uiState, onLinkTag, onOpenProgress, onEmergency = { showBypassConfirm = true }, onResume = viewModel::resumeBlocking)
                    }
                    Spacer(Modifier.height(TabBarReservedHeight + 16.dp))
                }
            }
        }
    }

    if (showComputers && computers.showButton) {
        ComputersSheet(
            state = computers.sheet,
            onManage = { showComputers = false; onOpenComputers() },
            onDismiss = { showComputers = false },
        )
    }

    if (showBypassConfirm) {
        BypassConfirmDialog(
            onKeepGoing = { showBypassConfirm = false },
            onBypass = {
                viewModel.startEmergencyBypass()
                showBypassConfirm = false
            },
        )
    }
}

/** Room above the stone, under the header. */
private val StoneTopGap = 8.dp

/** Room between the horizon and the first line of words, clear of the glow at the stone's foot. */
private val GroundTopGap = 28.dp

/**
 * The slab for Home: as tall as the stone's room allows, its foot on the room's floor (the
 * horizon), the stone's own proportions, centred. Before the room is measured, the classic fit.
 */
internal fun homeSlab(area: Rect, canvas: Size, topGap: Float): Rect {
    if (area.height <= 0f) return stoneSlabRect(canvas, 0f)
    val top = area.top + topGap
    val bottom = area.bottom
    val height = (bottom - top).coerceAtLeast(1f)
    val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
    val centre = canvas.width / 2f
    return Rect(centre - width / 2f, top, centre + width / 2f, bottom)
}

/** What the panel says, by state. */
@Composable
private fun HomePanel(
    status: HomeStatus,
    state: HomeUiState,
    onLinkTag: () -> Unit,
    onOpenProgress: () -> Unit,
    onEmergency: () -> Unit,
    onResume: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
    // Away already counts the running streak, so beside it sits the day's total, which a break doesn't reset.
    val today = Figure(formatDuration(state.todaySavedMillis), stringResource(R.string.home_stat_gained_today))
    when (status) {
        HomeStatus.Loading -> Unit
        is HomeStatus.Ready -> {
            if (!status.released) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HoldRing(muted)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home_hold_hint), style = MaterialTheme.typography.bodySmall, color = muted)
                }
            }
            PanelTitle(stringResource(if (status.released) R.string.home_released_title else R.string.home_ready_title))
            Figures(
                today,
                Figure(formatDuration(state.longestMillis), stringResource(R.string.home_stat_longest)),
                onClick = onOpenProgress,
            )
            if (status.released) {
                Text(stringResource(R.string.home_released_line), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            state.nextScheduledFire?.let { fire ->
                Text(
                    "${stringResource(R.string.next_scheduled_prefix)} ${formatNextFire(fire, appLocale())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
        }
        HomeStatus.NoTag -> {
            PanelTitle(stringResource(R.string.home_ready_title))
            Text(stringResource(R.string.block_mode_needs_tag_desc), style = MaterialTheme.typography.bodyMedium, color = muted)
            Spacer(Modifier.height(4.dp))
            // Without a tag the stone can't be held, so linking one is the main action here.
            GlassButton(text = stringResource(R.string.link_tag_cta), onClick = onLinkTag, modifier = Modifier.fillMaxWidth())
        }
        is HomeStatus.LockedIn -> {
            PanelTitle(stringResource(R.string.home_locked_title))
            Figures(Figure(formatClock(status.awayMillis), stringResource(R.string.home_stat_away)), today, onClick = onOpenProgress)
            EmergencyLine(
                showLink = status.showEmergency,
                showSpentCaption = state.strictness.allowsEmergencyBypass && state.blockState.bypassUsed,
                onClick = onEmergency,
            )
        }
        is HomeStatus.Paused -> {
            PanelTitle(stringResource(R.string.home_locked_title))
            val away = state.nowMillis - (state.sessionStartMillis ?: state.nowMillis)
            Figures(Figure(formatClock(away), stringResource(R.string.home_stat_away)), today, onClick = onOpenProgress)
            PauseRow(status.pause, state.nowMillis, onResume)
        }
    }
}

@Composable
private fun PanelTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
}

private data class Figure(val value: String, val label: String)

/** Two numbers side by side, each a mono value over its label. Together they lead to Progress. */
@Composable
private fun Figures(first: Figure, second: Figure, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.tab_progress), onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        listOf(first, second).forEach { figure ->
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    figure.value,
                    style = MaterialTheme.typography.headlineSmall.mono().copy(fontWeight = FontWeight.Normal, letterSpacing = (-0.5).sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                Text(
                    figure.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                )
            }
        }
    }
}

/** The hold hint's mark: a ring with a dot, like a fingertip on the stone. */
@Composable
private fun HoldRing(color: Color) {
    Canvas(Modifier.size(12.dp)) {
        val stroke = 1.5.dp.toPx()
        drawCircle(color, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        drawCircle(color, radius = size.minDimension / 2f - 2.5.dp.toPx() - stroke)
    }
}

/**
 * While locked in, the way out stays quiet: one muted line that asks about the only real reason
 * to use it, a lost tag, so nobody with a tag in reach reads it as an offer. The action is told
 * apart by a faint dotted underline, not a colour. Once the bypass is spent the rule takes its
 * place, so the escape never just disappears without a word.
 */
@Composable
private fun EmergencyLine(showLink: Boolean, showSpentCaption: Boolean, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
    when {
        showLink -> {
            val prompt = stringResource(R.string.home_emergency_prompt)
            val text = "$prompt ${stringResource(R.string.home_emergency_action)}"
            val actionStart = prompt.length + 1
            val dots = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClick)
                    .padding(vertical = 12.dp)
                    .drawBehind { layout?.let { dottedUnderline(it, actionStart, text.length, dots) } },
            )
        }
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
                MonolithIcons.ChevronRight,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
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

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, fontScale = 1.5f, showBackground = true, backgroundColor = 0xFFE9EAEE)
@Composable
private fun HomePanelLargeFontPreview() {
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HomePanel(
                status = HomeStatus.Ready(released = false),
                state = HomeUiState(todaySavedMillis = 65 * 60_000L, longestMillis = 3 * 3_600_000L, loaded = true),
                onLinkTag = {},
                onOpenProgress = {},
                onEmergency = {},
                onResume = {},
            )
        }
    }
}

/**
 * What Home says after [event], or null to say nothing. An action that worked shows itself (the
 * stone lights, the panel changes), so only a tap that did nothing gets a word, saying why.
 */
@androidx.annotation.StringRes
internal fun homeEventNotice(event: HomeEvent): Int? = when (event) {
    HomeEvent.UnknownTag -> R.string.snack_tag_unknown
    HomeEvent.NoTagLinked -> R.string.snack_tag_none_linked
    HomeEvent.BypassStarted, HomeEvent.BypassEnded, HomeEvent.Resumed, is HomeEvent.Toggled -> null
}
