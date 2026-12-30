package com.monolith.app.ui.components.stone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoneGeometryTest {
    @Test fun spiral_maps_glyph_space_into_slab() {
        assertEquals(StonePoint(36f, 134f), StoneGeometry.spiral.first())
        assertEquals(StonePoint(50f, 40.9f), StoneGeometry.spiral.last())
        assertEquals(10, StoneGeometry.spiral.size)
    }

    @Test fun spiral_length_is_sum_of_segments() {
        // glyph-space length 160+40+160+30+150+20+140+10+123 = 833, scaled by 0.7
        assertEquals(583.1f, StoneGeometry.spiralLength, 0.01f)
    }

    @Test fun progress_zero_is_start_only() {
        assertEquals(listOf(StoneGeometry.spiral.first()), StoneGeometry.spiralUpTo(0f))
    }

    @Test fun progress_one_is_whole_spiral() {
        assertEquals(StoneGeometry.spiral, StoneGeometry.spiralUpTo(1f))
    }

    @Test fun progress_cuts_inside_a_segment() {
        val pts = StoneGeometry.spiralUpTo(56f / 583.1f) // 56 view units up the first leg
        assertEquals(2, pts.size)
        assertEquals(StonePoint(36f, 78f), pts.last())
    }

    @Test fun progress_is_clamped() {
        assertEquals(StoneGeometry.spiralUpTo(1f), StoneGeometry.spiralUpTo(1.4f))
        assertEquals(StoneGeometry.spiralUpTo(0f), StoneGeometry.spiralUpTo(-0.2f))
    }

    @Test fun core_breath_stays_between_half_and_full() {
        (0..100).map { it / 100f }.forEach { p ->
            val v = coreBreath(p)
            assertTrue("phase $p gave $v", v in 0.5f..1f)
        }
        assertEquals(1f, coreBreath(0f), 0.001f)
        assertEquals(0.5f, coreBreath(0.5f), 0.001f)
    }

    @Test fun rim_over_the_glyph_is_close_to_the_rim_at_its_sides() {
        val glyph = StoneGeometry.spiral
        val side = glyph.minOf { it.x } - StoneGeometry.glyphStroke / 2f - StoneGeometry.slabLeft
        val top = glyph.minOf { it.y } - StoneGeometry.glyphStroke / 2f - StoneGeometry.slabTop
        assertEquals(18f, StoneGeometry.slabTop, 0f)
        assertEquals(side, top, 0.1f)
    }

    @Test fun bloom_fades_out_from_the_light_without_a_visible_step() {
        val bloom = StoneGeometry.bloom
        assertTrue(bloom.zipWithNext().all { (a, b) -> a.width > b.width })
        assertTrue(bloom.all { it.width > StoneGeometry.lightStroke })
        assertTrue(bloom.all { it.alpha in 0f..0.04f })
        // Stacked, the strokes reach their full strength at the light's edge.
        val atEdge = 1f - bloom.fold(1f) { through, stroke -> through * (1f - stroke.alpha) }
        assertTrue("$atEdge", atEdge in 0.15f..0.25f)
    }
}
