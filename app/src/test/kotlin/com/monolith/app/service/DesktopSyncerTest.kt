package com.monolith.app.service

import com.monolith.app.data.leaderboard.DesktopRequest
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.repository.LinkCode
import com.monolith.app.domain.usecase.BuildDesktopRequestUseCase
import com.monolith.app.domain.usecase.FakeAppRepository
import com.monolith.app.domain.usecase.FakeBlockRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class FakeComputersRepository(linked: Boolean) : ComputersRepository {
    override val computers = MutableStateFlow<List<Computer>>(emptyList())
    override val extraSites = MutableStateFlow<List<String>>(emptyList())
    override val anyLinked = MutableStateFlow(linked)
    val pushes = mutableListOf<DesktopRequest>()
    var pushResult: LeaderboardResult<Unit> = LeaderboardResult.Ok(Unit)
    var newCodeResult: LeaderboardResult<LinkCode> = LeaderboardResult.Ok(LinkCode("ABCDEFGH", 0))
    var refreshCount = 0
    var onRefresh: () -> Unit = {}
    override suspend fun refresh(): LeaderboardResult<Unit> {
        refreshCount++
        onRefresh()
        return LeaderboardResult.Ok(Unit)
    }
    override suspend fun newCode(): LeaderboardResult<LinkCode> = newCodeResult
    override suspend fun unlink(id: String): LeaderboardResult<Unit> = LeaderboardResult.Ok(Unit)
    override suspend fun pushDesktop(request: DesktopRequest): LeaderboardResult<Unit> {
        pushes += request
        return pushResult
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopSyncerTest {

    private val blocks = FakeBlockRepository(initiallyActive = false)
    private val apps = FakeAppRepository(blocked = setOf("com.instagram.android"))

    private var retries = 0

    private fun TestScope.started(linked: Boolean): FakeComputersRepository {
        val computers = FakeComputersRepository(linked)
        DesktopSyncer(blocks, apps, computers, BuildDesktopRequestUseCase(blocks, apps), { retries++ }) { testScheduler.currentTime }
            .start(backgroundScope)
        runCurrent()
        return computers
    }

    @Test
    fun `nothing is sent while no computer is linked`() = runTest {
        val computers = started(linked = false)

        blocks.setBlockModeActive(true)
        apps.setBlockedPackages(setOf("com.discord"))
        advanceTimeBy(60_000)

        assertEquals(emptyList<DesktopRequest>(), computers.pushes)
    }

    @Test
    fun `locking in is sent at once`() = runTest {
        val computers = started(linked = true)
        computers.pushes.clear()

        blocks.setBlockModeActive(true)
        runCurrent()

        assertEquals(true, computers.pushes.single().active)
    }

    @Test
    fun `a bypass is sent at once`() = runTest {
        blocks.setBlockModeActive(true)
        val computers = started(linked = true)
        computers.pushes.clear()

        blocks.startBypass(5 * 60_000)
        runCurrent()

        assertEquals(1, computers.pushes.size)
    }

    @Test
    fun `a change to the blocked apps waits for things to settle`() = runTest {
        val computers = started(linked = true)
        computers.pushes.clear()

        apps.setBlockedPackages(setOf("com.instagram.android", "com.discord"))
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(0, computers.pushes.size)

        advanceTimeBy(1_500)
        runCurrent()
        assertEquals(listOf("com.discord", "com.instagram.android"), computers.pushes.single().apps)
    }

    @Test
    fun `linking a computer sends the state straight away`() = runTest {
        val computers = started(linked = false)

        computers.anyLinked.value = true
        runCurrent()

        assertEquals(1, computers.pushes.size)
    }

    @Test
    fun `pushNow does nothing and succeeds with no computer`() = runTest {
        val computers = FakeComputersRepository(linked = false)
        val syncer = DesktopSyncer(blocks, apps, computers, BuildDesktopRequestUseCase(blocks, apps), { retries++ }) { 0L }

        assertEquals(true, syncer.pushNow())
        assertEquals(0, computers.pushes.size)
    }

    @Test
    fun `an unlock sent offline is sent again once online`() = runTest {
        blocks.setBlockModeActive(true)
        val computers = started(linked = true)
        computers.pushResult = LeaderboardResult.Err(LeaderboardError.NETWORK)

        blocks.setBlockModeActive(false)
        runCurrent()

        assertEquals(false, computers.pushes.last().active)
        assertEquals(1, retries)
    }

    @Test
    fun `a refused push is not sent again`() = runTest {
        val computers = started(linked = true)
        computers.pushResult = LeaderboardResult.Err(LeaderboardError.UNAUTHORIZED)

        blocks.setBlockModeActive(true)
        runCurrent()

        assertEquals(0, retries)
    }
}
