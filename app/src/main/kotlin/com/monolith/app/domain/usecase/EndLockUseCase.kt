package com.monolith.app.domain.usecase

import com.monolith.app.domain.repository.AppUnlockRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.RescueRepository
import javax.inject.Inject

/**
 * Turns Monolith off and starts a fresh cycle, the way a tag tap does: a running or spent bypass
 * is cleared so its one-per-cycle allowance comes back, and per-app unlocks and their puzzles go.
 * The session clock resets itself: setBlockModeActive drops its start on the way off. An open
 * rescue code closes too, so a release mailed for this lock can't end a later one.
 */
class EndLockUseCase @Inject constructor(
    private val blockRepository: BlockRepository,
    private val appUnlockRepository: AppUnlockRepository,
    private val rescueRepository: RescueRepository,
) {
    suspend operator fun invoke() {
        blockRepository.setBlockModeActive(false)
        blockRepository.clearBypass()
        appUnlockRepository.clearUnlocks()
        rescueRepository.close()
    }
}
