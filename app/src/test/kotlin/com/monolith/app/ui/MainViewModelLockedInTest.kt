package com.monolith.app.ui

import com.monolith.app.domain.model.BlockState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class MainViewModelLockedInTest {
    @Test fun follows_isActive_and_ignores_bypass() = runBlocking {
        val states = flowOf(
            BlockState(isActive = false),
            BlockState(isActive = true),
            BlockState(isActive = true, bypassExpiresAtMillis = Long.MAX_VALUE),
            BlockState(isActive = false),
        )
        assertEquals(listOf(false, true, false), lockedInFlow(states).toList())
    }
}
