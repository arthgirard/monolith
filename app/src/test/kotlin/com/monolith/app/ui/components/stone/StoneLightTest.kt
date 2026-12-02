package com.monolith.app.ui.components.stone

import org.junit.Assert.assertEquals
import org.junit.Test

class StoneLightTest {
    @Test fun climb_then_core() {
        assertEquals(StoneLightFrame.Dark, stoneLightAt(0, lighting = true))
        assertEquals(0.5f, stoneLightAt(1250, lighting = true).climb, 0.02f)
        assertEquals(0f, stoneLightAt(2400, lighting = true).core, 0.001f)
        assertEquals(StoneLightFrame.Lit, stoneLightAt(2900, lighting = true))
    }

    @Test fun drain_runs_from_lit_to_dark() {
        assertEquals(StoneLightFrame.Lit, stoneLightAt(0, lighting = false))
        assertEquals(0f, stoneLightAt(200, lighting = false).core, 0.001f) // core goes out first
        assertEquals(StoneLightFrame.Dark, stoneLightAt(900, lighting = false))
    }
}
