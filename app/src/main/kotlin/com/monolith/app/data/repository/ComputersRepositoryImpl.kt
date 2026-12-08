package com.monolith.app.data.repository

import com.monolith.app.data.computers.ComputersStore
import com.monolith.app.data.leaderboard.ComputerDto
import com.monolith.app.data.leaderboard.DesktopRequest
import com.monolith.app.data.leaderboard.IdentityStore
import com.monolith.app.data.leaderboard.LeaderboardApi
import com.monolith.app.data.leaderboard.toDomain
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.Identity
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.model.andThen
import com.monolith.app.domain.model.map
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.repository.LinkCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Computers hang off the friends identity: same token, same 401 handling. */
@Singleton
class ComputersRepositoryImpl @Inject constructor(
    private val api: LeaderboardApi,
    private val store: ComputersStore,
    private val identities: IdentityStore,
    private val identityManager: IdentityManager,
) : ComputersRepository {

    override val computers: Flow<List<Computer>> = store.computers
    override val extraSites: Flow<List<String>> = store.extraSites

    // A computer whose extension was removed still counts until it is unlinked: the server keeps
    // its row, and taking the phone's state off the server is the unlink's job.
    override val anyLinked: Flow<Boolean> = store.computers.map { it.isNotEmpty() }

    override suspend fun refresh(): LeaderboardResult<Unit> {
        val identity = identities.identity.first() ?: return LeaderboardResult.Ok(Unit).also { store.clear() }
        return identityManager.guarded(identity) { api.computers(identity.token) }
            .andThen { store.save(it.computers.map(ComputerDto::toDomain), it.sites) }
    }

    override suspend fun newCode(): LeaderboardResult<LinkCode> {
        val ensured = identityManager.ensureIdentity(null)
        if (ensured is LeaderboardResult.Err) return ensured
        val identity = identities.identity.first() ?: return LeaderboardResult.Err(LeaderboardError.UNAUTHORIZED)
        return identityManager.guarded(identity) { api.linkCode(identity.token) }.map { LinkCode(it.code, it.expiresAt) }
    }

    override suspend fun unlink(id: String): LeaderboardResult<Unit> {
        val identity = identities.identity.first() ?: return LeaderboardResult.Err(LeaderboardError.UNAUTHORIZED)
        val result = identityManager.guarded(identity) { api.unlink(identity.token, id) }
        if (result is LeaderboardResult.Err) return result
        refresh()
        return LeaderboardResult.Ok(Unit)
    }

    override suspend fun pushDesktop(request: DesktopRequest): LeaderboardResult<Unit> {
        val identity: Identity = identities.identity.first() ?: return LeaderboardResult.Ok(Unit)
        val result = identityManager.guarded(identity) { api.putDesktop(identity.token, request) }
        // Every computer went (unlinked elsewhere): stop telling nobody about the lock.
        if (result is LeaderboardResult.Err && result.error == LeaderboardError.NO_COMPUTERS) store.clear()
        return result
    }
}
