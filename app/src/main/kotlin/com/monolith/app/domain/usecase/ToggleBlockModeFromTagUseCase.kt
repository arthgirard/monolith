package com.monolith.app.domain.usecase

import android.nfc.Tag
import com.monolith.app.domain.model.NfcTapResult
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.repository.AppUnlockRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.TagProvisioner
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** A tap of any linked tag flips Monolith on/off; an unrecognized tag is ignored. */
class ToggleBlockModeFromTagUseCase @Inject constructor(
    private val tagProvisioner: TagProvisioner,
    private val blockRepository: BlockRepository,
    private val appUnlockRepository: AppUnlockRepository,
) {
    suspend operator fun invoke(tag: Tag): NfcTapResult {
        val tags = blockRepository.observeLinkedTags().first()
        if (tags.isEmpty()) return NfcTapResult.NoTagLinked

        val tappedId = tagProvisioner.identifyTag(tag)
        val linked = tags.firstOrNull { tappedId == it.uid || (it.ndefUri != null && tappedId == it.ndefUri) }
            ?: return NfcTapResult.UnknownTag

        // A tag linked before Monolith recorded technologies falls back to listening on NfcA,
        // which nearly every tag answers to. This is the first moment the real tag is in hand
        // again, so take the chance to record what it actually is and shrink that claim for good.
        if (linked.mode == TagLinkMode.FALLBACK_UID && linked.dispatchTech == null) {
            tagProvisioner.dispatchTechFor(tag)?.let { tech ->
                blockRepository.saveLinkedTag(linked.copy(dispatchTech = tech))
            }
        }

        // What a writable tag carries can change behind this phone's back: re-linked on another
        // phone, or linked before codes were written. Only a code actually read is recorded; a
        // missed read is not proof the code is gone. A shared tag's code is recorded too, but
        // only a tag this phone wrote its own code on is ever told it carries an old one.
        if (linked.mode == TagLinkMode.SMART_NDEF) {
            tagProvisioner.readCode(tag)?.let { onTag ->
                if (onTag != linked.code) blockRepository.saveLinkedTag(linked.copy(code = onTag))
            }
        }

        val current = blockRepository.observeBlockState().first()
        val nowActive = !current.isActive
        blockRepository.setBlockModeActive(nowActive)
        // Any tap, on or off, starts a fresh cycle: clears a running/expired bypass so its
        // countdown can't linger on screen after the tap turned Monolith off, and frees up the
        // one-bypass-per-cycle allowance for next time Monolith comes on.
        blockRepository.clearBypass()
        // Same reasoning for per-app unlocks and their code-breakers: a five-minute unlock bought
        // in the old cycle must not still be running when Monolith comes back on -- that app
        // blocks again like any other, and its next attempt starts from a new puzzle. The session
        // clock resets itself alongside this, since setBlockModeActive drops SESSION_STARTED_AT on
        // the way off (fast-forwarded unlock window included) and restamps it on the way on.
        appUnlockRepository.clearUnlocks()
        return NfcTapResult.Toggled(nowActive)
    }
}
