package com.monolith.app.ui.components

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class MonolithMarkTest {
    /** M0 0 H34 V46 H26 V16 H21 V46 H13 V16 H8 V46 H0 Z */
    private val spec = listOf(
        0f to 0f, 34f to 0f, 34f to 46f, 26f to 46f, 26f to 16f, 21f to 16f,
        21f to 46f, 13f to 46f, 13f to 16f, 8f to 16f, 8f to 46f, 0f to 46f,
    ).map { (x, y) -> Offset(x, y) }

    @Test fun cut_is_a_slab_with_two_grooves_from_its_foot() {
        assertEquals(spec, cutOutline(46f))
    }

    @Test fun cut_scales_with_its_height() {
        assertEquals(spec.map { it * 0.5f }, cutOutline(23f))
    }
}
