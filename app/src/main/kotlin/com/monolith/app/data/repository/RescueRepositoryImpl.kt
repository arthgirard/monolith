package com.monolith.app.data.repository

import com.monolith.app.data.leaderboard.IdentityStore
import com.monolith.app.data.leaderboard.LeaderboardApi
import com.monolith.app.data.rescue.RescueStore
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.RescueCheck
import com.monolith.app.domain.repository.RescueRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Rescue codes hang off the friends identity, made on the spot for a phone that has none. */
@Singleton
class RescueRepositoryImpl @Inject constructor(
    private val api: LeaderboardApi,
    private val store: RescueStore,
    private val identities: IdentityStore,
    private val identityManager: IdentityManager,
) : RescueRepository {

    override val code: Flow<String?> = store.code
    override val checkedAt: Flow<Long?> = store.checkedAt
    override val releasedAt: Flow<Long?> = store.releasedAt

    override suspend fun start(): LeaderboardResult<String> {
        val ensured = identityManager.ensureIdentity(null)
        if (ensured is LeaderboardResult.Err) return ensured
        val identity = identities.identity.first() ?: return LeaderboardResult.Err(LeaderboardError.UNAUTHORIZED)
        return when (val result = identityManager.guarded(identity) { api.startRescue(identity.token) }) {
            is LeaderboardResult.Ok -> LeaderboardResult.Ok(result.value.code).also { store.open(result.value.code) }
            is LeaderboardResult.Err -> result
        }
    }

    override suspend fun check(now: Long): RescueCheck {
        if (store.code.first() == null) return RescueCheck.None
        val identity = identities.identity.first() ?: return RescueCheck.None.also { store.forget() }
        return when (val result = identityManager.guarded(identity) { api.rescue(identity.token) }) {
            is LeaderboardResult.Ok -> if (result.value.released) {
                store.released(now)
                RescueCheck.Released
            } else {
                store.checked(now)
                RescueCheck.Waiting
            }
            is LeaderboardResult.Err -> if (result.error == LeaderboardError.NOT_FOUND) {
                store.forget()
                RescueCheck.None
            } else {
                RescueCheck.Failed(result.error)
            }
        }
    }

    override suspend fun clearReleased() = store.clearReleased()

    override suspend fun close() = store.forget()
}
