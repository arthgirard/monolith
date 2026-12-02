package com.monolith.app.ui.home

import com.monolith.app.service.EnforcementStatus

/** What Home says right now. One of four, decided in one place so the screen only renders it. */
sealed interface HomeStatus {
    /** Off, and no tag to turn it back off with: linking comes first. */
    data object NoTag : HomeStatus

    /** Off, tag linked: ready to lock in. */
    data object Ready : HomeStatus

    /** On and holding. [showEmergency] only while a bypass is still allowed and unused. */
    data class LockedIn(val awayMillis: Long, val showEmergency: Boolean) : HomeStatus

    /** On, but held open by a bypass or an app unlock. Still the locked-in palette. */
    data class Paused(val pause: EnforcementStatus) : HomeStatus
}

fun homeStatus(state: HomeUiState): HomeStatus {
    state.pause?.let { return HomeStatus.Paused(it) }
    val block = state.blockState
    if (block.isActive) {
        val start = state.sessionStartMillis ?: state.nowMillis
        return HomeStatus.LockedIn(
            awayMillis = (state.nowMillis - start).coerceAtLeast(0L),
            showEmergency = state.strictness.allowsEmergencyBypass && !block.bypassUsed,
        )
    }
    return if (state.linkedTag == null) HomeStatus.NoTag else HomeStatus.Ready
}
