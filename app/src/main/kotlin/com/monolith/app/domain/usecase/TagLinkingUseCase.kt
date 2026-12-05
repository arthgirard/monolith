package com.monolith.app.domain.usecase

import android.nfc.Tag
import com.monolith.app.domain.model.NfcLinkResult
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.model.TagLinkOutcome
import com.monolith.app.domain.model.placeAmong
import com.monolith.app.domain.repository.BackupRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.TagProvisioner
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Every change to the linked tags, and what a tapped tag means for them. A tag is linked as
 * shared unless it already carries this phone's code; making it yours is always a second,
 * explicit step, and someone else's code is never written over without one.
 *
 * Nothing here works while Monolith is on: a new tag would be a new way out, so tags change only
 * while it's off, like the block list. Holds the last tag [add] stopped on, for [useAsShared];
 * one instance per screen.
 */
class TagLinkingUseCase @Inject constructor(
    private val tagProvisioner: TagProvisioner,
    private val blockRepository: BlockRepository,
    private val backupRepository: BackupRepository,
) {
    private var held: Tag? = null

    /**
     * Links [tag]. [newInstall] counts backup as on, since setup turns it on by default once the
     * rest is chosen, so the question is asked there too.
     */
    suspend fun add(tag: Tag, newInstall: Boolean = false): TagLinkOutcome {
        held = null
        if (isLocked()) return TagLinkOutcome.Locked
        val facts = tagProvisioner.inspect(tag)
        val myCode = myCode(newInstall)

        if (facts.code != null && facts.code == myCode) {
            return save(tagProvisioner.existingLink(tag, facts.code).copy(carriesYourData = true), askYourData = false)
        }
        if (facts.code != null) {
            held = tag
            return TagLinkOutcome.SomeonesData(canMakeYours = facts.writable && myCode != null)
        }
        // Nothing of anyone's on it: only Monolith's link is written, and only if it's missing.
        // An unwritable tag falls back to its UID inside provisionTag.
        val link = if (facts.hasMonolithUri) tagProvisioner.existingLink(tag, null) else written(tag, null) ?: return TagLinkOutcome.Failed
        // A tag found too small before is not asked about again.
        val fits = blockRepository.observeLinkedTags().first().firstOrNull { it.uid == link.uid }?.codeFits ?: true
        val canCarry = facts.writable && fits && link.mode == TagLinkMode.SMART_NDEF
        return save(link.copy(codeFits = fits), askYourData = myCode != null && canCarry)
    }

    /** The tag [add] stopped on, linked as shared: whatever it carries stays on it. */
    suspend fun useAsShared(): TagLinkOutcome {
        val tag = held ?: return TagLinkOutcome.Failed
        if (isLocked()) return TagLinkOutcome.Locked
        held = null
        return save(tagProvisioner.existingLink(tag, tagProvisioner.inspect(tag).code), askYourData = false)
    }

    /** Writes this phone's code on [tag], over anything it carried. [expectedUid] when one was picked. */
    suspend fun makeYours(tag: Tag, newInstall: Boolean = false, expectedUid: String? = null): TagLinkOutcome {
        if (isLocked()) return TagLinkOutcome.Locked
        if (expectedUid != null && tagProvisioner.identifyTag(tag) != expectedUid) return TagLinkOutcome.WrongTag
        val myCode = myCode(newInstall) ?: return TagLinkOutcome.Failed
        val link = written(tag, myCode) ?: return TagLinkOutcome.Failed
        if (link.code == myCode) return save(link.copy(carriesYourData = true), askYourData = false)
        val shared = place(link.copy(codeFits = false))
        blockRepository.saveLinkedTag(shared)
        return TagLinkOutcome.TooSmall(shared)
    }

    /** Leaves only Monolith's link on [tag], so it stays linked here as a plain shared tag. */
    suspend fun removeYourData(tag: Tag, uid: String): TagLinkOutcome {
        if (isLocked()) return TagLinkOutcome.Locked
        if (tagProvisioner.identifyTag(tag) != uid) return TagLinkOutcome.WrongTag
        val link = written(tag, null) ?: return TagLinkOutcome.Failed
        if (link.mode != TagLinkMode.SMART_NDEF) return TagLinkOutcome.Failed
        return save(link, askYourData = false)
    }

    /** A blank or all-space [name] goes back to the default one. */
    suspend fun rename(uid: String, name: String?) {
        if (isLocked()) return
        val link = blockRepository.observeLinkedTags().first().firstOrNull { it.uid == uid } ?: return
        blockRepository.saveLinkedTag(link.copy(name = name?.trim()?.takeIf { it.isNotEmpty() }))
    }

    /** Forgets [uid] here. The tag itself is untouched, whatever it carries. */
    suspend fun unlink(uid: String) {
        if (isLocked()) return
        blockRepository.removeLinkedTag(uid)
    }

    private suspend fun isLocked() = blockRepository.observeBlockState().first().isActive

    private suspend fun myCode(newInstall: Boolean): String? {
        val backsUp = newInstall || backupRepository.observeBackupEnabled().first()
        return if (backsUp) backupRepository.localRecoveryCode() else null
    }

    private suspend fun written(tag: Tag, code: String?): NfcTagLink? =
        (tagProvisioner.provisionTag(tag, code) as? NfcLinkResult.Success)?.link

    private suspend fun place(link: NfcTagLink) = placeAmong(link, blockRepository.observeLinkedTags().first())

    private suspend fun save(link: NfcTagLink, askYourData: Boolean): TagLinkOutcome {
        val placed = place(link)
        blockRepository.saveLinkedTag(placed)
        return TagLinkOutcome.Linked(placed, askYourData)
    }
}
