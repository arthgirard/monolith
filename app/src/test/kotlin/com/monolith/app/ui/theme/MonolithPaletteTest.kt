package com.monolith.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class MonolithPaletteTest {
    @Test fun midnight_values_match_spec() {
        assertEquals(Color(0xFF0A0E1A), MidnightPalette.skyTop)
        assertEquals(Color(0xFF0F1422), MidnightPalette.ground)
        assertEquals(Color(0xFF111626), MidnightPalette.slab)
        assertEquals(Color(0xFF05070D), MidnightPalette.groove)
        assertEquals(Color(0xFFD8D7EE), MidnightPalette.light)
        assertEquals(Color(0xFFFFFFFF), MidnightPalette.core)
        assertEquals(Color(0xFFF3EFE6), MidnightPalette.text)
        assertEquals(Color(0xFF0C111D), MidnightPalette.tabBar)
    }

    @Test fun off_values_match_spec() {
        assertEquals(Color(0xFFEFF0F3), OffPalette.background)
        assertEquals(Color(0xFF1B1D23), OffPalette.text)
        assertEquals(Color(0xFF26282F), OffPalette.slab)
        assertEquals(Color(0xFF686B75), OffPalette.lip)
        assertEquals(Color(0xFF0E0F13), OffPalette.groove)
        assertEquals(Color(0xFF1C1E24), OffPalette.floor)
    }

    @Test fun scheme_follows_lock_state() {
        assertEquals(OffPalette.background, monolithColorScheme(lockedIn = false).background)
        assertEquals(MidnightPalette.ground, monolithColorScheme(lockedIn = true).background)
        assertEquals(MidnightPalette.light, monolithColorScheme(lockedIn = true).secondary)
        assertEquals(OffPalette.text, monolithColorScheme(lockedIn = false).secondary)
    }

    @Test fun data_colour_per_palette() {
        assertEquals(Color(0xFF4058C8), monolithColorScheme(lockedIn = false).tertiary)
        assertEquals(Color(0xFF8FA2F0), monolithColorScheme(lockedIn = true).tertiary)
    }
}
