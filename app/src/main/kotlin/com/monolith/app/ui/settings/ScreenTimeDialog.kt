package com.monolith.app.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.app.R
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.ui.components.glass.GlassAlertDialog
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StonePathCache
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.components.stone.drawStoneAt
import com.monolith.app.ui.home.rememberHoldHaptics
import com.monolith.app.ui.theme.DisabledAlpha
import com.monolith.app.ui.theme.GlassControlShape
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.theme.mono
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatLimit

/** What the panel says will happen with [settings], given [todayMillis] on the phone so far (null: unknown). */
internal enum class ScreenTimeNote { OFF, NEXT, NEXT_UNKNOWN, TOMORROW }

internal fun screenTimeNote(settings: ScreenTimeSettings, todayMillis: Long?): ScreenTimeNote = when {
    !settings.enabled -> ScreenTimeNote.OFF
    todayMillis == null -> ScreenTimeNote.NEXT_UNKNOWN
    ScreenTimeAlertRule.startsTomorrow(settings, todayMillis) -> ScreenTimeNote.TOMORROW
    else -> ScreenTimeNote.NEXT
}

/** The screen time alert's panel: whether it comes, and the limit, set by moving the stone. */
@Composable
fun ScreenTimeDialog(
    current: ScreenTimeSettings,
    todayMillis: Long?,
    onSave: (ScreenTimeSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    var enabled by rememberSaveable { mutableStateOf(current.enabled) }
    var limit by rememberSaveable { mutableIntStateOf(current.limitMinutes) }
    val picked = ScreenTimeSettings(enabled, limit)

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.screen_time_title)) },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = enabled, role = Role.Switch, onValueChange = { enabled = it }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.screen_time_alert_me),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = enabled, onCheckedChange = null)
            }
            LimitHorizon(
                limitMinutes = limit,
                todayMillis = todayMillis,
                enabled = enabled,
                onChange = { limit = it },
                modifier = Modifier.padding(top = 16.dp),
            )
            val alertAt = formatLimit(ScreenTimeAlertRule.alertMinutes(limit))
            val today = formatDuration(todayMillis ?: 0L)
            Text(
                when (screenTimeNote(picked, todayMillis)) {
                    ScreenTimeNote.OFF -> stringResource(R.string.screen_time_note_off)
                    ScreenTimeNote.NEXT -> stringResource(R.string.screen_time_note_next, alertAt, today)
                    ScreenTimeNote.NEXT_UNKNOWN -> stringResource(R.string.screen_time_note_next_unknown, alertAt)
                    ScreenTimeNote.TOMORROW -> stringResource(R.string.screen_time_note_tomorrow, today)
                },
                // Two lines' room whatever it says, so the panel keeps its height as the stone moves.
                minLines = 2,
                modifier = Modifier.padding(top = 16.dp),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(picked) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val HorizonBoxHeight = 136.dp
private val GroundHeight = 30.dp
private val LimitStoneHeight = 58.dp
private const val HOURS = ScreenTimeSettings.MAX_LIMIT_MINUTES / 60

/** Midnight sits this far in from the left, the eighth hour this far from the right. */
private val ScaleStart = 8.dp
private val ScaleEnd = 20.dp

/** The hours at [x] on a scale from [start] to [end], and back. */
internal fun hoursAt(x: Float, start: Float, end: Float): Float = (x - start) / (end - start) * HOURS
internal fun xOfHours(hours: Float, start: Float, end: Float): Float = start + hours / HOURS * (end - start)

/**
 * The day as a horizon marked in hours, the stone standing at the limit. Drag it, or touch where
 * it should go; it steps by half hours. The coloured line is today so far.
 */
@Composable
private fun LimitHorizon(
    limitMinutes: Int,
    todayMillis: Long?,
    enabled: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val night = isLockedInTheme()
    val haptics = rememberHoldHaptics()
    val limitNow by rememberUpdatedState(limitMinutes)
    val change by rememberUpdatedState(onChange)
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
    val hourStyle = MaterialTheme.typography.labelSmall.mono().copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.tertiary
    val stoneCache = remember { StonePathCache() }

    fun pick(minutes: Int) {
        if (minutes == limitNow) return
        haptics.tick(0.3f)
        change(minutes)
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(HorizonBoxHeight)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clip(GlassControlShape)
            .then(
                if (!enabled) Modifier else Modifier.pointerInput(Unit) {
                    fun pickAt(x: Float) = pick(ScreenTimeSettings.snap(hoursAt(x, start, size.width - endInset)))
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        pickAt(down.position.x)
                        while (true) {
                            val touch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!touch.pressed) break
                            if (touch.positionChange() != Offset.Zero) {
                                touch.consume()
                                pickAt(touch.position.x)
                            }
                        }
                    }
                },
            )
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
                        (picked != limitNow).also { if (it) change(picked) }
                    }
                } else {
                    disabled()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val end = size.width - endInset
            val horizon = size.height - GroundHeight.toPx()
            drawSceneSky(horizon, if (night) 1f else 0f)

            for (hour in 1..HOURS) {
                val text = measurer.measure(hour.toString(), hourStyle)
                val x = xOfHours(hour.toFloat(), start, end)
                drawText(text, topLeft = Offset(x - text.size.width / 2f, horizon + (size.height - horizon - text.size.height) / 2f))
            }

            if (todayMillis != null) {
                val x = xOfHours(todayMillis / 3_600_000f, start, end).coerceAtMost(size.width)
                val thick = 3.dp.toPx()
                drawRect(lineColor, Offset(0f, horizon - thick), Size(x, thick))
            }

            val height = LimitStoneHeight.toPx()
            val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
            val x = xOfHours(stoneHours, start, end)
            val slab = Rect(x - width / 2f, horizon - height, x + width / 2f, horizon)
            drawStoneAt(slab, if (night) StoneLightFrame.Lit else StoneLightFrame.Dark, 1f, stoneCache)
        }
        Text(
            formatLimit(limitMinutes),
            style = MaterialTheme.typography.headlineLarge.mono().copy(fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-1).sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
        )
    }
}
