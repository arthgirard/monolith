package com.monolith.app.ui.home

import com.monolith.app.service.EnforcementStatus

/** What Home says right now. One of four, decided in one place so the screen only renders it. */
sealed interface HomeStatus {
    /** Nothing read yet. Shows nothing rather than a guess that would flash or replay the climb. */
    data object Loading : HomeStatus

    /** Off, and no tag to turn it back off with: linking comes first. */
    data object NoTag : HomeStatus

    /** Off, tag linked: ready to lock in. [released] after the developer ended a lock, until the next one. */
    data class Ready(val released: Boolean) : HomeStatus

    /** On and holding. [showEmergency] only while a bypass is still allowed and unused. */
    data class LockedIn(val awayMillis: Long, val showEmergency: Boolean) : HomeStatus

    /** On, but held open by a bypass or an app unlock. Still the locked-in palette. */
    data class Paused(val pause: EnforcementStatus) : HomeStatus
}

fun homeStatus(state: HomeUiState): HomeStatus {
    if (!state.loaded) return HomeStatus.Loading
    state.pause?.let { return HomeStatus.Paused(it) }
    val block = state.blockState
    if (block.isActive) {
        val start = state.sessionStartMillis ?: state.nowMillis
        return HomeStatus.LockedIn(
            awayMillis = (state.nowMillis - start).coerceAtLeast(0L),
            showEmergency = state.strictness.allowsEmergencyBypass && !block.bypassUsed,
        )
    }
    return if (!state.hasTag) HomeStatus.NoTag else HomeStatus.Ready(released = state.released)
}
