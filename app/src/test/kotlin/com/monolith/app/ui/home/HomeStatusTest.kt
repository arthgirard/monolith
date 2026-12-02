package com.monolith.app.ui.home

import com.monolith.app.domain.model.BlockState
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.StrictnessLevel
import com.monolith.app.domain.model.TagLinkMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {
    private val tag = NfcTagLink(uid = "04AABB", mode = TagLinkMode.FALLBACK_UID, linkedAtMillis = 0L)

    @Test fun no_tag_linked() =
        assertEquals(HomeStatus.NoTag, homeStatus(HomeUiState(loaded = true, linkedTag = null)))

    @Test fun off_with_tag_is_ready() =
        assertEquals(HomeStatus.Ready, homeStatus(HomeUiState(loaded = true, linkedTag = tag)))

    @Test fun locked_in_counts_time_away() {
        val s = HomeUiState(loaded = true, 
            linkedTag = tag, blockState = BlockState(isActive = true),
            sessionStartMillis = 1_000L, nowMillis = 4_361_000L,
        )
        assertEquals(HomeStatus.LockedIn(awayMillis = 4_360_000L, showEmergency = true), homeStatus(s))
    }

    @Test fun locked_in_without_a_tag_is_still_locked_in() {
        val s = HomeUiState(loaded = true, linkedTag = null, blockState = BlockState(isActive = true), sessionStartMillis = 0L, nowMillis = 5L)
        assertTrue(homeStatus(s) is HomeStatus.LockedIn)
    }

    @Test fun absolute_hides_emergency_link() {
        val s = HomeUiState(loaded = true, 
            linkedTag = tag, blockState = BlockState(isActive = true),
            sessionStartMillis = 0L, nowMillis = 10L, strictness = StrictnessLevel.ABSOLUTE,
        )
        assertEquals(false, (homeStatus(s) as HomeStatus.LockedIn).showEmergency)
    }

    @Test fun used_bypass_hides_emergency_link() {
        val s = HomeUiState(loaded = true, 
            linkedTag = tag, nowMillis = 10L, sessionStartMillis = 0L,
            blockState = BlockState(isActive = true, bypassExpiresAtMillis = 5L),
        )
        assertEquals(false, (homeStatus(s) as HomeStatus.LockedIn).showEmergency)
    }

    @Test fun paused_state_keeps_locked_palette_and_hides_emergency() {
        val s = HomeUiState(loaded = true, 
            linkedTag = tag, nowMillis = 10L, sessionStartMillis = 0L,
            blockState = BlockState(isActive = true, bypassExpiresAtMillis = 1_000_000L),
        )
        assertTrue(homeStatus(s) is HomeStatus.Paused)
    }

    @Test fun nothing_read_yet_is_loading_not_no_tag() {
        // The default state before the first emission must not claim "no tag" or replay the climb.
        assertEquals(HomeStatus.Loading, homeStatus(HomeUiState()))
    }
}
