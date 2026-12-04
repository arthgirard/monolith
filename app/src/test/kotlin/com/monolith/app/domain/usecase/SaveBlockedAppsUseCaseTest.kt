package com.monolith.app.domain.usecase

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveBlockedAppsUseCaseTest {

    private val apps = FakeAppRepository(blocked = setOf("a", "b"))

    private fun saveWith(active: Boolean) = SaveBlockedAppsUseCase(apps, FakeBlockRepository(initiallyActive = active))

    @Test
    fun `any change goes through while monolith is off`() = runBlocking {
        assertTrue(saveWith(active = false)(setOf("c")).isSuccess)

        assertEquals(setOf("c"), apps.blocked.value)
    }

    @Test
    fun `adding an app goes through while active`() = runBlocking {
        assertTrue(saveWith(active = true)(setOf("a", "b", "c")).isSuccess)

        assertEquals(setOf("a", "b", "c"), apps.blocked.value)
    }

    @Test
    fun `dropping an app is refused while active and keeps the list`() = runBlocking {
        assertTrue(saveWith(active = true)(setOf("a")).isFailure)

        assertEquals(setOf("a", "b"), apps.blocked.value)
    }

    @Test
    fun `swapping one app for another is refused while active`() = runBlocking {
        assertTrue(saveWith(active = true)(setOf("a", "c")).isFailure)

        assertEquals(setOf("a", "b"), apps.blocked.value)
    }
}
