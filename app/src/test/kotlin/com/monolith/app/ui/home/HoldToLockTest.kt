package com.monolith.app.ui.home

import com.monolith.app.ui.components.stone.holdDrainAt
import com.monolith.app.ui.components.stone.holdLightAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldToLockTest {
    private fun run(vararg events: HoldEvent): Pair<HoldState, List<Boolean>> {
        var state: HoldState = HoldState.Idle
        val requests = mutableListOf<Boolean>()
        for (e in events) {
            val (next, activate) = holdReduce(state, e)
            state = next
            requests += activate
        }
        return state to requests
    }

    @Test fun press_then_release_early_drains() {
        val (state, requests) = run(HoldEvent.Press(0), HoldEvent.Release(600))
        assertTrue(state is HoldState.Draining)
        assertFalse(requests.any { it })
        assertEquals(holdLightAt(600).climb, holdFrame(state, 600).climb, 0.0001f)
    }

    @Test fun release_at_1199_never_locks() {
        val (state, requests) = run(HoldEvent.Press(0), HoldEvent.Tick(1100), HoldEvent.Release(1199))
        assertTrue(state is HoldState.Draining)
        assertFalse(requests.any { it })
    }

    @Test fun tick_at_1200_requests_activation_once() {
        val (state, requests) = run(
            HoldEvent.Press(0),
            HoldEvent.Tick(1200),
            HoldEvent.Tick(1300),
            HoldEvent.Release(1400),
        )
        assertTrue(state is HoldState.Locking)
        assertEquals(listOf(false, true, false, false), requests)
    }

    @Test fun release_at_1200_requests_activation() {
        val (state, requests) = run(HoldEvent.Press(0), HoldEvent.Release(1200))
        assertTrue(state is HoldState.Locking)
        assertEquals(listOf(false, true), requests)
    }

    @Test fun failed_activation_drains_from_full() {
        val (state, _) = run(HoldEvent.Press(0), HoldEvent.Tick(1200), HoldEvent.Activated(false, 1500))
        assertEquals(HoldState.Draining(fromClimb = 1f, startedAt = 1500), state)
    }

    @Test fun successful_activation_returns_to_idle() {
        val (state, _) = run(HoldEvent.Press(0), HoldEvent.Tick(1200), HoldEvent.Activated(true, 1500))
        assertEquals(HoldState.Idle, state)
    }

    @Test fun draining_ends_idle() {
        val (state, _) = run(HoldEvent.Press(0), HoldEvent.Release(600), HoldEvent.Tick(10_000))
        assertEquals(HoldState.Idle, state)
    }

    @Test fun press_while_draining_resumes_from_current_light() {
        val (state, _) = run(HoldEvent.Press(0), HoldEvent.Release(600), HoldEvent.Press(650))
        assertTrue(state is HoldState.Holding)
        val before = holdDrainAt(holdLightAt(600).climb, 50).climb
        assertEquals(before, holdFrame(state, 650).climb, 0.01f)
    }

    @Test fun light_bounds() {
        assertEquals(0f, holdLightAt(0).climb, 0.0001f)
        assertEquals(1f, holdLightAt(1200).climb, 0.0001f)
        assertEquals(0f, holdLightAt(600).core, 0.0001f)
        assertEquals(0f, holdDrainAt(0.5f, 10_000).climb, 0.0001f)
        assertEquals(0.5f, holdDrainAt(0.5f, 0).climb, 0.0001f)
    }

    @Test fun a_hold_keeps_the_pages_still_only_once_well_under_way() {
        val held = HoldState.Holding(startedAt = 1_000L)
        assertFalse(holdSteady(held, 1_299L))
        assertTrue(holdSteady(held, 1_300L))
        assertTrue(holdSteady(HoldState.Locking(1_000L), 1_000L))
        assertFalse(holdSteady(HoldState.Draining(0.5f, 1_000L), 9_000L))
        assertFalse(holdSteady(HoldState.Idle, 9_000L))
    }
}
