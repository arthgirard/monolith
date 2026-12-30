package com.monolith.app.ui.screentime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.screentime.ScreenTimeAlertRule
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/** What the page says will happen. */
enum class ScreenTimeNote {
    OFF,
    NEXT,

    /** As [NEXT], with today's screen time unknown. */
    NEXT_UNKNOWN,

    /** Today is over for this limit: its alert has come, or it was picked too late. */
    TOMORROW,

    /** Today's alert is due and waits for Monolith to go off. */
    WAITING,
}

data class ScreenTimeUiState(
    val settings: ScreenTimeSettings,
    /** Null without Usage Access, or until it is read. */
    val todayMillis: Long?,
    val note: ScreenTimeNote,
)

/** [shown] is what the page shows, ahead of [stored] while the stone is being moved. */
internal fun screenTimeNote(
    shown: ScreenTimeSettings,
    stored: ScreenTimeSettings,
    todayMillis: Long?,
    doneToday: Boolean,
    monolithOn: Boolean,
): ScreenTimeNote = when {
    !shown.enabled -> ScreenTimeNote.OFF
    todayMillis == null -> ScreenTimeNote.NEXT_UNKNOWN
    !ScreenTimeAlertRule.startsTomorrow(shown, todayMillis) -> ScreenTimeNote.NEXT
    monolithOn && !doneToday && shown == stored -> ScreenTimeNote.WAITING
    else -> ScreenTimeNote.TOMORROW
}

@HiltViewModel
class ScreenTimeViewModel @Inject constructor(
    private val repository: ScreenTimeRepository,
    observeBlockState: ObserveBlockStateUseCase,
) : ViewModel() {

    /** What was just picked, until it is stored. */
    private val draft = MutableStateFlow<ScreenTimeSettings?>(null)
    private val today = MutableStateFlow<Long?>(null)

    // One save at a time, in the order they were made.
    private val saving = Mutex()

    /** Null until the setting is read, so the page never shows a default the user has changed. */
    val uiState: StateFlow<ScreenTimeUiState?> = combine(
        repository.observeSettings(),
        draft,
        today,
        repository.observeAlertedDay(),
        observeBlockState(),
    ) { stored, draft, today, alertedDay, block ->
        val shown = draft ?: stored
        val note = screenTimeNote(shown, stored, today, doneToday = alertedDay == LocalDate.now(), monolithOn = block.isActive)
        ScreenTimeUiState(shown, today, note)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Keeps today's figure moving while the page is on screen. */
    suspend fun refreshWhileVisible() {
        while (true) {
            today.value = repository.today()?.totalMillis
            delay(REFRESH_MILLIS)
        }
    }

    fun setEnabled(enabled: Boolean) {
        val current = uiState.value?.settings ?: return
        draft.value = current.copy(enabled = enabled)
        save()
    }

    /** The stone passing over [minutes]. Nothing is stored until it is let go. */
    fun moveLimit(minutes: Int) {
        val current = uiState.value?.settings ?: return
        draft.value = current.copy(limitMinutes = minutes)
    }

    fun save() {
        val picked = draft.value ?: return
        viewModelScope.launch {
            // Leaving the page must not lose what was picked on it.
            withContext(NonCancellable) {
                saving.withLock {
                    // Put back where it was, it changes nothing, today's alert included.
                    if (repository.observeSettings().first() != picked) repository.saveSettings(picked)
                }
            }
            draft.compareAndSet(picked, null)
        }
    }

    private companion object {
        const val REFRESH_MILLIS = 30_000L
    }
}
