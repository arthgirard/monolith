package com.monolith.app.ui.components

import androidx.compose.ui.geometry.Size
import com.monolith.app.ui.components.stone.StoneGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

class FlashSlabTest {
    @Test fun horizon_sits_at_the_fraction_and_the_stone_fills_the_sky_above() {
        val slab = flashSlab(Size(400f, 1000f), topInset = 50f, horizonFraction = 0.6f)
        assertEquals(50f, slab.top, 0.01f)
        assertEquals(600f, slab.bottom, 0.01f)
        assertEquals(200f, slab.center.x, 0.01f)
        val ratio = (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
        assertEquals(550f * ratio, slab.width, 0.01f)
    }
}
