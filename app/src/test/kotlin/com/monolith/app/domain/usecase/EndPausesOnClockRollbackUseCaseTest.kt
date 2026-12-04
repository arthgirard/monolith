package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.AppUnlock
import com.monolith.app.domain.model.BlockState
import com.monolith.app.domain.usecase.EndPausesOnClockRollbackUseCase.Companion.rolledBack
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndPausesOnClockRollbackUseCaseTest {

    private val now = 1_700_000_000_000L
    private val app = "com.example.blocked"
    private val day = 24 * 60 * 60 * 1000L
    private val locked = BlockState(isActive = true)

    @Test
    fun `a clock turned back past the tolerance ends pauses`() {
        val state = locked.copy(bypassExpiresAtMillis = now + 60_000L)

        assertTrue(rolledBack(shiftMillis = -2 * 60_000L, state, emptyMap(), now))
    }

    @Test
    fun `a small network time correction is left alone`() {
        val state = locked.copy(bypassExpiresAtMillis = now + 60_000L)

        assertFalse(rolledBack(shiftMillis = -5_000L, state, emptyMap(), now))
    }

    @Test
    fun `a clock set forward is left alone`() {
        val state = locked.copy(bypassExpiresAtMillis = now + 60_000L)

        assertFalse(rolledBack(shiftMillis = day, state, emptyMap(), now))
    }

    @Test
    fun `without a measured jump a bypass longer than any bypass gives it away`() {
        val state = locked.copy(bypassExpiresAtMillis = now + day)

        assertTrue(rolledBack(shiftMillis = null, state, emptyMap(), now))
    }

    @Test
    fun `without a measured jump an unlock longer than any unlock gives it away`() {
        assertTrue(rolledBack(shiftMillis = null, locked, mapOf(app to now + day), now))
    }

    @Test
    fun `without a measured jump ordinary pauses are left alone`() {
        val state = locked.copy(bypassExpiresAtMillis = now + BlockState.BYPASS_DURATION_MILLIS)

        assertFalse(rolledBack(shiftMillis = null, state, mapOf(app to now + AppUnlock.DURATION_MILLIS), now))
    }

    @Test
    fun `with Monolith off nothing is ended`() {
        assertFalse(rolledBack(shiftMillis = -day, BlockState(isActive = false), emptyMap(), now))
    }

    @Test
    fun `a stretched bypass ends now`() = runBlocking {
        val appUnlocks = FakeAppUnlockRepository()
        val blockRepository = FakeBlockRepository(initiallyActive = true, appUnlocks = appUnlocks)
        val endPauses = EndPausesOnClockRollbackUseCase(blockRepository, appUnlocks, ResumeBlockingUseCase(blockRepository, appUnlocks))
        blockRepository.startBypass(day)

        assertTrue(endPauses(shiftMillis = null))

        assertFalse(blockRepository.observeBlockState().first().isBypassActive(System.currentTimeMillis()))
    }
}
