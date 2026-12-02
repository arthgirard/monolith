package com.monolith.app.ui.timesaved

import com.monolith.app.ui.components.streakValue
import com.monolith.app.ui.components.UnderlineTabs
import com.monolith.app.ui.components.StatBlock
import com.monolith.app.ui.components.Stat
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.Canvas
import com.monolith.app.ui.theme.mono
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.Dp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeSavedScreen(
    viewModel: TimeSavedViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.time_saved_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            val periods = listOf(TimePeriodType.DAY, TimePeriodType.WEEK, TimePeriodType.MONTH, TimePeriodType.YEAR)
            UnderlineTabs(
                items = periods,
                selected = uiState.periodType,
                label = { stringResource(periodLabelRes(it)) },
                onSelect = viewModel::selectPeriodType,
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::goToPrevious) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.time_saved_previous))
                }
                Text(periodLabel(uiState.periodType, uiState.anchorDate), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = viewModel::goToNext, enabled = uiState.canGoNext) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.time_saved_next))
                }
            }

            // The period's one number, and how it compares with the one before.
            Spacer(Modifier.height(16.dp))
            // No visible label: the number is the screen's subject. TalkBack still hears what it is.
            val totalDescription = stringResource(R.string.time_saved_total_label) + ", " + formatDuration(uiState.totalMillis)
            Text(
                formatDuration(uiState.totalMillis),
                style = MaterialTheme.typography.displaySmall.mono().copy(fontWeight = FontWeight.Normal),
                modifier = Modifier.clearAndSetSemantics { contentDescription = totalDescription },
            )
            comparisonText(uiState)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))
            if (uiState.totalMillis == 0L) {
                Text(
                    stringResource(R.string.time_saved_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TimeSavedBarChart(
                    buckets = uiState.buckets,
                    periodType = uiState.periodType,
                    highlightIndex = uiState.currentBucketIndex,
                )
            }

            Spacer(Modifier.height(28.dp))
            StatBlock(
                stats = listOf(
                    Stat(stringResource(R.string.time_saved_stat_total), formatDuration(uiState.allTimeMillis)),
                    Stat(stringResource(R.string.time_saved_stat_longest), formatDuration(uiState.personalRecordMillis)),
                    Stat(stringResource(R.string.time_saved_stat_streak), streakValue(uiState.streakMillis)),
                ),
                spread = true,
            )
            Spacer(Modifier.height(24.dp))
        }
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

@Composable
fun TimeSavedBarChart(
    buckets: List<TimeSavedBucket>,
    periodType: TimePeriodType,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 160.dp,
    showLabels: Boolean = true,
    highlightIndex: Int? = null,
) {
    // The data colour. Empty buckets are a short mark on the baseline rather than a full-height
    // track: the time you gained is what should carry the weight, not the hours you didn't.
    val barColor = MaterialTheme.colorScheme.tertiary
    val emptyColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(chartHeight)) {
            val barCount = buckets.size
            if (barCount == 0) return@Canvas
            val gap = BarGap.toPx()
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            buckets.forEachIndexed { index, bucket ->
                val capacity = bucket.capacityMillis.coerceAtLeast(1L).toFloat()
                val fraction = (bucket.durationMillis.toFloat() / capacity).coerceIn(0f, 1f)
                val barHeight = size.height * fraction
                val left = index * (barWidth + gap)
                if (barHeight <= 0f) {
                    val mark = EmptyMark.toPx()
                    drawRect(color = emptyColor, topLeft = Offset(left, size.height - mark), size = Size(barWidth, mark))
                } else {
                    // With "now" on screen its bar is full ink and the rest step back; a past
                    // period has no "now", so every bar stays full.
                    val emphasis = if (highlightIndex == null || highlightIndex == index) 1f else 0.35f
                    drawRect(
                        color = barColor.copy(alpha = barColor.alpha * emphasis),
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                    )
                }
            }
        }
        if (showLabels) {
            Spacer(Modifier.height(4.dp))
            val locale = appLocale()
            val labels = buckets.mapIndexedNotNull { index, bucket ->
                bucketLabel(periodType, index, bucket.bucketStartMillis, locale)?.let { index to it }
            }
            BarLabels(labels, barCount = buckets.size, color = labelColor)
        }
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
private fun BarLabels(labels: List<Pair<Int, String>>, barCount: Int, color: Color) {
    Layout(
        content = {
            labels.forEach { (_, label) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, softWrap = false)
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
