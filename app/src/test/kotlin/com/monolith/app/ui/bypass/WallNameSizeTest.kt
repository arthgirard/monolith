package com.monolith.app.ui.bypass

import org.junit.Assert.assertEquals
import org.junit.Test

class WallNameSizeTest {
    @Test fun a_name_that_fits_keeps_its_size() {
        assertEquals(36f, nextWallNameSize(36f, overflowed = false), 0.001f)
    }

    @Test fun a_long_name_steps_down() {
        assertEquals(34f, nextWallNameSize(36f, overflowed = true), 0.001f)
    }

    @Test fun it_never_goes_below_the_floor() {
        assertEquals(28f, nextWallNameSize(28f, overflowed = true), 0.001f)
        assertEquals(28f, nextWallNameSize(29f, overflowed = true), 0.001f)
    }
}
