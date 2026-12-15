package com.monolith.app.data.repository

import com.monolith.app.data.leaderboard.RescueResponse
import com.monolith.app.data.rescue.RescueStore
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.RescueCheck
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class FakeRescueStore(code: String? = null) : RescueStore {
    override val code = MutableStateFlow(code)
    override val checkedAt = MutableStateFlow<Long?>(null)
    override val releasedAt = MutableStateFlow<Long?>(null)
    override suspend fun open(code: String) {
        this.code.value = code
        checkedAt.value = null
    }
    override suspend fun checked(at: Long) { checkedAt.value = at }
    override suspend fun released(at: Long) {
        code.value = null
        checkedAt.value = null
        releasedAt.value = at
    }
    override suspend fun forget() {
        code.value = null
        checkedAt.value = null
    }
    override suspend fun clearReleased() { releasedAt.value = null }
}

class RescueRepositoryTest {

    private fun repo(api: FakeLeaderboardApi, store: FakeRescueStore, ids: FakeIdentityStore = FakeIdentityStore()) =
        RescueRepositoryImpl(api, store, ids, IdentityManager(api, ids, FakeDisplayNameStore()))

    @Test
    fun `start registers when there is no identity and stores the code`() = runBlocking {
        val api = FakeLeaderboardApi().apply { startRescueResult = LeaderboardResult.Ok(RescueResponse("K7QX29MD")) }
        val store = FakeRescueStore()

        assertEquals(LeaderboardResult.Ok("K7QX29MD"), repo(api, store).start())

        assertEquals("K7QX29MD", store.code.value)
        assertEquals(1, api.registerRequests.size)
        assertEquals(1, api.startRescueTokens.size)
    }

    @Test
    fun `check with no open code is None and calls nothing`() = runBlocking {
        val api = FakeLeaderboardApi()

        assertEquals(RescueCheck.None, repo(api, FakeRescueStore()).check(now = 1_000))

        assertTrue(api.rescueTokens.isEmpty())
    }

    @Test
    fun `check while open and not released is Waiting and records the time`() = runBlocking {
        val api = FakeLeaderboardApi().apply { rescueResult = LeaderboardResult.Ok(RescueResponse("K7QX29MD", released = false)) }
        val store = FakeRescueStore("K7QX29MD")

        assertEquals(RescueCheck.Waiting, repo(api, store, identified()).check(now = 5_000))

        assertEquals(5_000L, store.checkedAt.value)
        assertEquals("K7QX29MD", store.code.first())
    }

    @Test
    fun `check released records it and forgets the code`() = runBlocking {
        val api = FakeLeaderboardApi().apply { rescueResult = LeaderboardResult.Ok(RescueResponse("K7QX29MD", released = true)) }
        val store = FakeRescueStore("K7QX29MD")

        assertEquals(RescueCheck.Released, repo(api, store, identified()).check(now = 9_000))

        assertNull(store.code.value)
        assertEquals(9_000L, store.releasedAt.value)
    }

    @Test
    fun `check offline is Failed and keeps the code`() = runBlocking {
        val api = FakeLeaderboardApi().apply { rescueResult = LeaderboardResult.Err(LeaderboardError.NETWORK) }
        val store = FakeRescueStore("K7QX29MD")

        assertEquals(RescueCheck.Failed(LeaderboardError.NETWORK), repo(api, store, identified()).check(now = 1))

        assertEquals("K7QX29MD", store.code.value)
    }

    @Test
    fun `a code the server no longer knows is forgotten`() = runBlocking {
        val api = FakeLeaderboardApi().apply { rescueResult = LeaderboardResult.Err(LeaderboardError.NOT_FOUND) }
        val store = FakeRescueStore("K7QX29MD")

        assertEquals(RescueCheck.None, repo(api, store, identified()).check(now = 1))

        assertNull(store.code.value)
        assertNull(store.releasedAt.value)
    }

    private fun identified() = FakeIdentityStore(com.monolith.app.domain.model.Identity("tok", "", emptyList(), master = "MASTER"))
}
