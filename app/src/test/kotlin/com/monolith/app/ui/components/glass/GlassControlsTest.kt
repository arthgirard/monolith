package com.monolith.app.ui.components.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassControlsTest {
    @Test fun glass_button_dims_when_disabled() {
        assertEquals(1f, glassButtonContentAlpha(enabled = true), 0.001f)
        assertEquals(0.4f, glassButtonContentAlpha(enabled = false), 0.001f)
    }

    @Test fun plain_selected_fill_is_soft_and_firmer_at_night() {
        assertEquals(0.07f, plainSelectedAlpha(lockedIn = false), 0.001f)
        assertEquals(0.10f, plainSelectedAlpha(lockedIn = true), 0.001f)
    }
}
