package com.monolith.app.ui.computers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What a computer is doing, as the list and Home's sheet say it. */
enum class ComputerStatus { LOCKED_IN_WITH_YOU, ASLEEP, LAST_SEEN, QUIET, REMOVED, READY }

/** Checked in this recently while locked in: it's with you. The server's quiet rule uses the same. */
private const val WITH_YOU_MILLIS = 5 * 60_000L

/**
 * Removed beats everything; free is just ready. Locked in, the server's [Computer.quiet] decides
 * quiet (it knows when the lock started); a goodbye after the last check-in is asleep; anything
 * else silent for a while (forced, or silent since before this lock) is last seen.
 */
fun statusFor(computer: Computer, lockedIn: Boolean, now: Long): ComputerStatus {
    val asleepAt = computer.asleepAt
    return when {
        computer.removedAt != null -> ComputerStatus.REMOVED
        !lockedIn -> ComputerStatus.READY
        computer.quiet -> ComputerStatus.QUIET
        asleepAt != null && asleepAt >= computer.lastSeenAt -> ComputerStatus.ASLEEP
        now - computer.lastSeenAt <= WITH_YOU_MILLIS -> ComputerStatus.LOCKED_IN_WITH_YOU
        else -> ComputerStatus.LAST_SEEN
    }
}

/** "Chrome" from "Chrome on Linux": the server names a computer by browser and system. */
fun browserOf(name: String): String = name.substringBefore(" on ")

data class ComputerRow(
    val id: String,
    val name: String,
    val status: ComputerStatus,
    val forced: Boolean,
    val lastSeenAt: Long,
)

data class ComputersUiState(
    val computers: List<ComputerRow> = emptyList(),
    val extraSites: List<String> = emptyList(),
    val lockedIn: Boolean = false,
    val now: Long = 0,
    val loaded: Boolean = false,
) {
    /** Letting a computer go mid-lock would be a way out: it waits for the tag, like the tags list. */
    val canUnlink: Boolean get() = !lockedIn
}

fun computersUiState(computers: List<Computer>, sites: List<String>, lockedIn: Boolean, now: Long) = ComputersUiState(
    computers = computers.map { ComputerRow(it.id, it.name, statusFor(it, lockedIn, now), it.forced, it.lastSeenAt) },
    extraSites = sites,
    lockedIn = lockedIn,
    now = now,
    loaded = true,
)

@HiltViewModel
class ComputersViewModel @Inject constructor(
    private val repository: ComputersRepository,
    observeBlockState: ObserveBlockStateUseCase,
) : ViewModel() {

    // Status lines say "12m ago": a slow tick keeps them true while the screen stays open.
    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(TICK_MILLIS)
        }
    }

    val uiState: StateFlow<ComputersUiState> = combine(
        repository.computers,
        repository.extraSites,
        observeBlockState().map { it.isActive },
        ticker,
    ) { computers, sites, lockedIn, now -> computersUiState(computers, sites, lockedIn, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ComputersUiState())

    private val _errors = MutableSharedFlow<LeaderboardError>(extraBufferCapacity = 1)
    val errors: SharedFlow<LeaderboardError> = _errors.asSharedFlow()

    init {
        // The cache shows at once; this brings check-ins and new computers.
        viewModelScope.launch { repository.refresh() }
    }

    /** [onDone] runs once the computer is gone, so the detail screen can close. */
    fun unlink(id: String, onDone: () -> Unit) {
        if (!uiState.value.canUnlink) return
        viewModelScope.launch {
            when (val result = repository.unlink(id)) {
                is LeaderboardResult.Ok -> onDone()
                is LeaderboardResult.Err -> _errors.tryEmit(result.error)
            }
        }
    }

    private companion object {
        const val TICK_MILLIS = 30_000L
    }
}
