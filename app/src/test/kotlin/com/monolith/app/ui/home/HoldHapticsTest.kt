package com.monolith.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldHapticsTest {
    @Test fun no_tick_at_the_start() {
        assertEquals(0, holdTicksPassed(0f, steps = 12))
    }

    @Test fun halfway_has_passed_half_the_ticks() {
        assertEquals(6, holdTicksPassed(0.5f, steps = 12))
    }

    @Test fun the_top_is_the_lock_not_a_tick() {
        assertEquals(11, holdTicksPassed(1f, steps = 12))
        assertEquals(11, holdTicksPassed(1.4f, steps = 12))
    }

    @Test fun ticks_grow_stronger_as_the_light_climbs() {
        val scales = (1..11).map { holdTickScale(it, steps = 12) }
        assertTrue(scales.zipWithNext().all { (a, b) -> b > a })
        assertTrue(scales.first() >= 0.1f && scales.last() <= 1f)
    }
}
