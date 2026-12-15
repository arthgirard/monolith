package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.repository.RescueCheck
import com.monolith.app.domain.repository.RescueRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Answers [next] to every check, recording a release the way the real store does. */
class FakeRescueRepository(var next: RescueCheck = RescueCheck.None, code: String? = "K7QX29MD") : RescueRepository {
    override val code = MutableStateFlow(code)
    override val checkedAt = MutableStateFlow<Long?>(null)
    override val releasedAt = MutableStateFlow<Long?>(null)
    var clearReleasedCount = 0
        private set

    override suspend fun start(): LeaderboardResult<String> = LeaderboardResult.Ok(code.value ?: "K7QX29MD")

    override suspend fun check(now: Long): RescueCheck {
        if (next == RescueCheck.Released) {
            code.value = null
            releasedAt.value = now
        }
        return next
    }

    override suspend fun clearReleased() {
        clearReleasedCount++
        releasedAt.value = null
    }

    override suspend fun close() {
        code.value = null
        checkedAt.value = null
    }
}

class CheckRescueUseCaseTest {

    private val unlocks = FakeAppUnlockRepository()

    private fun useCase(blocks: FakeBlockRepository, rescues: FakeRescueRepository) =
        CheckRescueUseCase(rescues, blocks, EndLockUseCase(blocks, unlocks, rescues))

    @Test
    fun `release while locked ends the lock`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true)
        val rescues = FakeRescueRepository(RescueCheck.Released)

        assertEquals(RescueCheck.Released, useCase(blocks, rescues)(now = 7_000))

        assertFalse(blocks.observeBlockState().first().isActive)
        assertEquals(1, blocks.clearBypassCount)
        assertEquals(1, unlocks.clearUnlocksCount)
        assertEquals(7_000L, rescues.releasedAt.value)
    }

    @Test
    fun `release during a bypass and an app unlock still ends everything`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true)
        blocks.startBypass(15 * 60_000)
        unlocks.grantUnlock("com.instagram.android", 5 * 60_000)

        useCase(blocks, FakeRescueRepository(RescueCheck.Released))(now = 1)

        val state = blocks.observeBlockState().first()
        assertFalse(state.isActive)
        assertNull(state.bypassExpiresAtMillis)
        assertTrue(unlocks.observeUnlockedPackages().first().isEmpty())
    }

    @Test
    fun `release after a tag already unlocked leaves Monolith off and Home quiet`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = false)
        val rescues = FakeRescueRepository(RescueCheck.Released)

        useCase(blocks, rescues)(now = 1)

        assertFalse(blocks.observeBlockState().first().isActive)
        assertEquals(0, blocks.sessionStartCount)
        assertEquals(1, rescues.clearReleasedCount)
        assertNull(rescues.releasedAt.value)
    }

    @Test
    fun `waiting changes nothing`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true)

        assertEquals(RescueCheck.Waiting, useCase(blocks, FakeRescueRepository(RescueCheck.Waiting))(now = 1))

        assertTrue(blocks.observeBlockState().first().isActive)
        assertEquals(0, blocks.clearBypassCount)
        assertEquals(0, unlocks.clearUnlocksCount)
    }
}
