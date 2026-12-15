package com.monolith.app.domain.usecase

import com.monolith.app.data.leaderboard.DesktopRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildDesktopRequestUseCaseTest {

    @Test
    fun `locked in sends how long ago it started and when the bypass ends, relative to now`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true).apply { setActiveSessionStart(1_000) }
        blocks.startBypass(60_000)
        val expiresAt = blocks.observeBlockState().first().bypassExpiresAtMillis!!
        val apps = FakeAppRepository(blocked = setOf("com.reddit.frontpage", "com.instagram.android"))

        val request = BuildDesktopRequestUseCase(blocks, apps)(now = expiresAt - 45_000)

        assertEquals(
            DesktopRequest(
                active = true,
                sessionAgeMs = expiresAt - 45_000 - 1_000,
                bypassEndsInMs = 45_000,
                apps = listOf("com.instagram.android", "com.reddit.frontpage"),
            ),
            request,
        )
    }

    @Test
    fun `a bypass that already ran out is not sent`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true).apply { setActiveSessionStart(1_000) }
        blocks.startBypass(60_000)
        val expiresAt = blocks.observeBlockState().first().bypassExpiresAtMillis!!

        val request = BuildDesktopRequestUseCase(blocks, FakeAppRepository())(now = expiresAt + 1)

        assertEquals(null, request.bypassEndsInMs)
    }

    @Test
    fun `off sends no session, still the apps`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = false).apply { setActiveSessionStart(1_000) }

        val request = BuildDesktopRequestUseCase(blocks, FakeAppRepository(blocked = setOf("com.discord")))(now = 5_000)

        assertEquals(DesktopRequest(active = false, sessionAgeMs = null, bypassEndsInMs = null, apps = listOf("com.discord")), request)
    }

    @Test
    fun `a session start still ahead goes out as a negative age`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = true).apply { setActiveSessionStart(10_000) }

        val request = BuildDesktopRequestUseCase(blocks, FakeAppRepository(blocked = emptySet()))(now = 4_000)

        assertEquals(-6_000L, request.sessionAgeMs)
    }
}
