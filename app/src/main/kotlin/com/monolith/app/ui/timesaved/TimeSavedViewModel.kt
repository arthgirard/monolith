package com.monolith.app.ui.timesaved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.TimePeriodType
import com.monolith.app.domain.model.TimeSavedBucket
import com.monolith.app.domain.usecase.GetCurrentStreakUseCase
import com.monolith.app.domain.usecase.ObserveActiveSessionStartUseCase
import com.monolith.app.domain.usecase.ObserveBlockSessionsUseCase
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.TimeSavedCalculator
import com.monolith.app.ui.components.MIN_REPORTABLE_STREAK_MILLIS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TimeSavedUiState(
    val periodType: TimePeriodType = TimePeriodType.DAY,
    val buckets: List<TimeSavedBucket> = emptyList(),
    val totalMillis: Long = 0L,
    /** Any day inside the period shown; the screen names the period in the app's language. */
    val anchorDate: LocalDate = LocalDate.now(),
    val canGoNext: Boolean = false,
    val personalRecordMillis: Long = 0L,
    val allTimeMillis: Long = 0L,
    val streakMillis: Long = 0L,
    /** The most recent finished streak, shown in the streak's place while Monolith is off. */
    val lastStreakMillis: Long = 0L,
    /** The streak running now is longer than any before it: the record is being set live. */
    val longestIsLive: Boolean = false,
    /** The total of the period just before the one shown, for the comparison line. */
    val previousTotalMillis: Long = 0L,
    /** The bucket "now" falls in, or null when the period shown is in the past. */
    val currentBucketIndex: Int? = null,
)

@HiltViewModel
class TimeSavedViewModel @Inject constructor(
    observeBlockSessions: ObserveBlockSessionsUseCase,
    observeBlockState: ObserveBlockStateUseCase,
    observeActiveSessionStart: ObserveActiveSessionStartUseCase,
    getCurrentStreak: GetCurrentStreakUseCase,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    private val periodType = MutableStateFlow(TimePeriodType.DAY)
    private val anchor = MutableStateFlow(LocalDate.now(zone))

    // Live sessions only need to advance every so often to keep "today"'s total moving;
    // no need for HomeViewModel's 1s cadence on a stats screen.
    private val ticker = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<TimeSavedUiState> = combine(
        observeBlockSessions(),
        observeBlockState(),
        observeActiveSessionStart(),
        ticker,
        combine(periodType, anchor, getCurrentStreak(ticker), ::Triple),
    ) { sessions, blockState, activeSessionStart, now, (type, anchorDate, streak) ->
        val ongoing = TimeSavedCalculator.ongoingSessions(blockState, activeSessionStart, now)
        val buckets = TimeSavedCalculator.bucketsFor(type, anchorDate, sessions, ongoing)
        val (_, periodEnd) = TimeSavedCalculator.periodRange(type, anchorDate)
        val personalRecord = TimeSavedCalculator.personalRecordMillis(sessions, ongoing)
        val finishedRecord = TimeSavedCalculator.personalRecordMillis(sessions)
        TimeSavedUiState(
            periodType = type,
            buckets = buckets,
            totalMillis = buckets.sumOf { it.durationMillis },
            anchorDate = anchorDate,
            canGoNext = periodEnd <= now,
            personalRecordMillis = personalRecord,
            allTimeMillis = TimeSavedCalculator.allTimeMillis(sessions, ongoing),
            streakMillis = streak,
            // Slivers under a minute (a pause can leave one behind) would read as "0m".
            lastStreakMillis = sessions
                .filter { it.durationMillis >= MIN_REPORTABLE_STREAK_MILLIS }
                .maxByOrNull { it.endMillis }?.durationMillis ?: 0L,
            // Only once there is an earlier record to beat, so a first-ever session isn't a "new" one.
            longestIsLive = streak > 0L && finishedRecord > 0L && streak > finishedRecord,
            previousTotalMillis = TimeSavedCalculator
                .bucketsFor(type, TimeSavedCalculator.previousAnchor(type, anchorDate), sessions, ongoing)
                .sumOf { it.durationMillis },
            currentBucketIndex = buckets.indexOfLast { it.bucketStartMillis <= now }
                .takeIf { it >= 0 && periodEnd > now },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimeSavedUiState())

    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                ticker.value = System.currentTimeMillis()
            }
        }
    }

    fun selectPeriodType(type: TimePeriodType) {
        periodType.value = type
        anchor.value = LocalDate.now(zone)
    }

    fun goToPrevious() {
        anchor.value = step(anchor.value, periodType.value, -1)
    }

    fun goToNext() {
        if (uiState.value.canGoNext) {
            anchor.value = step(anchor.value, periodType.value, 1)
        }
    }

    private fun step(date: LocalDate, type: TimePeriodType, amount: Long): LocalDate = when (type) {
        TimePeriodType.DAY -> date.plusDays(amount)
        TimePeriodType.WEEK -> date.plusWeeks(amount)
        TimePeriodType.MONTH -> date.plusMonths(amount)
        TimePeriodType.YEAR -> date.plusYears(amount)
    }
}
