package com.monolith.app.ui.home

import com.monolith.app.data.computers.seenKeys
import com.monolith.app.domain.model.Computer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputerDotTest {

    private fun computer(id: String = "c1", lastSeenAt: Long = 100, quiet: Boolean = false, removedAt: Long? = null, forced: Boolean = false) =
        Computer(id, "Chrome on Linux", lastSeenAt, null, removedAt, forced, quiet)

    @Test
    fun `no button without a computer`() {
        assertFalse(showComputerButton(emptyList()))
        assertTrue(showComputerButton(listOf(computer())))
    }

    @Test
    fun `no dot while free`() {
        assertFalse(dotFor(lockedIn = false, computers = listOf(computer(quiet = true)), seen = emptySet()))
    }

    @Test
    fun `a quiet computer not yet seen dots while locked in`() {
        assertTrue(dotFor(lockedIn = true, computers = listOf(computer(quiet = true)), seen = emptySet()))
        assertFalse(dotFor(lockedIn = true, computers = listOf(computer(quiet = false)), seen = emptySet()))
    }

    @Test
    fun `opening the sheet clears the dot`() {
        val computers = listOf(computer(quiet = true), computer(id = "c2"))

        val seen = seenKeys(computers)

        assertFalse(dotFor(lockedIn = true, computers = computers, seen = seen))
    }

    @Test
    fun `a new silence brings the dot back`() {
        val seen = seenKeys(listOf(computer(lastSeenAt = 100, quiet = true)))

        assertTrue(dotFor(lockedIn = true, computers = listOf(computer(lastSeenAt = 900, quiet = true)), seen = seen))
    }

    @Test
    fun `a removed computer dots even when it was installed for good`() {
        assertTrue(dotFor(lockedIn = true, computers = listOf(computer(removedAt = 50, forced = true)), seen = emptySet()))
    }
}
