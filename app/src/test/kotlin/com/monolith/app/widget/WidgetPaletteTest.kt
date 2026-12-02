package com.monolith.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetPaletteTest {
    @Test fun off_is_light() {
        val p = widgetPalette(lockedIn = false, enforcing = false)
        assertEquals(0xC7FFFFFF.toInt(), p.background)
        assertEquals(0xA6FFFFFF.toInt(), p.border)
        assertEquals(0xFF1B1D23.toInt(), p.text)
        assertEquals(0x8C1B1D23.toInt(), p.muted)
    }

    @Test fun on_is_midnight_with_pearl() {
        val p = widgetPalette(lockedIn = true, enforcing = true)
        assertEquals(0xD1181E30.toInt(), p.background)
        assertEquals(0x24D8D7EE, p.border)
        assertEquals(0xFFD8D7EE.toInt(), p.accent)
        assertEquals(0xFFF3EFE6.toInt(), p.text)
    }

    @Test fun bars_are_the_data_colour() {
        assertEquals(0xFF4058C8.toInt(), widgetPalette(lockedIn = false).bar)
        assertEquals(0xFF8FA2F0.toInt(), widgetPalette(lockedIn = true).bar)
    }

    @Test fun paused_keeps_midnight_and_dims_the_mark() {
        val p = widgetPalette(lockedIn = true, enforcing = false)
        assertEquals(0xD1181E30.toInt(), p.background)
        assertEquals(p.muted, p.accent)
    }
}
