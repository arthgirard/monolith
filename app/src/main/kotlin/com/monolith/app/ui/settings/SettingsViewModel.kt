package com.monolith.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.AppUpdate
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.ScreenTimeSettings
import com.monolith.app.domain.model.StrictnessLevel
import com.monolith.app.domain.repository.BackupRepository
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.repository.LeaderboardRepository
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.usecase.ObserveBlockSchedulesUseCase
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.ObserveBlockedPackagesUseCase
import com.monolith.app.domain.usecase.ObserveImportantPeopleUseCase
import com.monolith.app.domain.usecase.ObserveLinkedTagsUseCase
import com.monolith.app.domain.usecase.ObserveStrictnessUseCase
import com.monolith.app.ui.update.UpdateFlow
import com.monolith.app.ui.update.UpdateUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val strictness: StrictnessLevel = StrictnessLevel.DEFAULT,
    val linkedTags: List<NfcTagLink> = emptyList(),
    /**
     * True while Monolith is active. The rows that decide how hard it is to get out -- the level
     * itself, and which tag opens it -- are the tag's to change from then on, same rule the
     * blocked-app list already follows.
     */
    val isLocked: Boolean = false,
)

data class BackupUiState(
    val enabled: Boolean = false,
    val lastBackupAt: Long? = null,
    /** Null until an identity with a master exists; "Show recovery code" stays hidden until then. */
    val recoveryCode: String? = null,
    val busy: Boolean = false,
    /** How many tags carry this phone's code, so the privacy caption can name them too. */
    val tagsCarryingCode: Int = 0,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeStrictness: ObserveStrictnessUseCase,
    observeLinkedTags: ObserveLinkedTagsUseCase,
    observeBlockState: ObserveBlockStateUseCase,
    private val updateFlow: UpdateFlow,
    private val backupRepository: BackupRepository,
    private val leaderboardRepository: LeaderboardRepository,
    observeBlockedPackages: ObserveBlockedPackagesUseCase,
    observeImportantPeople: ObserveImportantPeopleUseCase,
    observeBlockSchedules: ObserveBlockSchedulesUseCase,
    computersRepository: ComputersRepository,
    private val screenTimeRepository: ScreenTimeRepository,
) : ViewModel() {

    /** Null until read, so the row never shows a default the user has changed. */
    val screenTime: StateFlow<ScreenTimeSettings?> = screenTimeRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _screenTimeToday = MutableStateFlow<Long?>(null)

    /** Today's screen time, for the alert's panel. Null without Usage Access. */
    val screenTimeToday: StateFlow<Long?> = _screenTimeToday

    fun readScreenTime() {
        viewModelScope.launch { _screenTimeToday.value = screenTimeRepository.today()?.totalMillis }
    }

    fun saveScreenTime(settings: ScreenTimeSettings) {
        viewModelScope.launch { screenTimeRepository.saveSettings(settings) }
    }

    val computerCount: StateFlow<Int> = computersRepository.computers.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val counts = combine(
        observeBlockedPackages(),
        observeImportantPeople(),
        observeBlockSchedules(),
    ) { blocked, people, schedules -> Triple(blocked.size, people.size, schedules) }

    val displayName: StateFlow<String> = leaderboardRepository.observeDisplayName()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _nameBusy = MutableStateFlow(false)
    val nameBusy: StateFlow<Boolean> = _nameBusy

    /** Friends see the new name once the server has it; offline, nothing changes. */
    fun setDisplayName(name: String, onSaved: () -> Unit) {
        if (_nameBusy.value) return
        _nameBusy.value = true
        viewModelScope.launch {
            try {
                when (val result = leaderboardRepository.setDisplayName(name)) {
                    is LeaderboardResult.Ok -> onSaved()
                    is LeaderboardResult.Err -> _errors.tryEmit(result.error)
                }
            } finally {
                _nameBusy.value = false
            }
        }
    }

    private val backupBusy = MutableStateFlow(false)

    private val linkedTags = observeLinkedTags()

    val backupState: StateFlow<BackupUiState> = combine(
        backupRepository.observeBackupEnabled(),
        backupRepository.observeLastBackupAt(),
        backupRepository.observeRecoveryCode(),
        backupBusy,
        linkedTags,
    ) { enabled, lastBackupAt, code, busy, tags ->
        BackupUiState(
            enabled = enabled,
            lastBackupAt = lastBackupAt,
            recoveryCode = code,
            busy = busy,
            tagsCarryingCode = tags.count { it.carriesYourData && it.code != null },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupUiState())

    private val _errors = MutableSharedFlow<LeaderboardError>(extraBufferCapacity = 1)

    /**
     * A backup toggle or a rename that didn't go through: turning backup on needs the server to
     * register the identity, and a rename needs it to take the new name.
     */
    val errors: SharedFlow<LeaderboardError> = _errors

    fun setBackupEnabled(enabled: Boolean) {
        if (backupBusy.value) return
        backupBusy.value = true
        viewModelScope.launch {
            try {
                val result = backupRepository.setBackupEnabled(enabled)
                if (result is LeaderboardResult.Err) _errors.tryEmit(result.error)
            } finally {
                backupBusy.value = false
            }
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        observeStrictness(),
        linkedTags,
        observeBlockState(),
    ) { strictness, linkedTags, blockState ->
        SettingsUiState(strictness = strictness, linkedTags = linkedTags, isLocked = blockState.isActive)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    /** What each row shows on its right. */
    val summary: StateFlow<SettingsSummary?> = combine(counts, uiState, backupState) { (blocked, people, schedules), ui, backup ->
        SettingsSummary(
            blockedCount = blocked,
            peopleCount = people,
            schedules = schedules,
            strictness = ui.strictness,
            tagCount = ui.linkedTags.size,
            lastBackupAt = backup.lastBackupAt,
            lockedIn = ui.isLocked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val updateState: StateFlow<UpdateUiState> = updateFlow.state

    fun checkForUpdates() = updateFlow.check(viewModelScope)

    fun startDownload(update: AppUpdate) = updateFlow.startDownload(viewModelScope, update)

    fun onUpdateResume() = updateFlow.onResume(viewModelScope)

    fun dismissUpdateDialog() = updateFlow.dismiss()
}
