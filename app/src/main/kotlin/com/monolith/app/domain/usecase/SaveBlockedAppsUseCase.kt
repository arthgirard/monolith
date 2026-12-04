package com.monolith.app.domain.usecase

import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.BlockRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Saves the blocked-app list. While Monolith is active only additions go through: blocking one
 * more app only ever takes a door away, but unblocking one would open a way out that skips the
 * tag, so any selection that drops an app is refused until the tag turns Monolith off.
 */
class SaveBlockedAppsUseCase @Inject constructor(
    private val appRepository: AppRepository,
    private val blockRepository: BlockRepository,
) {
    suspend operator fun invoke(packages: Set<String>): Result<Unit> {
        val state = blockRepository.observeBlockState().first()
        if (state.isActive) {
            val current = appRepository.observeBlockedPackages().first()
            if (!packages.containsAll(current)) {
                return Result.failure(IllegalStateException("Monolith is active; unlock with your tag to unblock an app."))
            }
        }
        appRepository.setBlockedPackages(packages)
        return Result.success(Unit)
    }
}
