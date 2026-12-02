package com.monolith.app.ui.home

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSlabTest {
    @Test fun stone_stands_on_the_foot_of_its_room() {
        val slab = homeSlab(Rect(0f, 100f, 400f, 600f), Size(400f, 900f), topGap = 8f)
        assertEquals(108f, slab.top, 0.01f)
        assertEquals(600f, slab.bottom, 0.01f)
        assertEquals(200f, slab.center.x, 0.01f)
    }
}
