package com.monolith.app.ui.computers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.ComputersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [code] is null while one is being made or when making one failed ([error]). */
data class LinkUiState(
    val code: String? = null,
    val secondsLeft: Int = 0,
    val linkedName: String? = null,
    val error: LeaderboardError? = null,
)

/** "K7Q4 M2XP": two halves are easier to read off a phone and type. */
fun formatLinkCode(code: String): String = code.chunked(4).joinToString(" ")

/**
 * Makes a code and watches for the computer that uses it. The server's own expiry is in its
 * clock, so the countdown runs from when the code arrived here, for the server's ten minutes.
 * While the screen is open the list is fetched every 3 s; a computer that wasn't there before
 * is the one that linked.
 */
@HiltViewModel
class LinkComputerViewModel internal constructor(
    private val repository: ComputersRepository,
    private val clock: () -> Long,
) : ViewModel() {

    @Inject constructor(repository: ComputersRepository) : this(repository, System::currentTimeMillis)

    private val _uiState = MutableStateFlow(LinkUiState())
    val uiState: StateFlow<LinkUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        newCode()
    }

    fun newCode() {
        job?.cancel()
        job = viewModelScope.launch {
            _uiState.value = LinkUiState()
            val before = repository.computers.first().map { it.id }.toSet()
            val result = repository.newCode()
            if (result is LeaderboardResult.Err) {
                _uiState.value = LinkUiState(error = result.error)
                return@launch
            }
            val code = (result as LeaderboardResult.Ok).value.code
            val expiresAt = clock() + CODE_MILLIS
            var tick = 0
            while (true) {
                val left = ((expiresAt - clock()) / 1000).toInt().coerceAtLeast(0)
                _uiState.value = LinkUiState(code = formatLinkCode(code), secondsLeft = left)
                if (left == 0) return@launch
                if (tick > 0 && tick % POLL_TICKS == 0) {
                    repository.refresh()
                    val linked = repository.computers.first().firstOrNull { it.id !in before }
                    if (linked != null) {
                        _uiState.update { it.copy(linkedName = linked.name) }
                        return@launch
                    }
                }
                delay(TICK_MILLIS)
                tick++
            }
        }
    }

    private companion object {
        const val CODE_MILLIS = 10 * 60_000L
        const val TICK_MILLIS = 1_000L
        const val POLL_TICKS = 3
    }
}
