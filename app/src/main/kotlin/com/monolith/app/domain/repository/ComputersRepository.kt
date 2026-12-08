package com.monolith.app.domain.repository

import com.monolith.app.data.leaderboard.DesktopRequest
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.LeaderboardResult
import kotlinx.coroutines.flow.Flow

/** A one-time code a computer types to link, valid until [expiresAt]. */
data class LinkCode(val code: String, val expiresAt: Long)

/** The computers that follow this phone's lock, as last fetched. */
interface ComputersRepository {
    val computers: Flow<List<Computer>>

    /** Sites added on the computers, shared by all of them. */
    val extraSites: Flow<List<String>>

    /** From the cache alone: whether the phone has anyone to tell about its lock. */
    val anyLinked: Flow<Boolean>
    suspend fun refresh(): LeaderboardResult<Unit>
    suspend fun newCode(): LeaderboardResult<LinkCode>
    suspend fun unlink(id: String): LeaderboardResult<Unit>
    suspend fun pushDesktop(request: DesktopRequest): LeaderboardResult<Unit>
}
