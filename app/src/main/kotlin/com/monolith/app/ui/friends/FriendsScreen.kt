package com.monolith.app.ui.friends

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import com.monolith.app.ui.components.glass.rectInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.ui.components.glass.OutlinedWordButton
import com.monolith.app.ui.components.glass.SegmentedPicker
import com.monolith.app.ui.components.glass.GlassButton
import com.monolith.app.ui.components.glass.LocalSceneBackdrop
import com.monolith.app.ui.components.glass.TabBarReservedHeight
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.components.glass.rememberSceneBackdrop
import com.monolith.app.ui.components.glass.sceneBackdrop
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StonePathCache
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.components.stone.drawStoneAt
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.clickable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.domain.model.BoardRow
import com.monolith.app.domain.model.BoardWindow
import com.monolith.app.domain.model.DISPLAY_NAME_MAX_LENGTH
import com.monolith.app.domain.model.GroupInfo
import com.monolith.app.domain.model.ShareSettings
import com.monolith.app.domain.model.isValidDisplayName
import com.monolith.app.domain.usecase.groupLabels
import com.monolith.app.ui.components.MonolithSnackbarHost
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.SettingsGroup
import com.monolith.app.ui.components.SettingsRow
import com.monolith.app.ui.components.SettingsToggleRow
import com.monolith.app.ui.settings.RestoreDialog
import com.monolith.app.ui.theme.mono
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatRelativeTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val MIN_REFRESH_SPIN_MILLIS = 800L

/** A board that lands within this never shows the spinner, so a quick load doesn't flash one. */
private const val BOARD_SPINNER_DELAY_MILLIS = 250

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    onOpenApps: () -> Unit,
    viewModel: FriendsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val identity = uiState.identity
    val group = uiState.selectedGroup
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // On the board a message is a passing notice. The join screen keeps it inline, next to the
    // fields it is about, and a removal stays up there until the member acts.
    val onBoard = group != null && uiState.sheet == null
    val message = uiState.message
    val messageText = message?.let { stringResource(it.text) }
    LaunchedEffect(message, onBoard) {
        if (onBoard && messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.dismissMessage()
        }
    }
    val offline = uiState.boardStatus == BoardStatus.OFFLINE
    val offlineText = stringResource(R.string.friends_offline)
    LaunchedEffect(offline) {
        if (offline) snackbarHostState.showSnackbar(offlineText)
    }

    // The state is keyed on the enabled lambda: a fresh one each recomposition would rebuild it,
    // and the recomposition a release triggers would drop the refresh it just started.
    val onBoardNow by rememberUpdatedState(group != null)
    val pullEnabled = remember { { onBoardNow } }
    val pull = rememberPullToRefreshState(enabled = pullEnabled)
    if (pull.isRefreshing) {
        LaunchedEffect(Unit) {
            // The board answers in a blink: without a floor the spinner snaps away before it
            // reads as a refresh, and an unchanged board then looks like nothing happened.
            val started = SystemClock.uptimeMillis()
            viewModel.refresh().join()
            delay(MIN_REFRESH_SPIN_MILLIS - (SystemClock.uptimeMillis() - started))
            pull.endRefresh()
        }
    }

    // The scene: sky to the horizon the members' stones stand on, ground below. The stones are
    // part of it, so the panel rising over their feet blurs them. Slots are measured in window
    // space and drawn in the scene's.
    val stoneSlots = remember { mutableStateMapOf<Int, Rect>() }
    var horizonInWindow by remember { mutableStateOf(Float.NaN) }
    var sceneOrigin by remember { mutableStateOf(Offset.Zero) }
    val lockedIn = isLockedInTheme()
    val night by animateFloatAsState(if (lockedIn) 1f else 0f, label = "night")
    val stoneCache = remember { StonePathCache() }
    val rows = uiState.board
    val pickingColor = uiState.sheet == FriendsSheet.COLOR
    val colorPreview by animateFloatAsState(
        targetValue = if (pickingColor) 1f else 0f,
        animationSpec = tween(if (rememberAnimationsEnabled()) ColorPreviewMillis else 0),
        label = "colorPreview",
    )
    val backdrop = rememberSceneBackdrop {
        val horizon = if (horizonInWindow.isNaN()) DefaultHorizon.toPx() else horizonInWindow - sceneOrigin.y
        drawSceneSky(horizon, night)
        if (group != null) {
            rows.forEachIndexed { index, row ->
                val slot = stoneSlots[index]?.translate(-sceneOrigin) ?: return@forEachIndexed
                drawMemberStone(slot, memberLight(row, colorPreview), row.color.light, stoneCache)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { MonolithSnackbarHost(snackbarHostState, Modifier.padding(bottom = TabBarReservedHeight)) },
    ) { padding ->
        CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .onGloballyPositioned { sceneOrigin = it.positionInWindow() }
                    .sceneBackdrop(backdrop)
                    .clipToBounds()
                    .nestedScroll(pull.nestedScrollConnection),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.friends_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        if (group != null) {
                            GroupMenu(
                                groups = uiState.groups,
                                selected = group,
                                onSelect = viewModel::selectGroup,
                                onAdd = { viewModel.openSheet(FriendsSheet.ADD) },
                            )
                        }
                    }

                    val circleScroll = rememberScrollState()
                    val colorLabel = stringResource(R.string.friends_color)
                    val slotWidth = with(LocalDensity.current) { SlotWidth.roundToPx() }
                    LaunchedEffect(pickingColor) {
                        // In a big group your own stone may be off to the side: bring it into view.
                        val mine = rows.indexOfFirst { it.isMe }
                        if (pickingColor && mine >= 0) {
                            circleScroll.animateScrollTo(slotWidth * mine - (circleScroll.viewportSize - slotWidth) / 2)
                        }
                    }
                    if (group != null && rows.isNotEmpty()) {
                        // The circle: one slot per member, in board order; the scene draws a stone in each.
                        CircleRow(
                            count = rows.size,
                            scroll = circleScroll,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .onGloballyPositioned { horizonInWindow = it.rectInWindow().bottom },
                        ) { index ->
                            // Your own stone opens its colour. No ripple: the stone isn't a button,
                            // and a grey box flashing over the sky would say it is.
                            val mine = if (rows[index].isMe) {
                                Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Button,
                                    ) { viewModel.openSheet(FriendsSheet.COLOR) }
                                    .semantics { contentDescription = colorLabel }
                            } else {
                                Modifier
                            }
                            Box(
                                Modifier
                                    .size(SlotWidth, CircleHeight)
                                    .onGloballyPositioned { stoneSlots[index] = it.rectInWindow() }
                                    .then(mine),
                            )
                        }
                    } else {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(if (group != null) CircleHeight else 72.dp)
                                .onGloballyPositioned { horizonInWindow = it.rectInWindow().bottom },
                        )
                    }

                    // On the ground under the stones, no panel. The title and the stones stay put;
                    // only this scrolls, cut at the horizon.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Column(
                            modifier = Modifier.padding(start = GroundInset, end = GroundInset, top = 8.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            when {
                                !uiState.loaded -> Unit
                                group == null -> {
                                    // While a sheet is open it shows the message itself, right where the action was.
                                    if (uiState.sheet == null && messageText != null) {
                                        Text(messageText, color = MaterialTheme.colorScheme.error)
                                    }
                                    JoinContent(uiState.busy, uiState.displayName, viewModel)
                                }
                                else -> {
                                    if (rows.isNotEmpty()) {
                                        val you = stringResource(R.string.friends_you)
                                        CircleRow(count = rows.size, scroll = circleScroll, bleed = GroundInset) { index ->
                                            Text(
                                                circleLabel(rows[index], you),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.width(SlotWidth),
                                            )
                                        }
                                    }
                                    SegmentedPicker(
                                        items = listOf(BoardWindow.DAY, BoardWindow.WEEK, BoardWindow.MONTH),
                                        selected = uiState.window,
                                        label = { stringResource(windowLabelRes(it)) },
                                        onSelect = viewModel::selectWindow,
                                    )
                                    BoardContent(
                                        uiState,
                                        group,
                                        viewModel,
                                        pulling = pull.isRefreshing,
                                        onOpenApps = { row -> viewModel.showApps(row); onOpenApps() },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(TabBarReservedHeight))
                    }
                }
                val eased by rememberEasedPullOffset(pull)
                val thresholdPx = with(LocalDensity.current) { PullToRefreshDefaults.PositionalThreshold.toPx() }
                PullToRefreshContainer(
                    state = pull,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            // The container places itself at the raw offset; shift it onto the eased one.
                            translationY = eased - pull.verticalOffset
                            alpha = (eased / thresholdPx).coerceIn(0f, 1f)
                        },
                )
            }
        }
    }

    when (uiState.sheet) {
        FriendsSheet.SETTINGS -> if (identity != null && group != null) {
            GroupSheet(
                identity = identity,
                group = group,
                busy = uiState.busy,
                message = uiState.message,
                onRenameGroup = viewModel::renameGroup,
                onShareChange = viewModel::updateShare,
                onLeave = viewModel::leaveSelectedGroup,
                onDismiss = viewModel::closeSheet,
            )
        }
        FriendsSheet.ADD -> AddGroupSheet(
            busy = uiState.busy,
            message = uiState.message,
            onCreate = { viewModel.create(ShareAll) },
            onJoin = { code -> viewModel.join(code, ShareAll) },
            onDismiss = viewModel::closeSheet,
        )
        FriendsSheet.COLOR -> uiState.myColor?.let { color ->
            StoneColorSheet(
                selected = color,
                message = uiState.message,
                onPick = viewModel::pickColor,
                onDismiss = viewModel::closeSheet,
            )
        }
        null -> Unit
    }
}

/**
 * The group being shown, as its name with a drop-down arrow beside the title. The menu lists every
 * group and the way to add one: one quiet control instead of a row of chips.
 */
@Composable
private fun GroupMenu(
    groups: List<GroupInfo>,
    selected: GroupInfo,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val labels = groupLabels(groups)
    var open by remember { mutableStateOf(false) }
    Box {
        val label = labels.getValue(selected.id)
        // A group that is still just its invite code shows it as the data it is.
        OutlinedWordButton(
            text = label.text,
            onClick = { open = true },
            trailingIcon = MonolithIcons.ChevronDown,
            mono = label.isCode,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            groups.forEach { group ->
                val label = labels.getValue(group.id)
                DropdownMenuItem(
                    text = { Text(label.text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (group.id == selected.id) {
                        { Icon(MonolithIcons.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onSelect(group.id)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.friends_add_group)) },
                leadingIcon = { Icon(MonolithIcons.Add, contentDescription = null) },
                onClick = {
                    open = false
                    onAdd()
                },
            )
        }
    }
}

private fun windowLabelRes(window: BoardWindow): Int = when (window) {
    BoardWindow.DAY -> R.string.time_saved_day
    BoardWindow.WEEK -> R.string.time_saved_week
    BoardWindow.MONTH -> R.string.time_saved_month
}

/** Creating or joining shares everything; what a group sees is adjusted afterwards in its settings. */
internal val ShareAll = ShareSettings(saved = true, streak = true, pauses = true, apps = true)

@Composable
private fun JoinContent(busy: Boolean, knownName: String, viewModel: FriendsViewModel) {
    // Setup asks for the name. Only an install set up before it did has none, and asks here.
    val askName = knownName.isEmpty()
    var name by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var showRestore by rememberSaveable { mutableStateOf(false) }
    val nameValid = !askName || isValidDisplayName(name)
    val newName = name.takeIf { askName }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.friends_intro), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.friends_intro_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (askName) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(DISPLAY_NAME_MAX_LENGTH) },
            label = { Text(stringResource(R.string.friends_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = inviteCode,
            onValueChange = { inviteCode = it.take(12) },
            label = { Text(stringResource(R.string.friends_invite_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { viewModel.join(inviteCode, ShareAll, newName) }, enabled = nameValid && inviteCode.isNotBlank() && !busy) {
            Text(stringResource(R.string.friends_join))
        }
    }
    HorizontalDivider()
    GlassButton(
        text = stringResource(R.string.friends_create),
        onClick = { viewModel.create(ShareAll, newName) },
        enabled = nameValid && !busy,
        modifier = Modifier.fillMaxWidth(),
    )
    // The same restore as Settings: a code with a backup brings back history and setup too.
    TextButton(onClick = { showRestore = true }) { Text(stringResource(R.string.friends_restore)) }
    if (showRestore) RestoreDialog(onDismiss = { showRestore = false })
}

@Composable
internal fun ShareToggles(share: ShareSettings, busy: Boolean, failed: Boolean, onChange: (ShareSettings) -> Unit) {
    // The switches stay enabled while a save is in flight: disabled switches recolor so that
    // on reads as off, and every row would flash inverted for the length of the request.
    // The tapped row shows its new value at once. It follows [share] again when the saved
    // value lands (busy clears a moment before that) or when the save fails.
    var shown by remember { mutableStateOf(share) }
    LaunchedEffect(share, failed) { shown = share }
    val set: (ShareSettings) -> Unit = { next ->
        if (!busy) {
            shown = next
            onChange(next)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroup {
            SettingsToggleRow(stringResource(R.string.friends_share_saved), shown.saved, { set(shown.copy(saved = it)) })
            SettingsDivider(startInset = 0.dp)
            SettingsToggleRow(stringResource(R.string.friends_share_streak), shown.streak, { set(shown.copy(streak = it)) })
            SettingsDivider(startInset = 0.dp)
            SettingsToggleRow(stringResource(R.string.friends_share_pauses), shown.pauses, { set(shown.copy(pauses = it)) })
            SettingsDivider(startInset = 0.dp)
            SettingsToggleRow(stringResource(R.string.friends_share_apps), shown.apps, { set(shown.copy(apps = it)) })
        }
        Text(
            stringResource(R.string.friends_share_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BoardContent(
    uiState: FriendsUiState,
    group: GroupInfo,
    viewModel: FriendsViewModel,
    pulling: Boolean,
    onOpenApps: (BoardRow) -> Unit,
) {
    // The first fetch of a board, before any row: hold its place. A pull already shows its own spinner.
    AnimatedVisibility(
        visible = uiState.boardStatus == BoardStatus.LOADING && uiState.rows.isEmpty() && !pulling,
        enter = fadeIn(tween(durationMillis = 300, delayMillis = BOARD_SPINNER_DELAY_MILLIS)),
        // The rows take this place as they land; a fading spinner would push them down meanwhile.
        exit = ExitTransition.None,
    ) {
        Box(Modifier.fillMaxWidth().height(BoardLoadingHeight), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
    }
    if (uiState.boardStatus == BoardStatus.FAILED) {
        Text(stringResource(R.string.friends_board_failed))
        OutlinedButton(onClick = { viewModel.refresh() }) { Text(stringResource(R.string.friends_retry)) }
    }
    if (group.memberCount <= 1) AloneCard(group.inviteCode)
    if (uiState.rows.isNotEmpty()) {
        Column {
            uiState.rows.forEachIndexed { index, row ->
                if (index > 0) SettingsDivider(startInset = 0.dp)
                val key = memberKey(row)
                BoardRowItem(
                    row = row,
                    nowMillis = uiState.nowMillis,
                    window = uiState.window,
                    expanded = uiState.expanded == key,
                    onToggle = { viewModel.toggleExpanded(key) },
                    onOpenApps = { onOpenApps(row) },
                )
            }
        }
    }
    // The group's actions, under the board. Adding another group lives in the group menu.
    val context = LocalContext.current
    SettingsGroup {
        uiState.myColor?.let { color ->
            SettingsRow(
                MonolithIcons.Stone,
                stringResource(R.string.friends_color),
                { viewModel.openSheet(FriendsSheet.COLOR) },
                trailing = { StoneSwatch(color, 20.dp) },
            )
            SettingsDivider()
        }
        SettingsRow(MonolithIcons.Share, stringResource(R.string.friends_invite_share), { shareInvite(context, group.inviteCode) })
        SettingsDivider()
        SettingsRow(MonolithIcons.Tune, stringResource(R.string.friends_group_settings), { viewModel.openSheet(FriendsSheet.SETTINGS) })
    }
}

/** A group of one has no board to speak of yet: the invite is the next step, so it leads. */
@Composable
private fun AloneCard(inviteCode: String) {
    val context = LocalContext.current
    val copier = rememberInviteCopier()
    SettingsGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.friends_alone_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.friends_alone_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.friends_invite_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(inviteCode, style = MaterialTheme.typography.headlineMedium.mono())
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(
                    text = stringResource(if (copier.copied) R.string.friends_copied else R.string.friends_copy),
                    onClick = { copier.copy(inviteCode) },
                    leadingIcon = if (copier.copied) MonolithIcons.Check else MonolithIcons.Copy,
                    modifier = Modifier.weight(1f),
                )
                GlassButton(
                    text = stringResource(R.string.friends_share),
                    onClick = { shareInvite(context, inviteCode) },
                    leadingIcon = MonolithIcons.Share,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private val RankWidth = 28.dp
private val BoardLoadingHeight = 120.dp

/**
 * One member: rank, name, the live dot, time. One muted line under the name carries what the old
 * readouts and icons did, in words. When they share their blocked apps the whole row opens them.
 */
@Composable
private fun BoardRowItem(
    row: BoardRow,
    nowMillis: Long,
    window: BoardWindow,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenApps: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val expands = boardRowExpands(row, nowMillis)
    val fact = boardRowPrimaryFact(row, nowMillis)?.let { detailText(it, window, nowMillis) }
    // The lit stone says who is locked in; TalkBack hears it on the row.
    val activeLabel = stringResource(R.string.block_mode_active)
    Column(Modifier.fillMaxWidth().animateContentSize(animationSpec = tween(if (rememberAnimationsEnabled()) 220 else 0))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expands) Modifier.clickable(onClick = onToggle) else Modifier)
                .then(if (showsLiveDot(row)) Modifier.semantics { stateDescription = activeLabel } else Modifier)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A hidden rank leaves its column empty: the names still line up, and nothing reads as a value.
            Text(
                row.rank?.toString().orEmpty(),
                style = MaterialTheme.typography.bodySmall.mono(),
                color = muted,
                modifier = Modifier.width(RankWidth),
            )
            Column(modifier = Modifier.weight(1f)) {
                // Your own row carries the same "you" your stone does, after the name friends see.
                // On the baseline: bottom-aligned, the smaller line box sat the suffix below the name.
                Row {
                    Text(
                        row.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (row.isMe) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                    )
                    if (row.isMe) {
                        Text(
                            " · " + stringResource(R.string.friends_you),
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
                if (fact != null) {
                    Text(fact, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            row.savedMillis?.let { saved ->
                Spacer(Modifier.width(12.dp))
                Text(formatDuration(saved), style = MaterialTheme.typography.bodyLarge.mono())
            }
            if (expands) {
                Icon(
                    if (expanded) MonolithIcons.ChevronUp else MonolithIcons.ChevronDown,
                    contentDescription = null,
                    tint = muted,
                    modifier = Modifier.padding(start = 4.dp).size(20.dp),
                )
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(start = RankWidth, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                boardRowExpandedFacts(row, nowMillis).forEach { detail ->
                    val (label, value) = factLine(detail, nowMillis)
                    // Mono for figures only: "2 hours ago" in mono spread its words apart.
                    val valueStyle = MaterialTheme.typography.bodyMedium.let { if (detail.isFigure) it.mono() else it }
                    Row(Modifier.fillMaxWidth()) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.weight(1f))
                        Text(value, style = valueStyle, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
                if (boardRowOpensApps(row)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenApps)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.friends_row_apps),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(MonolithIcons.ChevronRight, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** An expanded row's line: what the fact is, and its value. */
@Composable
private fun factLine(detail: RowDetail, nowMillis: Long): Pair<String, String> = when (detail) {
    RowDetail.NotSharing -> stringResource(R.string.friends_row_not_sharing) to ""
    is RowDetail.Streak -> stringResource(R.string.friends_fact_streak) to formatDuration(detail.millis)
    is RowDetail.Bypasses -> stringResource(R.string.friends_fact_bypasses) to detail.count.toString()
    is RowDetail.Unlocks -> stringResource(R.string.friends_fact_unlocks) to detail.count.toString()
    is RowDetail.Apps -> stringResource(R.string.friends_fact_apps) to detail.count.toString()
    RowDetail.NeverSynced -> stringResource(R.string.friends_fact_synced) to stringResource(R.string.friends_row_never_synced)
    is RowDetail.SyncedAt -> stringResource(R.string.friends_fact_synced) to formatRelativeTime(detail.atMillis, nowMillis, appLocale())
}

@Composable
private fun detailText(detail: RowDetail, window: BoardWindow, nowMillis: Long): String = when (detail) {
    RowDetail.NotSharing -> stringResource(R.string.friends_row_not_sharing)
    is RowDetail.Streak -> stringResource(R.string.friends_detail_streak, formatDuration(detail.millis))
    is RowDetail.Bypasses -> pluralStringResource(R.plurals.friends_detail_bypasses, detail.count, detail.count)
    is RowDetail.Unlocks -> pluralStringResource(R.plurals.friends_detail_unlocks, detail.count, detail.count)
    is RowDetail.Apps -> pluralStringResource(R.plurals.friends_detail_apps, detail.count, detail.count)
    RowDetail.NeverSynced -> stringResource(R.string.friends_row_never_synced)
    is RowDetail.SyncedAt -> formatRelativeTime(detail.atMillis, nowMillis, appLocale())
}

/**
 * Material 1.2 jumps the indicator when a refresh starts (an overshot pull snaps back to the
 * threshold) and when it ends (gone at once). Follow the finger exactly, ease only those jumps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberEasedPullOffset(state: PullToRefreshState): State<Float> {
    val eased = remember { Animatable(0f) }
    LaunchedEffect(state) {
        var wasRefreshing = state.isRefreshing
        snapshotFlow { state.isRefreshing to state.verticalOffset }.collectLatest { (refreshing, target) ->
            if (refreshing != wasRefreshing) {
                wasRefreshing = refreshing
                eased.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
            } else {
                eased.snapTo(target)
            }
        }
    }
    return eased.asState()
}

/** One slot per member in the circle, and the width each name gets under its stone. */
private val SlotWidth = 56.dp
private val CircleHeight = 92.dp
/** The ground content's side padding: the names row bleeds out by this to line up with the stones. */
private val GroundInset = 24.dp
/** Where the horizon sits before anything is measured. */
private val DefaultHorizon = 160.dp
private val MemberStoneHeight = 64.dp
/** Your own dark stone lighting up while you pick its colour, and going out after. */
private const val ColorPreviewMillis = 500

/**
 * [count] slots spread across the screen's width, scrolling sideways with [scroll] once they no
 * longer fit. The stones and the names under them both use it, with the same [scroll], so they
 * line up. [bleed] widens the row past its parent's padding by that much on each side.
 */
@Composable
private fun CircleRow(
    count: Int,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    bleed: Dp = 0.dp,
    slot: @Composable (Int) -> Unit,
) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val extra = bleed.roundToPx()
                val wide = constraints.copy(
                    minWidth = constraints.minWidth + 2 * extra,
                    maxWidth = constraints.maxWidth + 2 * extra,
                )
                val placeable = measurable.measure(wide)
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
            },
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scroll)
                .widthIn(min = maxWidth)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            repeat(count) { slot(it) }
        }
    }
}

/** A member's stone standing at the foot of [slot], its [light] in their [color] with a glow at its foot. */
private fun DrawScope.drawMemberStone(slot: Rect, light: StoneLightFrame, color: Color, cache: StonePathCache) {
    val height = MemberStoneHeight.toPx()
    val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
    val centre = slot.center.x
    if (light.climb > 0f) {
        val glowWidth = 70.dp.toPx()
        val glowHeight = 14.dp.toPx()
        val foot = Offset(centre, slot.bottom)
        scale(scaleX = 1f, scaleY = glowHeight / glowWidth, pivot = foot) {
            drawCircle(
                brush = Brush.radialGradient(0f to color.copy(alpha = 0.9f * light.climb), 0.7f to Color.Transparent, center = foot, radius = glowWidth / 2f),
                radius = glowWidth / 2f,
                center = foot,
            )
        }
    }
    val slab = Rect(centre - width / 2f, slot.bottom - height, centre + width / 2f, slot.bottom)
    drawStoneAt(slab, light, 1f, cache, color = color, core = color)
}
