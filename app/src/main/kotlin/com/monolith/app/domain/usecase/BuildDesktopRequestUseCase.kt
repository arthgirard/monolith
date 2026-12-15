package com.monolith.app.domain.usecase

import com.monolith.app.data.leaderboard.DesktopRequest
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.BlockRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The phone's lock as its computers need it. Times are relative to [now]: the server turns them
 * into its own clock's, so a phone clock that is off still lands right on the computer. A bypass
 * or an app unlock moves the session start past its window, so the age goes out negative: the
 * computer's clock restarts when the pause ends, like the phone's.
 */
class BuildDesktopRequestUseCase @Inject constructor(
    private val blockRepository: BlockRepository,
    private val appRepository: AppRepository,
) {
    suspend operator fun invoke(now: Long): DesktopRequest {
        val state = blockRepository.observeBlockState().first()
        val sessionStart = blockRepository.observeActiveSessionStart().first()
        return DesktopRequest(
            active = state.isActive,
            sessionAgeMs = sessionStart?.takeIf { state.isActive }?.let { now - it },
            bypassEndsInMs = state.bypassExpiresAtMillis?.let { it - now }?.takeIf { state.isActive && it > 0 },
            apps = appRepository.observeBlockedPackages().first().sorted(),
        )
    }
}
