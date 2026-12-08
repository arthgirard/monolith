package com.monolith.app.ui.computers

import org.junit.Assert.assertEquals
import org.junit.Test

class LeaveOnceTest {

    @Test
    fun `the unlink finishing and the row disappearing go back only once`() {
        var backs = 0
        val leave = LeaveOnce { backs++ }

        leave() // the row vanished after the refresh
        leave() // the unlink call returned

        assertEquals(1, backs)
    }
}
