package com.monolith.app.data.repository

import com.monolith.app.data.computers.ComputersStore
import com.monolith.app.data.leaderboard.ComputerDto
import com.monolith.app.data.leaderboard.ComputersResponse
import com.monolith.app.data.leaderboard.DesktopRequest
import com.monolith.app.data.leaderboard.LinkCodeResponse
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.Identity
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.LinkCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class FakeComputersStore(computers: List<Computer> = emptyList(), sites: List<String> = emptyList()) : ComputersStore {
    override val computers = MutableStateFlow(computers)
    override val extraSites = MutableStateFlow(sites)
    override suspend fun save(computers: List<Computer>, sites: List<String>) {
        this.computers.value = computers
        extraSites.value = sites
    }
    override suspend fun clear() = save(emptyList(), emptyList())
}

class ComputersRepositoryTest {

    private val laptop = ComputerDto("c1", "Chrome on Linux", lastSeenAt = 10, asleepAt = null, removedAt = null, forced = true, quiet = false)
    private val identity = Identity("tok", "Ana", emptyList(), master = "MASTER")

    private fun repo(api: FakeLeaderboardApi, store: FakeComputersStore, ids: FakeIdentityStore = FakeIdentityStore(identity)) =
        ComputersRepositoryImpl(api, store, ids, IdentityManager(api, ids, FakeDisplayNameStore("Ana")))

    @Test
    fun `refresh caches the computers and the sites added on them`() = runBlocking {
        val api = FakeLeaderboardApi().apply { computersResult = LeaderboardResult.Ok(ComputersResponse(listOf(laptop), listOf("news.ycombinator.com"))) }
        val store = FakeComputersStore()
        val repo = repo(api, store)

        assertEquals(LeaderboardResult.Ok(Unit), repo.refresh())

        assertEquals(listOf(Computer("c1", "Chrome on Linux", 10, null, null, forced = true, quiet = false)), repo.computers.first())
        assertEquals(listOf("news.ycombinator.com"), repo.extraSites.first())
        assertEquals(listOf("tok"), api.computersTokens)
    }

    @Test
    fun `anyLinked reads the cache without the network`() = runBlocking {
        val api = FakeLeaderboardApi()
        val linked = repo(api, FakeComputersStore(listOf(Computer("c1", "Firefox on Windows", 1, null, null, false, false))))
        val none = repo(api, FakeComputersStore())

        assertTrue(linked.anyLinked.first())
        assertFalse(none.anyLinked.first())
        assertTrue(api.computersTokens.isEmpty())
    }

    @Test
    fun `newCode makes an identity first when there is none`() = runBlocking {
        val api = FakeLeaderboardApi().apply { linkCodeResult = LeaderboardResult.Ok(LinkCodeResponse("K7Q4M2XP", 600_000)) }
        val ids = FakeIdentityStore()
        val repo = repo(api, FakeComputersStore(), ids)

        val result = repo.newCode()

        assertEquals(LeaderboardResult.Ok(LinkCode("K7Q4M2XP", 600_000)), result)
        assertEquals(1, api.registerRequests.size)
        assertEquals(listOf(ids.identity.value!!.token), api.linkCodeTokens)
    }

    @Test
    fun `newCode passes on the server's limit`() = runBlocking {
        val api = FakeLeaderboardApi().apply { linkCodeResult = LeaderboardResult.Err(LeaderboardError.TOO_MANY_COMPUTERS) }

        assertEquals(LeaderboardResult.Err(LeaderboardError.TOO_MANY_COMPUTERS), repo(api, FakeComputersStore()).newCode())
    }

    @Test
    fun `pushDesktop answered no_computers forgets the computers`() = runBlocking {
        val api = FakeLeaderboardApi().apply { putDesktopResult = LeaderboardResult.Err(LeaderboardError.NO_COMPUTERS) }
        val store = FakeComputersStore(listOf(Computer("c1", "Chrome on Mac", 1, null, null, false, false)), listOf("x.com"))
        val repo = repo(api, store)
        val request = DesktopRequest(active = true, sessionAgeMs = 1_000, bypassEndsInMs = null, apps = listOf("com.instagram.android"))

        repo.pushDesktop(request)

        assertEquals(listOf(request), api.desktopRequests)
        assertFalse(repo.anyLinked.first())
        assertTrue(store.extraSites.value.isEmpty())
    }

    @Test
    fun `pushDesktop without an identity sends nothing`() = runBlocking {
        val api = FakeLeaderboardApi()
        val repo = repo(api, FakeComputersStore(), FakeIdentityStore())

        repo.pushDesktop(DesktopRequest(active = false, sessionAgeMs = null, bypassEndsInMs = null, apps = emptyList()))

        assertTrue(api.desktopRequests.isEmpty())
    }

    @Test
    fun `unlink refreshes the list after it worked`() = runBlocking {
        val api = FakeLeaderboardApi().apply { computersResult = LeaderboardResult.Ok(ComputersResponse(emptyList(), emptyList())) }
        val store = FakeComputersStore(listOf(Computer("c1", "Chrome on Mac", 1, null, null, false, false)))
        val repo = repo(api, store)

        assertEquals(LeaderboardResult.Ok(Unit), repo.unlink("c1"))

        assertEquals(listOf("c1"), api.unlinked)
        assertEquals(1, api.computersTokens.size)
        assertFalse(repo.anyLinked.first())
    }

    @Test
    fun `unlink while locked in keeps the list`() = runBlocking {
        val api = FakeLeaderboardApi().apply { unlinkResult = LeaderboardResult.Err(LeaderboardError.LOCKED_IN) }
        val store = FakeComputersStore(listOf(Computer("c1", "Chrome on Mac", 1, null, null, false, false)))

        assertEquals(LeaderboardResult.Err(LeaderboardError.LOCKED_IN), repo(api, store).unlink("c1"))
        assertTrue(api.computersTokens.isEmpty())
        assertEquals(1, store.computers.value.size)
    }

    @Test
    fun `a dead token clears the identity like the other calls`() = runBlocking {
        val api = FakeLeaderboardApi().apply { deadTokens += "tok" }
        val ids = FakeIdentityStore(identity)

        assertEquals(LeaderboardResult.Err(LeaderboardError.UNAUTHORIZED), repo(api, FakeComputersStore(), ids).refresh())
        assertNull(ids.identity.value)
    }
}
