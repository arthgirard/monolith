package com.monolith.app.ui.alerts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.app.R
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StonePathCache
import com.monolith.app.ui.components.stone.drawStoneAt
import com.monolith.app.ui.home.rememberHoldHaptics
import com.monolith.app.ui.theme.mono
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import com.monolith.app.util.formatLimit
import kotlinx.coroutines.delay

/** The marks and hours under the horizon: how far this reaches past the scene's foot. */
val HoursHeight = 36.dp

private val StoneHeight = 88.dp
private val AboveStone = 16.dp

/** Midnight stands on the page's margin; the last hour far enough in for the whole stone. */
private val ScaleStart = 24.dp
private val ScaleEnd = 40.dp

/** How near the stone a touch takes hold of it. */
private val Reach = 44.dp
private val Lift = 4.dp

private const val HOURS = ScreenTimeSettings.MAX_LIMIT_MINUTES / 60
private const val LEAST_HOURS = ScreenTimeSettings.MIN_LIMIT_MINUTES / 60f

/** The hours at [x] on a scale from [start] to [end], and back. */
internal fun hoursAt(x: Float, start: Float, end: Float): Float = (x - start) / (end - start) * HOURS
internal fun xOfHours(hours: Float, start: Float, end: Float): Float = start + hours / HOURS * (end - start)

/** Where the stone goes with the finger at [x]: [grip] is how far beside its middle it was taken. */
internal fun draggedHours(x: Float, grip: Float, start: Float, end: Float): Float =
    hoursAt(x - grip, start, end).coerceIn(LEAST_HOURS, HOURS.toFloat())

/** The hours a tap at [x] asks for, or null beside the scale, where an edge swipe that came to nothing lands. */
internal fun tappedHours(x: Float, start: Float, end: Float): Float? {
    val halfStep = (end - start) / HOURS * ScreenTimeSettings.STEP_MINUTES / 60f / 2f
    return hoursAt(x, start, end).takeIf { x in start..end + halfStep }
}

/**
 * The limit as a stone on the page's horizon, the time riding above it, the hours marked below.
 * Take hold of the stone and it follows the finger, the limit going by quarter hours; tap the
 * scale and it comes over. Any other swipe passes it by. The coloured line is today so far.
 */
@Composable
fun LimitHorizon(
    limitMinutes: Int,
    todayMillis: Long?,
    enabled: Boolean,
    showsHint: Boolean,
    onHintShown: () -> Unit,
    onMove: (Int) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lit = isLockedInTheme()
    val haptics = rememberHoldHaptics()
    val animates = rememberAnimationsEnabled()
    val limitNow by rememberUpdatedState(limitMinutes)
    val move by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    val hintShown by rememberUpdatedState(onHintShown)

    /** Where the finger has the stone, between the marks. */
    var dragged by remember { mutableStateOf<Float?>(null) }
    var held by remember { mutableStateOf(false) }
    val stoneHours by animateFloatAsState(
        dragged ?: (limitMinutes / 60f),
        if (dragged != null || !animates) snap() else tween(160),
        label = "limit",
    )
    val hold by animateFloatAsState(if (held) 1f else 0f, if (animates) tween(160) else snap(), label = "hold")
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(showsHint, enabled) {
        if (!showsHint || !enabled) return@LaunchedEffect
        if (animates) {
            delay(700)
            nudge.animateTo(0f, keyframes {
                durationMillis = 1100
                14f at 275
                -10f at 715
            })
        }
        hintShown()
    }

    val density = LocalDensity.current
    val start = with(density) { ScaleStart.toPx() }
    val endInset = with(density) { ScaleEnd.toPx() }
    val label = stringResource(R.string.screen_time_limit_label)
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val hourStyle = MaterialTheme.typography.labelMedium.mono().copy(color = colors.onSurfaceVariant)
    val limitStyle = MaterialTheme.typography.displaySmall.mono()
        .copy(fontWeight = FontWeight.Normal, letterSpacing = (-1).sp, color = colors.onBackground)
    val limitText = remember(limitMinutes, limitStyle, measurer) { measurer.measure(formatLimit(limitMinutes), limitStyle, maxLines = 1) }
    val stoneCache = remember { StonePathCache() }

    fun pick(hours: Float) {
        val minutes = ScreenTimeSettings.snap(hours)
        if (minutes == limitNow) return
        haptics.tick(0.3f)
        move(minutes)
    }

    val touch = if (!enabled) {
        Modifier
    } else {
        Modifier
            .pointerInput(start, endInset) {
                val reach = Reach.toPx()
                awaitEachGesture {
                    val end = size.width - endInset
                    val down = awaitFirstDown()
                    val beside = down.position.x - xOfHours(limitNow / 60f, start, end)
                    if (kotlin.math.abs(beside) > reach) {
                        // Away from the stone only a tap on the scale counts: a swipe here is on its way
                        // somewhere else, Android's back from the edge above all.
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                        tappedHours(down.position.x, start, end)?.let {
                            pick(it)
                            done()
                        }
                        return@awaitEachGesture
                    }
                    val before = limitNow
                    held = true
                    try {
                        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (slop != null) {
                            fun follow(x: Float) {
                                val hours = draggedHours(x, beside, start, end)
                                dragged = hours
                                pick(hours)
                            }
                            follow(slop.position.x)
                            val letGo = horizontalDrag(slop.id) { change ->
                                change.consume()
                                follow(change.position.x)
                            }
                            // Taken away by Android (a back swipe begun on the stone): as if never touched.
                            if (!letGo) move(before)
                            done()
                        }
                    } finally {
                        dragged = null
                        held = false
                    }
                }
            }
    }

    val numberHeight = with(density) { limitText.size.height.toDp() }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(numberHeight + AboveStone + StoneHeight + Lift + HoursHeight)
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
        val horizon = size.height - HoursHeight.toPx()
        val hairline = 1.dp.toPx()

        for (minutes in ScreenTimeSettings.MIN_LIMIT_MINUTES..ScreenTimeSettings.MAX_LIMIT_MINUTES step ScreenTimeSettings.STEP_MINUTES) {
            val x = xOfHours(minutes / 60f, start, end)
            val onHour = minutes % 60 == 0
            drawRect(
                colors.onSurfaceVariant,
                Offset(x - hairline / 2f, horizon),
                Size(hairline, (if (onHour) 10.dp else 6.dp).toPx()),
                alpha = if (onHour) 1f else 0.6f,
            )
            if (onHour) {
                val text = measurer.measure(formatLimit(minutes), hourStyle)
                drawText(text, topLeft = Offset(x - text.size.width / 2f, horizon + 16.dp.toPx()))
            }
        }

        if (todayMillis != null) {
            val thick = 3.dp.toPx()
            val x = xOfHours(todayMillis / 3_600_000f, start, end).coerceAtMost(size.width)
            drawRect(colors.tertiary, Offset(0f, horizon + hairline - thick), Size(x, thick))
        }

        val height = StoneHeight.toPx()
        val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
        val x = xOfHours(stoneHours, start, end) + nudge.value.dp.toPx()
        val foot = horizon - hold * Lift.toPx()
        drawStoneAt(
            Rect(x - width / 2f, foot - height, x + width / 2f, foot),
            if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark,
            1f,
            stoneCache,
        )

        // Arrows either side while there is that way to go, stepping aside when it is held.
        if (enabled) {
            val color = lerp(colors.onSurfaceVariant, colors.onBackground, hold)
            val away = width / 2f + (18.dp + 6.dp * hold).toPx()
            val middle = foot - 42.dp.toPx()
            if (limitMinutes > ScreenTimeSettings.MIN_LIMIT_MINUTES) drawArrow(Offset(x - away, middle), toRight = false, color)
            if (limitMinutes < ScreenTimeSettings.MAX_LIMIT_MINUTES) drawArrow(Offset(x + away, middle), toRight = true, color)
        }

        // The time over the stone, kept inside the margins.
        val numberWidth = limitText.size.width.toFloat()
        val numberX = (x - numberWidth / 2f).coerceIn(start, maxOf(start, size.width - start - numberWidth))
        drawText(limitText, topLeft = Offset(numberX, foot - height - AboveStone.toPx() - limitText.size.height))
    }
}

/** The groove chevron at 20dp, round [center]. */
private fun DrawScope.drawArrow(center: Offset, toRight: Boolean, color: Color) {
    val half = 2.5.dp.toPx() * if (toRight) 1f else -1f
    val tall = 5.dp.toPx()
    val path = Path().apply {
        moveTo(center.x - half, center.y - tall)
        lineTo(center.x + half, center.y)
        lineTo(center.x - half, center.y + tall)
    }
    drawPath(path, color, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Square))
}
