package com.monolith.app.ui.computers

import com.monolith.app.domain.model.Computer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputersViewModelTest {

    private val now = 10_000_000L
    private fun computer(
        lastSeenAt: Long = now - 30_000,
        asleepAt: Long? = null,
        removedAt: Long? = null,
        forced: Boolean = false,
        quiet: Boolean = false,
    ) = Computer("c1", "Chrome on Linux", lastSeenAt, asleepAt, removedAt, forced, quiet)

    @Test
    fun `checked in lately while locked in is locked in with you`() {
        assertEquals(ComputerStatus.LOCKED_IN_WITH_YOU, statusFor(computer(), lockedIn = true, now = now))
    }

    @Test
    fun `free is ready`() {
        assertEquals(ComputerStatus.READY, statusFor(computer(lastSeenAt = now - 3_600_000), lockedIn = false, now = now))
    }

    @Test
    fun `removed wins over everything`() {
        assertEquals(ComputerStatus.REMOVED, statusFor(computer(removedAt = now - 1, quiet = true), lockedIn = true, now = now))
        assertEquals(ComputerStatus.REMOVED, statusFor(computer(removedAt = now - 1), lockedIn = false, now = now))
    }

    @Test
    fun `quiet only when the server says so`() {
        val silent = now - 20 * 60_000
        assertEquals(ComputerStatus.QUIET, statusFor(computer(lastSeenAt = silent, quiet = true), lockedIn = true, now = now))
        assertEquals(ComputerStatus.LAST_SEEN, statusFor(computer(lastSeenAt = silent, quiet = false), lockedIn = true, now = now))
    }

    @Test
    fun `a goodbye after the last check-in is asleep`() {
        val seen = now - 20 * 60_000
        assertEquals(ComputerStatus.ASLEEP, statusFor(computer(lastSeenAt = seen, asleepAt = seen + 1_000), lockedIn = true, now = now))
        // A goodbye from before the last check-in is old news.
        assertEquals(ComputerStatus.LAST_SEEN, statusFor(computer(lastSeenAt = seen, asleepAt = seen - 1_000), lockedIn = true, now = now))
    }

    @Test
    fun `a forced computer gone silent is last seen`() {
        assertEquals(
            ComputerStatus.LAST_SEEN,
            statusFor(computer(lastSeenAt = now - 3 * 3_600_000, forced = true), lockedIn = true, now = now),
        )
    }

    @Test
    fun `unlinking waits until you unlock`() {
        val locked = computersUiState(listOf(computer()), listOf("x.com"), lockedIn = true, now = now)
        val free = computersUiState(listOf(computer()), emptyList(), lockedIn = false, now = now)

        assertFalse(locked.canUnlink)
        assertTrue(free.canUnlink)
        assertEquals(listOf(ComputerRow("c1", "Chrome on Linux", ComputerStatus.LOCKED_IN_WITH_YOU, forced = false, lastSeenAt = now - 30_000)), locked.computers)
        assertEquals(listOf("x.com"), locked.extraSites)
    }

    @Test
    fun `the browser comes off the computer's name`() {
        assertEquals("Chrome", browserOf("Chrome on Linux"))
        assertEquals("Firefox", browserOf("Firefox on Mac"))
        assertEquals("Odd", browserOf("Odd"))
    }
}
