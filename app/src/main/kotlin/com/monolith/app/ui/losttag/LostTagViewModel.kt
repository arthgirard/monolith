package com.monolith.app.ui.losttag

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.BuildConfig
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.RescueRepository
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.ObserveStrictnessUseCase
import com.monolith.app.domain.usecase.StartBypassUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LostTagUiState(
    val isActive: Boolean = false,
    /** Locked in, the mode allows a bypass, and this cycle's one isn't spent. */
    val bypassLeft: Boolean = false,
    /** The code waiting on the developer, raw. */
    val code: String? = null,
    val checkedAt: Long? = null,
    val busy: Boolean = false,
    /** The code couldn't be had: offline, or the server said no. */
    val error: Boolean = false,
    /** No mail app answered: the address and code are shown instead. */
    val noMail: Boolean = false,
)

sealed interface LostTagEvent {
    data class OpenMail(val mail: RescueMail) : LostTagEvent
    data object BypassStarted : LostTagEvent
}

@HiltViewModel
class LostTagViewModel @Inject constructor(
    observeBlockState: ObserveBlockStateUseCase,
    private val observeStrictness: ObserveStrictnessUseCase,
    private val rescues: RescueRepository,
    private val startBypass: StartBypassUseCase,
) : ViewModel() {

    private val local = MutableStateFlow(LostTagUiState())

    val uiState: StateFlow<LostTagUiState> = combine(
        observeBlockState(),
        observeStrictness(),
        rescues.code,
        rescues.checkedAt,
        local,
    ) { block, strictness, code, checkedAt, l ->
        l.copy(
            isActive = block.isActive,
            bypassLeft = block.isActive && strictness.allowsEmergencyBypass && !block.bypassUsed,
            code = code,
            checkedAt = checkedAt,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LostTagUiState())

    private val _events = MutableSharedFlow<LostTagEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<LostTagEvent> = _events

    /** Gets a code (the open one, or a new one) and hands the written email to the screen. */
    fun emailDeveloper() {
        if (local.value.busy) return
        viewModelScope.launch {
            local.value = local.value.copy(busy = true, error = false, noMail = false)
            val code = rescues.code.first() ?: when (val started = rescues.start()) {
                is LeaderboardResult.Ok -> started.value
                is LeaderboardResult.Err -> null
            }
            local.value = local.value.copy(busy = false, error = code == null)
            if (code != null) {
                _events.tryEmit(LostTagEvent.OpenMail(rescueMail(code, observeStrictness().first(), BuildConfig.VERSION_NAME)))
            }
        }
    }

    fun mailUnavailable() {
        local.value = local.value.copy(noMail = true)
    }

    fun bypass() {
        viewModelScope.launch {
            if (startBypass().isSuccess) _events.tryEmit(LostTagEvent.BypassStarted)
        }
    }
}
