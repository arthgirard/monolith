package com.monolith.app.ui.alerts

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.RemindAgain
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.screentime.DayBreakdown
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.domain.screentime.ScreenTimeDay
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.ObserveBlockedPackagesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/** What the break reminder's sentence says will happen. */
sealed interface BreakNote {
    data object Off : BreakNote
    data object NothingBlocked : BreakNote

    /** The first reminder of the day, at [minutes] on blocked apps. */
    data class At(val minutes: Int) : BreakNote

    /** The next one, after one today. */
    data class AgainAt(val minutes: Int) : BreakNote

    /** Today is over for this limit: its reminder has come, or it was picked too late. */
    data object Tomorrow : BreakNote

    /** Due, and held back until Monolith goes off. */
    data object Waiting : BreakNote
}

/** An app under "Today". */
data class AppToday(val packageName: String, val label: String, val icon: Bitmap?, val millis: Long)

/** What today went to: the [top] apps, and the time on all the others together. */
data class TodayApps(val top: List<AppToday> = emptyList(), val othersMillis: Long = 0L)

data class AlertsUiState(
    val settings: ScreenTimeSettings,
    val note: BreakNote,
    /** Today on blocked apps. Null without Usage Access, or until it is read. */
    val todayMillis: Long?,
    val blockedCount: Int,
    val monolithOn: Boolean,
)

/**
 * [shown] is what the page shows, ahead of [stored] while the stone is being moved. [last] is the
 * total at today's last reminder, as [ScreenTimeAlertRule] has it.
 */
internal fun breakNote(
    shown: ScreenTimeSettings,
    stored: ScreenTimeSettings,
    todayMillis: Long?,
    last: Long?,
    monolithOn: Boolean,
    blockedCount: Int,
): BreakNote {
    if (!shown.enabled) return BreakNote.Off
    if (blockedCount == 0) return BreakNote.NothingBlocked
    val total = todayMillis ?: 0L
    val lastThen = if (shown == stored) last else ScreenTimeAlertRule.afterSaving(stored, shown, total, last)
    val next = ScreenTimeAlertRule.nextAt(shown, lastThen) ?: return BreakNote.Tomorrow
    if (monolithOn && total >= next) return BreakNote.Waiting
    val minutes = ((next + MINUTE_MILLIS - 1) / MINUTE_MILLIS).toInt()
    return if (lastThen == null) BreakNote.At(minutes) else BreakNote.AgainAt(minutes)
}

private const val MINUTE_MILLIS = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val repository: ScreenTimeRepository,
    private val apps: AppRepository,
    observeBlockedPackages: ObserveBlockedPackagesUseCase,
    observeBlockState: ObserveBlockStateUseCase,
) : ViewModel() {

    /** What was just picked, until it is stored. */
    private val draft = MutableStateFlow<ScreenTimeSettings?>(null)

    /** Every app's use today; the page only counts the blocked ones. */
    private val everything = MutableStateFlow<ScreenTimeDay?>(null)

    // One save at a time, in the order they were made.
    private val saving = Mutex()

    private val blocked = observeBlockedPackages().distinctUntilChanged()
    private val today = combine(everything, blocked) { day, packages -> day?.only(packages) }.distinctUntilChanged()
    private val monolithOn = observeBlockState().map { it.isActive }.distinctUntilChanged()

    /** Null until the setting is read, so the page never shows a default the user has changed. */
    val uiState: StateFlow<AlertsUiState?> = combine(
        combine(repository.observeSettings(), draft) { stored, draft -> stored to (draft ?: stored) },
        repository.observeLastAlert(),
        today,
        blocked,
        monolithOn,
    ) { (stored, shown), lastAlert, day, packages, on ->
        val last = lastAlert?.takeIf { it.day == LocalDate.now() }?.totalMillis
        AlertsUiState(
            settings = shown,
            note = breakNote(shown, stored, day?.totalMillis, last, on, packages.size),
            todayMillis = day?.totalMillis,
            blockedCount = packages.size,
            monolithOn = on,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** The blocked apps used most today, with their names and icons, and the time on the rest. */
    val todayApps: StateFlow<TodayApps> = today
        .map { it?.breakdown() ?: DayBreakdown() }
        .distinctUntilChanged()
        .mapLatest { day ->
            TodayApps(
                top = day.top.map {
                    AppToday(it.packageName, apps.getAppLabel(it.packageName), apps.getAppIcon(it.packageName, ICON_DP), it.millis)
                },
                othersMillis = day.othersMillis,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayApps())

    /** Whether the stone should show, once, that it moves. */
    val showsHint: StateFlow<Boolean> = repository.observeLimitHintShown().map { !it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun onHintShown() {
        viewModelScope.launch { repository.markLimitHintShown() }
    }

    /** Keeps today's figure moving while the page is on screen. */
    suspend fun refreshWhileVisible() {
        while (true) {
            everything.value = repository.today()
            delay(REFRESH_MILLIS)
        }
    }

    fun setEnabled(enabled: Boolean) = change { it.copy(enabled = enabled) }

    fun setRemindAgain(remindAgain: RemindAgain) = change { it.copy(remindAgain = remindAgain) }

    fun setSuggestApps(suggest: Boolean) = change { it.copy(suggestApps = suggest) }

    private fun change(edit: (ScreenTimeSettings) -> ScreenTimeSettings) {
        val current = uiState.value?.settings ?: return
        // From the draft when there is one: the page's state may be a moment behind it.
        draft.value = edit(draft.value ?: current)
        save()
    }

    /** The stone passing over [minutes]. Nothing is stored until it is let go. */
    fun moveLimit(minutes: Int) {
        val current = uiState.value?.settings ?: return
        draft.value = (draft.value ?: current).copy(limitMinutes = minutes)
    }

    fun save() {
        val picked = draft.value ?: return
        viewModelScope.launch {
            // Leaving the page must not lose what was picked on it.
            withContext(NonCancellable) {
                saving.withLock {
                    // Put back where it was, it changes nothing, today's reminder included.
                    if (repository.observeSettings().first() != picked) repository.saveSettings(picked)
                }
            }
            draft.compareAndSet(picked, null)
        }
    }

    private companion object {
        const val REFRESH_MILLIS = 30_000L
        const val ICON_DP = 24
    }
}
