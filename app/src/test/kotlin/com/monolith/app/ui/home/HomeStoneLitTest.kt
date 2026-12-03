package com.monolith.app.ui.home

import com.monolith.app.domain.model.BlockState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStoneLitTest {
    private val now = 1_700_000_000_000L

    @Test fun locked_in_lights_the_stone() =
        assertTrue(HomeUiState(blockState = BlockState(isActive = true), nowMillis = now).stoneLit)

    @Test fun off_leaves_the_stone_dark() =
        assertFalse(HomeUiState(blockState = BlockState(isActive = false), nowMillis = now).stoneLit)

    @Test fun a_running_emergency_bypass_turns_the_stone_off() {
        val s = HomeUiState(blockState = BlockState(isActive = true, bypassExpiresAtMillis = now + 60_000L), nowMillis = now)
        assertFalse(s.stoneLit)
    }

    @Test fun the_stone_comes_back_once_the_bypass_runs_out() {
        val s = HomeUiState(blockState = BlockState(isActive = true, bypassExpiresAtMillis = now - 1L), nowMillis = now)
        assertTrue(s.stoneLit)
    }

    @Test fun a_code_breaker_unlock_keeps_the_stone_lit() {
        val s = HomeUiState(
            blockState = BlockState(isActive = true),
            unlockedPackages = mapOf("com.example.app" to now + 60_000L),
            nowMillis = now,
        )
        assertTrue(s.stoneLit)
    }
}
