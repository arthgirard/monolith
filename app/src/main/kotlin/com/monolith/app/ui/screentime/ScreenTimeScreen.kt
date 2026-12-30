package com.monolith.app.ui.screentime

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.monolith.app.R
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.ui.components.GroupLabel
import com.monolith.app.ui.components.SettingsToggleRow
import com.monolith.app.ui.components.glass.SceneScaffold
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StonePathCache
import com.monolith.app.ui.components.stone.drawStoneAt
import com.monolith.app.ui.home.rememberHoldHaptics
import com.monolith.app.ui.theme.DisabledAlpha
import com.monolith.app.ui.theme.mono
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatLimit

/** The screen's side margin, which the horizon runs past to both edges. */
private val PageMargin = 24.dp

/** The screen time alert: whether it comes, and the limit, set by moving the stone. Kept as it is changed. */
@Composable
fun ScreenTimeScreen(
    onBack: () -> Unit,
    viewModel: ScreenTimeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.refreshWhileVisible() }
    }

    SceneScaffold(
        title = stringResource(R.string.screen_time_title),
        onBack = onBack,
        subtitle = stringResource(R.string.screen_time_subtitle),
    ) {
        val state = uiState ?: return@SceneScaffold
        val enabled = state.settings.enabled
        val limit = state.settings.limitMinutes

        SettingsToggleRow(
            label = stringResource(R.string.screen_time_alert_me),
            checked = enabled,
            onCheckedChange = viewModel::setEnabled,
        )

        Column(Modifier.alpha(if (enabled) 1f else DisabledAlpha)) {
            GroupLabel(stringResource(R.string.screen_time_limit_label))
            Text(
                formatLimit(limit),
                style = MaterialTheme.typography.displaySmall.mono().copy(fontWeight = FontWeight.Normal, letterSpacing = (-1).sp),
                color = MaterialTheme.colorScheme.onBackground,
                // The stone below says it to TalkBack, with a way to change it.
                modifier = Modifier.clearAndSetSemantics {},
            )
            LimitHorizon(
                limitMinutes = limit,
                todayMillis = state.todayMillis,
                enabled = enabled,
                onMove = viewModel::moveLimit,
                onDone = viewModel::save,
                modifier = Modifier.bleed(PageMargin),
            )
        }

        val alertAt = formatLimit(ScreenTimeAlertRule.alertMinutes(limit))
        val today = formatDuration(state.todayMillis ?: 0L)
        Text(
            when (state.note) {
                ScreenTimeNote.OFF -> stringResource(R.string.screen_time_note_off)
                ScreenTimeNote.NEXT -> stringResource(R.string.screen_time_note_next, alertAt, today)
                ScreenTimeNote.NEXT_UNKNOWN -> stringResource(R.string.screen_time_note_next_unknown, alertAt)
                ScreenTimeNote.TOMORROW -> stringResource(R.string.screen_time_note_tomorrow, today)
                ScreenTimeNote.WAITING -> stringResource(R.string.screen_time_note_waiting, today)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

/** Lets this run [margin] past its parent on both sides. */
private fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + 2 * extra, maxWidth = constraints.maxWidth + 2 * extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

private val StoneHeight = 88.dp
private val AboveStone = 8.dp
private val HoursHeight = 32.dp
private const val HOURS = ScreenTimeSettings.MAX_LIMIT_MINUTES / 60

/** Midnight stands on the page's margin; the eighth hour far enough in for the whole stone. */
private val ScaleStart = PageMargin
private val ScaleEnd = 40.dp

/** The hours at [x] on a scale from [start] to [end], and back. */
internal fun hoursAt(x: Float, start: Float, end: Float): Float = (x - start) / (end - start) * HOURS
internal fun xOfHours(hours: Float, start: Float, end: Float): Float = start + hours / HOURS * (end - start)

/**
 * The day as a horizon across the page, marked in hours, the stone standing at the limit. Drag it,
 * or touch where it should go; it steps by half hours. The coloured line is today so far.
 */
@Composable
private fun LimitHorizon(
    limitMinutes: Int,
    todayMillis: Long?,
    enabled: Boolean,
    onMove: (Int) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lit = isLockedInTheme()
    val haptics = rememberHoldHaptics()
    val limitNow by rememberUpdatedState(limitMinutes)
    val move by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    val stoneHours by animateFloatAsState(
        limitMinutes / 60f,
        tween(if (rememberAnimationsEnabled()) 90 else 0),
        label = "limit",
    )
    val density = LocalDensity.current
    val start = with(density) { ScaleStart.toPx() }
    val endInset = with(density) { ScaleEnd.toPx() }
    val label = stringResource(R.string.screen_time_limit_label)
    val measurer = rememberTextMeasurer()
    val hourStyle = MaterialTheme.typography.labelMedium.mono().copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.tertiary
    val horizonColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
    val stoneCache = remember { StonePathCache() }

    fun pick(minutes: Int) {
        if (minutes == limitNow) return
        haptics.tick(0.3f)
        move(minutes)
    }

    val touch = if (!enabled) {
        Modifier
    } else {
        Modifier
            // The far hours sit near the edge, where a drag would otherwise be Android's back.
            .systemGestureExclusion()
            .pointerInput(Unit) {
                detectTapGestures { at ->
                    pick(ScreenTimeSettings.snap(hoursAt(at.x, start, size.width - endInset)))
                    done()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = { done() }, onDragCancel = { done() }) { change, _ ->
                    change.consume()
                    pick(ScreenTimeSettings.snap(hoursAt(change.position.x, start, size.width - endInset)))
                }
            }
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(AboveStone + StoneHeight + HoursHeight)
            .then(touch)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = formatLimit(limitMinutes)
                val low = ScreenTimeSettings.MIN_LIMIT_MINUTES
                val high = ScreenTimeSettings.MAX_LIMIT_MINUTES
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = limitMinutes.toFloat(),
                    range = low.toFloat()..high.toFloat(),
                    steps = (high - low) / ScreenTimeSettings.STEP_MINUTES - 1,
                )
                if (enabled) {
                    setProgress { minutes ->
                        val picked = ScreenTimeSettings.snap(minutes / 60f)
                        if (picked == limitNow) return@setProgress false
                        move(picked)
                        done()
                        true
                    }
                } else {
                    disabled()
                }
            },
    ) {
        val end = size.width - endInset
        val horizon = (AboveStone + StoneHeight).toPx()
        val hairline = 1.dp.toPx()
        drawRect(horizonColor, Offset(0f, horizon), Size(size.width, hairline))

        for (hour in 1..HOURS) {
            val text = measurer.measure(hour.toString(), hourStyle)
            val x = xOfHours(hour.toFloat(), start, end)
            drawText(text, topLeft = Offset(x - text.size.width / 2f, size.height - text.size.height))
        }

        if (todayMillis != null) {
            val thick = 3.dp.toPx()
            val x = xOfHours(todayMillis / 3_600_000f, start, end).coerceAtMost(size.width)
            drawRect(lineColor, Offset(0f, horizon + hairline - thick), Size(x, thick))
        }

        val height = StoneHeight.toPx()
        val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
        val x = xOfHours(stoneHours, start, end)
        val slab = Rect(x - width / 2f, horizon - height, x + width / 2f, horizon)
        drawStoneAt(slab, if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark, 1f, stoneCache)
    }
}
