package com.monolith.app.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.StrictnessLevel
import com.monolith.app.domain.model.TagCodeState
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.model.tagCodeState
import com.monolith.app.domain.repository.BackupRepository
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.ObserveLinkedTagsUseCase
import com.monolith.app.domain.usecase.ObserveStrictnessUseCase
import com.monolith.app.domain.usecase.TagLinkingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One tag as the list shows it. */
data class TagRow(val link: NfcTagLink, val codeState: TagCodeState?) {
    val isYours: Boolean get() = link.carriesYourData
    val isOld: Boolean get() = codeState == TagCodeState.STALE

    /** "Make it yours" applies to a shared tag that can hold a code, or one of yours with an old one. */
    val canMakeYours: Boolean
        get() = link.mode == TagLinkMode.SMART_NDEF && link.codeFits && (!isYours || isOld)
}

data class TagListUiState(
    val tags: List<TagRow> = emptyList(),
    val locked: Boolean = false,
    /** At Absolute with a single tag, the list suggests a spare. */
    val suggestSpare: Boolean = false,
    /** There is a recovery code to write, so making a tag yours is possible at all. */
    val canWriteCode: Boolean = false,
    val loaded: Boolean = false,
)

@HiltViewModel
class TagListViewModel @Inject constructor(
    observeLinkedTags: ObserveLinkedTagsUseCase,
    observeBlockState: ObserveBlockStateUseCase,
    observeStrictness: ObserveStrictnessUseCase,
    backupRepository: BackupRepository,
    private val linking: TagLinkingUseCase,
) : ViewModel() {

    val uiState: StateFlow<TagListUiState> = combine(
        observeLinkedTags(),
        observeBlockState(),
        observeStrictness(),
        backupRepository.observeBackupEnabled(),
        backupRepository.observeRecoveryCode(),
    ) { tags, blockState, strictness, backupOn, code ->
        TagListUiState(
            tags = tags.map { TagRow(it, tagCodeState(it, backupOn, code)) },
            locked = blockState.isActive,
            suggestSpare = strictness == StrictnessLevel.ABSOLUTE && tags.size == 1,
            canWriteCode = backupOn && code != null,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TagListUiState())

    fun rename(uid: String, name: String) {
        viewModelScope.launch { linking.rename(uid, name) }
    }

    fun unlink(uid: String) {
        viewModelScope.launch { linking.unlink(uid) }
    }
}
