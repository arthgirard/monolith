package com.monolith.app.ui.components.stone

import androidx.compose.ui.geometry.Size
import com.monolith.app.ui.theme.DayPalette
import com.monolith.app.ui.theme.MidnightPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class SceneDrawTest {
    @Test fun sky_is_day_at_zero() {
        val stops = skyStops(0f)
        assertEquals(DayPalette.skyTop, stops.first().second)
        assertEquals(DayPalette.horizon, stops.last().second)
        assertEquals(0.6f, stops[1].first, 0.0001f)
        assertEquals(0.9f, stops[2].first, 0.0001f)
    }

    @Test fun sky_is_midnight_at_one() {
        val stops = skyStops(1f)
        assertEquals(MidnightPalette.skyTop, stops.first().second)
        assertEquals(MidnightPalette.horizon, stops.last().second)
        assertEquals(0.55f, stops[1].first, 0.0001f)
        assertEquals(0.85f, stops[2].first, 0.0001f)
    }

    @Test fun ground_lerps() {
        assertEquals(DayPalette.ground, groundColor(0f))
        assertEquals(MidnightPalette.ground, groundColor(1f))
    }

    @Test fun slab_rect_keeps_stone_proportions() {
        val slab = stoneSlabRect(Size(300f, 450f), topInset = 0f)
        assertEquals(36f / 98f, slab.width / slab.height, 0.01f)
        assertEquals(450f * 112f / 150f, slab.bottom, 0.01f)
        assertEquals(150f, slab.center.x, 0.01f)
    }

    @Test fun slab_rect_sits_below_inset() {
        val slab = stoneSlabRect(Size(300f, 450f), topInset = 30f)
        val scale = 420f / 150f
        assertEquals(30f + 14f * scale, slab.top, 0.01f)
        assertEquals(30f + 112f * scale, slab.bottom, 0.01f)
    }
}
