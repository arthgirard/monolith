package com.monolith.app.ui.home

import com.monolith.app.domain.model.BlockState
import com.monolith.app.domain.model.StrictnessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {

    @Test fun no_tag_linked() =
        assertEquals(HomeStatus.NoTag, homeStatus(HomeUiState(loaded = true, hasTag = false)))

    @Test fun off_with_tag_is_ready() =
        assertEquals(HomeStatus.Ready(released = false), homeStatus(HomeUiState(loaded = true, hasTag = true)))

    @Test fun off_after_a_release_says_released() =
        assertEquals(HomeStatus.Ready(released = true), homeStatus(HomeUiState(loaded = true, hasTag = true, released = true)))

    @Test fun locked_in_counts_time_away() {
        val s = HomeUiState(loaded = true, 
            hasTag = true, blockState = BlockState(isActive = true),
            sessionStartMillis = 1_000L, nowMillis = 4_361_000L,
        )
        assertEquals(HomeStatus.LockedIn(awayMillis = 4_360_000L), homeStatus(s))
    }

    @Test fun locked_in_without_a_tag_is_still_locked_in() {
        val s = HomeUiState(loaded = true, hasTag = false, blockState = BlockState(isActive = true), sessionStartMillis = 0L, nowMillis = 5L)
        assertTrue(homeStatus(s) is HomeStatus.LockedIn)
    }

    @Test fun locked_in_on_every_mode_bypass_spent_or_not() {
        for (level in StrictnessLevel.entries) for (bypass in listOf(null, 5L)) {
            val s = HomeUiState(loaded = true,
                hasTag = true, nowMillis = 10L, sessionStartMillis = 0L, strictness = level,
                blockState = BlockState(isActive = true, bypassExpiresAtMillis = bypass),
            )
            assertEquals(HomeStatus.LockedIn(awayMillis = 10L), homeStatus(s))
        }
    }

    @Test fun paused_state_keeps_locked_palette_and_hides_emergency() {
        val s = HomeUiState(loaded = true, 
            hasTag = true, nowMillis = 10L, sessionStartMillis = 0L,
            blockState = BlockState(isActive = true, bypassExpiresAtMillis = 1_000_000L),
        )
        assertTrue(homeStatus(s) is HomeStatus.Paused)
    }

    @Test fun nothing_read_yet_is_loading_not_no_tag() {
        // The default state before the first emission must not claim "no tag" or replay the climb.
        assertEquals(HomeStatus.Loading, homeStatus(HomeUiState()))
    }
}
