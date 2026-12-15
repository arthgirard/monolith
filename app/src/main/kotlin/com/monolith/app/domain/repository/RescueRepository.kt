package com.monolith.app.domain.repository

import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import kotlinx.coroutines.flow.Flow

/** What a check of the open rescue code found. */
sealed interface RescueCheck {
    /** No code is open. */
    data object None : RescueCheck
    data object Waiting : RescueCheck
    data object Released : RescueCheck
    data class Failed(val error: LeaderboardError) : RescueCheck
}

/** A stuck phone's way to the developer: a code to mail, and whether it was released. */
interface RescueRepository {
    val code: Flow<String?>
    val checkedAt: Flow<Long?>
    val releasedAt: Flow<Long?>

    /** The open code, made on the server if there is none yet. */
    suspend fun start(): LeaderboardResult<String>
    suspend fun check(now: Long): RescueCheck
    suspend fun clearReleased()

    /** The lock ended some other way: stop asking about the open code. */
    suspend fun close()
}
