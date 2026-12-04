package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.AppUnlock
import com.monolith.app.domain.model.BlockState
import com.monolith.app.domain.repository.AppUnlockRepository
import com.monolith.app.domain.repository.BlockRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Pauses run out on the wall clock, so setting the phone's clock back would stretch one: a
 * 15-minute bypass becomes a day. Called whenever the clock is set; if it went back, every pause
 * still running ends now.
 *
 * [shiftMillis] is how far the clock moved, when the process was alive to measure it. When it
 * wasn't, a pause with more time left than it could ever have been granted gives the rollback
 * away instead. Small corrections from network time sit inside [TOLERANCE_MILLIS] and are left
 * alone, as is a clock set forward, which only ends a pause sooner.
 *
 * Returns whether anything was ended.
 */
class EndPausesOnClockRollbackUseCase @Inject constructor(
    private val blockRepository: BlockRepository,
    private val appUnlockRepository: AppUnlockRepository,
    private val resumeBlocking: ResumeBlockingUseCase,
) {
    suspend operator fun invoke(shiftMillis: Long?): Boolean {
        val now = System.currentTimeMillis()
        val state = blockRepository.observeBlockState().first()
        val unlocks = appUnlockRepository.observeUnlockedPackages().first()
        if (!rolledBack(shiftMillis, state, unlocks, now)) return false
        return resumeBlocking()
    }

    companion object {
        const val TOLERANCE_MILLIS: Long = 60_000L

        internal fun rolledBack(shiftMillis: Long?, state: BlockState, unlocks: Map<String, Long>, now: Long): Boolean {
            if (!state.isActive) return false
            if (shiftMillis != null && shiftMillis < -TOLERANCE_MILLIS) return true
            val bypassLeft = state.bypassExpiresAtMillis?.let { it - now } ?: 0L
            if (bypassLeft > BlockState.BYPASS_DURATION_MILLIS + TOLERANCE_MILLIS) return true
            return unlocks.values.any { it - now > AppUnlock.DURATION_MILLIS + TOLERANCE_MILLIS }
        }
    }
}
