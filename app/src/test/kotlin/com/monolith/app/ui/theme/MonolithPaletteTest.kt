package com.monolith.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import com.monolith.app.ui.components.stone.groundColor
import com.monolith.app.ui.components.stone.skyStops
import org.junit.Test

class MonolithPaletteTest {
    @Test fun midnight_values_match_spec() {
        assertEquals(Color(0xFF0A0E1A), MidnightPalette.skyTop)
        assertEquals(Color(0xFF0F1422), MidnightPalette.ground)
        assertEquals(Color(0xFF111626), MidnightPalette.slab)
        assertEquals(Color(0xFF05070D), MidnightPalette.groove)
        assertEquals(Color(0xFFD8D7EE), MidnightPalette.light)
        assertEquals(Color(0xFFFFFFFF), MidnightPalette.core)
        assertEquals(Color(0xFFECECF5), MidnightPalette.text)
        assertEquals(Color(0xFFACADBA), monolithColorScheme(lockedIn = true).onSurfaceVariant)
        assertEquals(Color(0xFF0C111D), MidnightPalette.tabBar)
    }

    @Test fun off_values_match_spec() {
        assertEquals(Color(0xFFE9EAEE), OffPalette.background)
        assertEquals(Color(0xFF1B1D23), OffPalette.text)
        assertEquals(Color(0xFF26282F), OffPalette.slab)
        assertEquals(Color(0xFF686B75), OffPalette.lip)
        assertEquals(Color(0xFF0E0F13), OffPalette.groove)
        assertEquals(Color(0xFF1C1E24), OffPalette.floor)
    }

    @Test fun scheme_follows_lock_state() {
        assertEquals(DayPalette.ground, monolithColorScheme(lockedIn = false).background)
        assertEquals(MidnightPalette.ground, monolithColorScheme(lockedIn = true).background)
        assertEquals(MidnightPalette.light, monolithColorScheme(lockedIn = true).secondary)
        assertEquals(OffPalette.text, monolithColorScheme(lockedIn = false).secondary)
    }

    @Test fun data_colour_per_palette() {
        assertEquals(Color(0xFF4058C8), monolithColorScheme(lockedIn = false).tertiary)
        assertEquals(Color(0xFF8FA2F0), monolithColorScheme(lockedIn = true).tertiary)
    }

    @Test fun day_values_match_spec() {
        assertEquals(Color(0xFFF7F7FA), DayPalette.skyTop)
        assertEquals(Color(0xFFEEEFF4), DayPalette.skyMid)
        assertEquals(Color(0xFFE1E2EA), DayPalette.skyLow)
        assertEquals(Color(0xFFD2D4E0), DayPalette.horizon)
        assertEquals(Color(0xFFE9EAEE), DayPalette.ground)
    }

    @Test fun glass_values_match_spec() {
        assertEquals(0.42f, GlassPalette.offTintAlpha)
        assertEquals(0.80f, GlassPalette.offFallbackAlpha)
        assertEquals(0.42f, GlassPalette.nightTintAlpha)
        assertEquals(0.85f, GlassPalette.nightFallbackAlpha)
        assertEquals(Color(0xFF181E30), GlassPalette.nightTint)
        assertEquals(Color.White.copy(alpha = 0.65f), GlassPalette.offBorder)
        assertEquals(Color(0xFFD8D7EE).copy(alpha = 0.14f), GlassPalette.nightBorder)
    }

    @Test
    fun window_bars_follow_the_scene() {
        assertEquals(DayPalette.skyTop to DayPalette.ground, windowBarColors(lockedIn = false))
        assertEquals(MidnightPalette.skyTop to MidnightPalette.ground, windowBarColors(lockedIn = true))
        val (status, navigation) = windowBarColors(night = 0.5f)
        assertEquals(skyStops(0.5f).first().second, status)
        assertEquals(groundColor(0.5f), navigation)
    }
}
