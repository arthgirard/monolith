package com.monolith.app.service

import com.monolith.app.domain.model.GroupInfo
import com.monolith.app.domain.model.Identity
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.model.ShareSettings
import com.monolith.app.domain.usecase.FakeAppRepository
import com.monolith.app.domain.usecase.FakeBlockRepository
import com.monolith.app.domain.usecase.FakeLeaderboardRepository
import com.monolith.app.domain.usecase.SyncLeaderboardUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class LeaderboardSyncerTest {

    private val member = Identity(
        "tok",
        "Ana",
        listOf(GroupInfo("g1", "ABCDEFGH", null, 2, listOf("Sam"), ShareSettings(saved = true, streak = true, pauses = true, apps = true))),
    )

    private val retries = AtomicInteger()

    private fun syncerFor(leaderboard: FakeLeaderboardRepository): LeaderboardSyncer {
        val blocks = FakeBlockRepository()
        val apps = FakeAppRepository()
        return LeaderboardSyncer(blocks, apps, leaderboard, SyncLeaderboardUseCase(blocks, leaderboard, apps)) {
            retries.incrementAndGet()
        }
    }

    private fun uploadOnce(leaderboard: FakeLeaderboardRepository): LeaderboardSyncer = runBlocking {
        val syncer = syncerFor(leaderboard)
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            syncer.start(scope)
            withTimeout(2_000) {
                while (leaderboard.syncCalls.isEmpty()) {
                    syncer.requestSync(immediate = true)
                    delay(20)
                }
            }
            delay(200) // Let the upload's outcome land.
        } finally {
            scope.cancel()
        }
        syncer
    }

    @Test
    fun `an immediate request uploads well before the debounce and stamps the sync time`() = runBlocking {
        val leaderboard = FakeLeaderboardRepository(member)
        val syncer = syncerFor(leaderboard)
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            syncer.start(scope)
            // The debounce is 5 s; anything under that came through the immediate path. The
            // request repeats until the collector has subscribed, since requests are not replayed.
            withTimeout(2_000) {
                while (syncer.lastSyncedAt.value == null) {
                    syncer.requestSync(immediate = true)
                    delay(20)
                }
            }
            assertNotNull(syncer.lastSyncedAt.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a refused upload leaves the sync time alone`() {
        val leaderboard = FakeLeaderboardRepository(member).apply { syncResult = LeaderboardResult.Err(LeaderboardError.NOT_MEMBER) }
        val syncer = uploadOnce(leaderboard)
        assertNull(syncer.lastSyncedAt.value)
        assertEquals(0, retries.get())
    }

    @Test
    fun `an upload made offline is sent again once online`() {
        val leaderboard = FakeLeaderboardRepository(member).apply { syncResult = LeaderboardResult.Err(LeaderboardError.NETWORK) }
        val syncer = uploadOnce(leaderboard)
        assertNull(syncer.lastSyncedAt.value)
        assertTrue(retries.get() >= 1)
    }

    @Test
    fun `a landed upload needs no retry`() {
        uploadOnce(FakeLeaderboardRepository(member))
        assertEquals(0, retries.get())
    }
}
