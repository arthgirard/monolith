package com.monolith.app.ui.nfclink

import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.model.TagLinkOutcome
import com.monolith.app.domain.usecase.TagCheck
import com.monolith.app.domain.usecase.TagLinkingUseCase
import com.monolith.app.domain.usecase.TagRestoreResult
import com.monolith.app.domain.usecase.TagRestoreUseCase
import com.monolith.app.nfc.NfcBusMode
import com.monolith.app.nfc.NfcManager
import com.monolith.app.nfc.NfcTagBus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Why the link screen was opened. */
enum class NfcLinkPurpose { ADD, MAKE_YOURS, REMOVE_DATA }

sealed interface NfcLinkStatus {
    data object NfcUnsupported : NfcLinkStatus
    data object WaitingForTap : NfcLinkStatus
    data object Writing : NfcLinkStatus

    /**
     * Linked. [askYourData]: it could carry this phone's code, so the screen asks. [uidOnly]: it
     * can't be written, so it's shared by nature and the screen says so.
     */
    data class Linked(val askYourData: Boolean, val carriesYourData: Boolean, val uidOnly: Boolean) : NfcLinkStatus

    /** The tag carries another account's code; nothing is saved until one of the two is picked. */
    data class SomeonesData(val canMakeYours: Boolean) : NfcLinkStatus

    /** Writing this phone's code takes the tag against the phone again. */
    data object HoldAgainToMakeYours : NfcLinkStatus
    data object HoldToRemoveData : NfcLinkStatus
    data object TooSmall : NfcLinkStatus
    data object DataRemoved : NfcLinkStatus

    /** Not the tag this was started for. [waiting] is the state to go back to listening in. */
    data class WrongTag(val waiting: NfcLinkStatus) : NfcLinkStatus
    data object Error : NfcLinkStatus

    /** Reached by tapping a tag on this screen while Monolith is active. */
    data object Locked : NfcLinkStatus

    // Setup only: the tapped tag carries a code from an earlier install.
    data object Checking : NfcLinkStatus
    data class OfferRestore(val backupAt: Long?, val hasBackup: Boolean) : NfcLinkStatus
    data object CheckFailed : NfcLinkStatus
    data object Unreadable : NfcLinkStatus
    data object Restoring : NfcLinkStatus
    data class Restored(val hasBackup: Boolean) : NfcLinkStatus

    /** Restored, and the backup brought other tags too: a look at them before moving on. */
    data class ReviewTags(val hasBackup: Boolean, val tags: List<NfcTagLink>) : NfcLinkStatus
}

@HiltViewModel
class NfcLinkViewModel @Inject constructor(
    private val linking: TagLinkingUseCase,
    private val tagRestore: TagRestoreUseCase,
    private val nfcTagBus: NfcTagBus,
    private val nfcManager: NfcManager,
) : ViewModel() {

    private val _status = MutableStateFlow<NfcLinkStatus>(NfcLinkStatus.WaitingForTap)
    val status: StateFlow<NfcLinkStatus> = _status

    /** Setup's tag step: a tapped tag can bring an earlier install back, and backup counts as on. */
    private var offersRestore = false
    private var purpose = NfcLinkPurpose.ADD

    /** The tag an action names (from the list, or the one just linked), checked on the next tap. */
    private var expectedUid: String? = null

    /** The last tag tapped, for the choices that act on it without another tap. */
    private var lastTag: Tag? = null
    private var begun = false

    init {
        nfcTagBus.setMode(NfcBusMode.LINKING)
        nfcTagBus.tagEvents.onEach(::onTag).launchIn(viewModelScope)
    }

    /** Called once by the screen with what it was opened for. */
    fun begin(purpose: NfcLinkPurpose, uid: String?, offersRestore: Boolean) {
        if (begun) return
        begun = true
        this.purpose = purpose
        this.offersRestore = offersRestore
        expectedUid = uid
        _status.value = if (!nfcManager.isNfcSupported) NfcLinkStatus.NfcUnsupported else waitingState()
    }

    private fun waitingState(): NfcLinkStatus = when (purpose) {
        NfcLinkPurpose.ADD -> NfcLinkStatus.WaitingForTap
        NfcLinkPurpose.MAKE_YOURS -> NfcLinkStatus.HoldAgainToMakeYours
        NfcLinkPurpose.REMOVE_DATA -> NfcLinkStatus.HoldToRemoveData
    }

    private suspend fun onTag(tag: Tag) {
        val waiting = when (val current = _status.value) {
            is NfcLinkStatus.WrongTag -> current.waiting
            NfcLinkStatus.WaitingForTap, NfcLinkStatus.HoldAgainToMakeYours, NfcLinkStatus.HoldToRemoveData -> current
            else -> return
        }
        lastTag = tag
        when (waiting) {
            NfcLinkStatus.HoldAgainToMakeYours -> {
                _status.value = NfcLinkStatus.Writing
                show(linking.makeYours(tag, newInstall = offersRestore, expectedUid = expectedUid), waiting)
            }
            NfcLinkStatus.HoldToRemoveData -> {
                val uid = expectedUid ?: return
                _status.value = NfcLinkStatus.Writing
                val outcome = linking.removeYourData(tag, uid)
                if (outcome is TagLinkOutcome.Linked) _status.value = NfcLinkStatus.DataRemoved else show(outcome, waiting)
            }
            else -> {
                if (offersRestore) {
                    _status.value = NfcLinkStatus.Checking
                    if (showCheck(tagRestore.check(tag))) return
                }
                _status.value = NfcLinkStatus.Writing
                show(linking.add(tag, newInstall = offersRestore), waiting)
            }
        }
    }

    /** True when [check] needs an answer before anything is written to the tag. */
    private fun showCheck(check: TagCheck): Boolean {
        _status.value = when (check) {
            TagCheck.NoCode -> return false
            is TagCheck.Offer -> NfcLinkStatus.OfferRestore(check.backupAt, check.hasBackup)
            TagCheck.Unreachable -> NfcLinkStatus.CheckFailed
            TagCheck.Unreadable -> NfcLinkStatus.Unreadable
        }
        return true
    }

    private fun show(outcome: TagLinkOutcome, waiting: NfcLinkStatus) {
        _status.value = when (outcome) {
            is TagLinkOutcome.Linked -> {
                expectedUid = outcome.link.uid
                NfcLinkStatus.Linked(
                    askYourData = outcome.askYourData,
                    carriesYourData = outcome.link.carriesYourData,
                    uidOnly = outcome.link.mode == TagLinkMode.FALLBACK_UID,
                )
            }
            is TagLinkOutcome.SomeonesData -> NfcLinkStatus.SomeonesData(outcome.canMakeYours)
            is TagLinkOutcome.TooSmall -> NfcLinkStatus.TooSmall
            TagLinkOutcome.WrongTag -> NfcLinkStatus.WrongTag(waiting)
            TagLinkOutcome.Locked -> NfcLinkStatus.Locked
            TagLinkOutcome.Failed -> NfcLinkStatus.Error
        }
    }

    /** "Link to my data", after a tag was linked as shared: the same tag, held again. */
    fun linkToMyData() {
        if ((_status.value as? NfcLinkStatus.Linked)?.askYourData != true) return
        _status.value = NfcLinkStatus.HoldAgainToMakeYours
    }

    /** "Keep it shared": already linked, so only the question goes. */
    fun keepShared() {
        val linked = _status.value as? NfcLinkStatus.Linked ?: return
        _status.value = linked.copy(askYourData = false)
    }

    /** "Use as a shared tag", for a tag carrying someone's data, or setup's "Not mine". */
    fun useAsShared() {
        val tag = lastTag ?: return
        val current = _status.value
        if (current !is NfcLinkStatus.SomeonesData && current !is NfcLinkStatus.OfferRestore) return
        _status.value = NfcLinkStatus.Writing
        viewModelScope.launch { show(linking.useAsShared(tag), NfcLinkStatus.WaitingForTap) }
    }

    /**
     * "Make it yours" for a tag carrying someone's data, or setup's "Start fresh and make it
     * mine". Whichever tag comes next gets this phone's code.
     */
    fun makeYours() {
        expectedUid = null
        _status.value = NfcLinkStatus.HoldAgainToMakeYours
    }

    fun restore() {
        if (_status.value !is NfcLinkStatus.OfferRestore) return
        _status.value = NfcLinkStatus.Restoring
        viewModelScope.launch {
            _status.value = when (val result = tagRestore.restore()) {
                is TagRestoreResult.Done -> if (result.restoredTags.isEmpty()) {
                    NfcLinkStatus.Restored(result.hasBackup)
                } else {
                    NfcLinkStatus.ReviewTags(result.hasBackup, result.restoredTags)
                }
                TagRestoreResult.Failed -> NfcLinkStatus.CheckFailed
            }
        }
    }

    /** Drops a tag the restore brought back, from the review. */
    fun removeRestoredTag(uid: String) {
        val review = _status.value as? NfcLinkStatus.ReviewTags ?: return
        _status.value = review.copy(tags = review.tags.filterNot { it.uid == uid })
        viewModelScope.launch { linking.unlink(uid) }
    }

    /** Done looking at the restored tags: on as any restore goes. */
    fun restoredTagsReviewed() {
        val review = _status.value as? NfcLinkStatus.ReviewTags ?: return
        _status.value = NfcLinkStatus.Restored(review.hasBackup)
    }

    /**
     * The screen has moved on from a restore. Settled as a plain link, so coming Back to this step
     * shows the linked tag instead of replaying the restore's navigation.
     */
    fun restoreHandled() {
        if (_status.value is NfcLinkStatus.Restored) {
            _status.value = NfcLinkStatus.Linked(askYourData = false, carriesYourData = true, uidOnly = false)
        }
    }

    fun tryAgain() {
        _status.value = NfcLinkStatus.Checking
        viewModelScope.launch {
            // Nothing to offer any more (the identity went meanwhile): a blank tag, still to write.
            if (!showCheck(tagRestore.recheck())) makeYours()
        }
    }

    fun retry() {
        _status.value = waitingState()
    }

    override fun onCleared() {
        nfcTagBus.setMode(NfcBusMode.TOGGLE)
        super.onCleared()
    }
}
