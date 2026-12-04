package com.monolith.app.ui.timesaved

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.sp
import com.monolith.app.ui.components.HairlineAlpha
import com.monolith.app.ui.components.glass.SegmentedPicker
import com.monolith.app.ui.components.glass.LocalSceneBackdrop
import com.monolith.app.ui.components.glass.TabPillReservedHeight
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.components.glass.rememberSceneBackdrop
import com.monolith.app.ui.components.glass.sceneBackdrop
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.Canvas
import com.monolith.app.ui.theme.mono
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.domain.model.TimePeriodType
import com.monolith.app.domain.model.TimeSavedBucket
import com.monolith.app.util.appLocale
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatSkeleton
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TimeSavedScreen(
    viewModel: TimeSavedViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val lockedIn = isLockedInTheme()
    val animations = rememberAnimationsEnabled()
    val night by animateFloatAsState(if (lockedIn) 1f else 0f, tween(if (animations) 600 else 0), label = "night")

    // The bars stand in the scene itself, so the panel over their feet blurs them too. The chart's
    // slot in the layout is measured in window space and drawn in the scene's.
    var chartInWindow by remember { mutableStateOf(Rect.Zero) }
    val barColors = HorizonBarColors(
        current = MaterialTheme.colorScheme.tertiary,
        other = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.30f),
        empty = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f),
        glowAlpha = if (lockedIn) 0.70f else 0.55f,
    )
    val buckets = uiState.buckets
    val highlight = uiState.currentBucketIndex
    var sceneOrigin by remember { mutableStateOf(Offset.Zero) }
    val backdrop = rememberSceneBackdrop {
        val chart = chartInWindow.translate(-sceneOrigin)
        val horizon = if (chart.height > 0f) chart.bottom else size.height * 0.55f
        drawSceneSky(horizon, night)
        if (chart.height > 0f) drawHorizonBars(buckets, chart, highlight, barColors, barScale(uiState.periodType, buckets))
    }

    CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { sceneOrigin = it.positionInWindow() }
                .sceneBackdrop(backdrop),
        ) {
            Text(
                stringResource(R.string.time_saved_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
            )
            val periods = listOf(TimePeriodType.DAY, TimePeriodType.WEEK, TimePeriodType.MONTH, TimePeriodType.YEAR)
            SegmentedPicker(
                items = periods,
                selected = uiState.periodType,
                label = { stringResource(periodLabelRes(it)) },
                onSelect = viewModel::selectPeriodType,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::goToPrevious) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.time_saved_previous))
                }
                Text(periodLabel(uiState.periodType, uiState.anchorDate), style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = viewModel::goToNext, enabled = uiState.canGoNext) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.time_saved_next))
                }
            }

            // The period's one number, in the sky, and how it compares with the one before.
            Column(Modifier.padding(horizontal = 24.dp)) {
                if (uiState.totalMillis == 0L) {
                    Text(
                        stringResource(R.string.time_saved_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                } else {
                    // No visible label: the number is the screen's subject. TalkBack still hears what it is.
                    val totalDescription = stringResource(R.string.time_saved_total_label) + ", " + formatDuration(uiState.totalMillis)
                    Text(
                        formatDuration(uiState.totalMillis),
                        style = MaterialTheme.typography.displaySmall.mono().copy(fontWeight = FontWeight.Normal, fontSize = 40.sp, letterSpacing = (-1).sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = totalDescription },
                    )
                    comparisonText(uiState)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // The chart's slot: the scene draws the bars here, standing on the horizon at its foot.
            // Nothing is drawn over the bars: the labels and records start below the horizon. It
            // takes whatever height the screen has left, so the page has no empty ground under the
            // records and the bars get the room to show a difference.
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = ChartInset, vertical = 0.dp)
                    .padding(top = 24.dp)
                    .heightIn(min = ChartMinHeight)
                    .onGloballyPositioned { chartInWindow = it.boundsInWindow() },
            )

            // On the ground, no panel: labels under their bars, then the records.
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(start = ChartInset, end = ChartInset, top = 12.dp, bottom = 24.dp)) {
                    val locale = appLocale()
                    val labels = buckets.mapIndexedNotNull { index, bucket ->
                        bucketLabel(uiState.periodType, index, bucket.bucketStartMillis, locale)?.let { index to it }
                    }
                    BarLabels(labels, barCount = buckets.size, color = MaterialTheme.colorScheme.onSurfaceVariant, emphasis = highlight)
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = HairlineAlpha),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Record(formatDuration(uiState.allTimeMillis), stringResource(R.string.time_saved_stat_total), Modifier.weight(1f))
                        // A record set by the streak running now says so, in the accent: the one
                        // milestone the app has, marked where the number lives.
                        Record(
                            formatDuration(uiState.personalRecordMillis),
                            stringResource(if (uiState.longestIsLive) R.string.time_saved_new_longest else R.string.time_saved_stat_longest),
                            Modifier.weight(1f),
                            accent = uiState.longestIsLive,
                        )
                        // Off, the streak is always zero; the one that just ended says more.
                        if (uiState.streakMillis > 0L || uiState.lastStreakMillis == 0L) {
                            Record(formatDuration(uiState.streakMillis), stringResource(R.string.time_saved_stat_streak), Modifier.weight(1f))
                        } else {
                            Record(formatDuration(uiState.lastStreakMillis), stringResource(R.string.time_saved_stat_last), Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(TabPillReservedHeight))
            }
        }
    }
}

/** The chart's side margin, shared by the labels so they sit under their bars. */
private val ChartInset = 24.dp
private val ChartMinHeight = 120.dp

/**
 * What a full-height bar stands for. An hour has a natural ceiling, so the day's bars are a share
 * of each hour. A week's or a year's buckets almost never come near a whole day or month held,
 * so against that ceiling every bar was a sliver; they share the period's best bucket instead.
 */
private fun barScale(type: TimePeriodType, buckets: List<TimeSavedBucket>): Long? =
    if (type == TimePeriodType.DAY) null else buckets.maxOfOrNull { it.durationMillis }?.takeIf { it > 0L }

/** One record: a mono value over its label, the label in the accent when [accent]. */
@Composable
private fun Record(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium.mono(), color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun periodLabelRes(type: TimePeriodType): Int = when (type) {
    TimePeriodType.DAY -> R.string.time_saved_day
    TimePeriodType.WEEK -> R.string.time_saved_week
    TimePeriodType.MONTH -> R.string.time_saved_month
    TimePeriodType.YEAR -> R.string.time_saved_year
}

/** "40m more than the day before", or null when neither period has a minute in it. */
@Composable
private fun comparisonText(uiState: TimeSavedUiState): String? {
    val before = stringResource(
        when (uiState.periodType) {
            TimePeriodType.DAY -> R.string.time_saved_prev_day
            TimePeriodType.WEEK -> R.string.time_saved_prev_week
            TimePeriodType.MONTH -> R.string.time_saved_prev_month
            TimePeriodType.YEAR -> R.string.time_saved_prev_year
        },
    )
    return when (val c = periodComparison(uiState.totalMillis, uiState.previousTotalMillis)) {
        is PeriodComparison.More -> stringResource(R.string.time_saved_more_than, formatDuration(c.deltaMillis), before)
        is PeriodComparison.Less -> stringResource(R.string.time_saved_less_than, formatDuration(c.deltaMillis), before)
        PeriodComparison.Same -> stringResource(R.string.time_saved_same_as, before)
        PeriodComparison.None -> null
    }
}

/** The chart's colours: [current] for "now", [other] for the rest, [empty] for a bare mark. */
data class HorizonBarColors(val current: Color, val other: Color, val empty: Color, val glowAlpha: Float)

/**
 * The period's bars standing on the horizon along the bottom of [area], like small slabs. With
 * "now" on screen ([highlightIndex]) its bar takes the data colour and a glow at its foot; a past
 * period has no "now" and every bar is the data colour. Empty buckets are a short mark on the
 * horizon: the time you gained carries the weight, not the hours you didn't.
 */
fun DrawScope.drawHorizonBars(
    buckets: List<TimeSavedBucket>,
    area: Rect,
    highlightIndex: Int?,
    colors: HorizonBarColors,
    /** What a full bar stands for; null for each bucket's own capacity. */
    scaleMillis: Long? = null,
) {
    val barCount = buckets.size
    if (barCount == 0) return
    val gap = BarGap.toPx()
    val barWidth = (area.width - gap * (barCount - 1)) / barCount
    buckets.forEachIndexed { index, bucket ->
        val capacity = (scaleMillis ?: bucket.capacityMillis).coerceAtLeast(1L).toFloat()
        val fraction = (bucket.durationMillis.toFloat() / capacity).coerceIn(0f, 1f)
        val barHeight = area.height * fraction
        val left = area.left + index * (barWidth + gap)
        if (barHeight <= 0f) {
            val mark = EmptyMark.toPx()
            drawRect(colors.empty, Offset(left, area.bottom - mark), Size(barWidth, mark))
            return@forEachIndexed
        }
        val isNow = highlightIndex == index
        val color = if (highlightIndex == null || isNow) colors.current else colors.other
        if (isNow) {
            val glowWidth = barWidth + 28.dp.toPx()
            val glowHeight = 14.dp.toPx()
            val center = Offset(left + barWidth / 2f, area.bottom)
            scale(scaleX = 1f, scaleY = glowHeight / glowWidth, pivot = center) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to colors.current.copy(alpha = colors.glowAlpha),
                        1f to Color.Transparent,
                        center = center,
                        radius = glowWidth / 2f,
                    ),
                    radius = glowWidth / 2f,
                    center = center,
                )
            }
        }
        drawRect(color, Offset(left, area.bottom - barHeight), Size(barWidth, barHeight))
    }
}

private val BarGap = 3.dp
private val EmptyMark = 3.dp

/**
 * Each label centred under its bar on one line. A label is often wider than its bar ("12a",
 * "20"), so it gets its own width instead of the bar's, which would wrap it; the first and last
 * are nudged inward rather than cut off at the chart's edges.
 */
@Composable
internal fun BarLabels(labels: List<Pair<Int, String>>, barCount: Int, color: Color, emphasis: Int? = null) {
    Layout(
        content = {
            labels.forEach { (index, label) ->
                val strong = index == emphasis
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (strong) MaterialTheme.colorScheme.onBackground else color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val gap = BarGap.toPx()
        val barWidth = (width - gap * (barCount - 1)) / barCount
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEachIndexed { i, placeable ->
                // Same geometry as the Canvas above, which draws left to right in every direction.
                val center = labels[i].first * (barWidth + gap) + barWidth / 2
                val x = (center - placeable.width / 2f).roundToInt().coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                placeable.place(x, 0)
            }
        }
    }
}

private val zone: ZoneId = ZoneId.systemDefault()

/** The period on screen, laid out the way the app's language writes dates. */
@Composable
private fun periodLabel(type: TimePeriodType, date: LocalDate): String {
    val locale = appLocale()
    return when (type) {
        TimePeriodType.DAY ->
            if (date == LocalDate.now()) stringResource(R.string.time_saved_today) else formatSkeleton(date, "EEEMMMd", locale)
        TimePeriodType.WEEK -> {
            // Weeks run Monday to Sunday, the same as TimeSavedCalculator's buckets.
            val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            "${formatSkeleton(weekStart, "MMMd", locale)} – ${formatSkeleton(weekStart.plusDays(6), "MMMd", locale)}"
        }
        TimePeriodType.MONTH -> formatSkeleton(date, "yMMMM", locale)
        TimePeriodType.YEAR -> formatSkeleton(date, "y", locale)
    }
}

private fun bucketLabel(periodType: TimePeriodType, index: Int, bucketStartMillis: Long, locale: Locale): String? {
    val date = Instant.ofEpochMilli(bucketStartMillis).atZone(zone)
    return when (periodType) {
        TimePeriodType.DAY -> if (index % 6 == 0) {
            when (val hour = date.hour) {
                0 -> "12a"
                12 -> "12p"
                in 1..11 -> "${hour}a"
                else -> "${hour - 12}p"
            }
        } else {
            null
        }
        TimePeriodType.WEEK -> date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
        TimePeriodType.MONTH -> {
            val day = date.dayOfMonth
            if (day == 1 || day % 5 == 0) day.toString() else null
        }
        TimePeriodType.YEAR -> date.month.getDisplayName(TextStyle.NARROW, locale)
    }
}
