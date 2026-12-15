package com.monolith.app.domain.usecase

import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.RescueCheck
import com.monolith.app.domain.repository.RescueRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Asks whether the developer released this phone's code, and ends the lock if so. A release only
 * ever turns Monolith off: if a tag already did that, there is nothing to end and nothing for Home
 * to announce.
 */
class CheckRescueUseCase @Inject constructor(
    private val rescues: RescueRepository,
    private val blockRepository: BlockRepository,
    private val endLock: EndLockUseCase,
) {
    suspend operator fun invoke(now: Long): RescueCheck {
        val result = rescues.check(now)
        if (result == RescueCheck.Released) {
            if (blockRepository.observeBlockState().first().isActive) endLock() else rescues.clearReleased()
        }
        return result
    }
}
