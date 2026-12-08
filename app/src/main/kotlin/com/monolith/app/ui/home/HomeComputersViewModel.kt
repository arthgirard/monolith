package com.monolith.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.data.computers.SeenQuietStore
import com.monolith.app.data.computers.unseenQuiet
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.ui.computers.ComputersUiState
import com.monolith.app.ui.computers.computersUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The button shows once a computer is linked. */
fun showComputerButton(computers: List<Computer>): Boolean = computers.isNotEmpty()

/** Only while locked in: free, there's nothing for a computer to keep closed. */
fun dotFor(lockedIn: Boolean, computers: List<Computer>, seen: Set<String>): Boolean =
    lockedIn && unseenQuiet(computers, seen)

data class HomeComputersState(
    val showButton: Boolean = false,
    val showDot: Boolean = false,
    val sheet: ComputersUiState = ComputersUiState(),
)

/** Home's computer button, its dot, and the short sheet behind it. Apart from HomeViewModel: none of Home's own state depends on it. */
@HiltViewModel
class HomeComputersViewModel @Inject constructor(
    private val repository: ComputersRepository,
    private val seenStore: SeenQuietStore,
    observeBlockState: ObserveBlockStateUseCase,
) : ViewModel() {

    private val lockedIn = observeBlockState().map { it.isActive }

    val state: StateFlow<HomeComputersState> = combine(repository.computers, lockedIn, seenStore.seen) { computers, locked, seen ->
        HomeComputersState(
            showButton = showComputerButton(computers),
            showDot = dotFor(locked, computers, seen),
            sheet = computersUiState(computers, emptyList(), locked, System.currentTimeMillis()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeComputersState())

    /** While Home is on screen: fetch now, then every minute while locked in. */
    suspend fun refreshWhileVisible() {
        while (true) {
            repository.refresh()
            lockedIn.first { it }
            delay(REFRESH_MILLIS)
        }
    }

    /** Opening the sheet: every silence in it has now been seen. */
    fun sheetOpened() {
        viewModelScope.launch { seenStore.markSeen(repository.computers.first()) }
    }

    private companion object {
        const val REFRESH_MILLIS = 60_000L
    }
}
