package com.monolith.app.widget

import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPaletteTest {
    @Test fun day_is_light_whatever_monolith_is_doing() {
        val off = widgetPalette(night = false, enforcing = false)
        val on = widgetPalette(night = false, enforcing = true)
        assertEquals(0xFFEFF0F3.toInt(), off.background)
        assertEquals(0xFF1B1D23.toInt(), off.text)
        assertEquals(0x8C1B1D23.toInt(), off.muted)
        assertEquals(off.background, on.background)
        assertEquals(off.text, on.text)
    }

    @Test fun night_is_midnight_whatever_monolith_is_doing() {
        val on = widgetPalette(night = true, enforcing = true)
        val off = widgetPalette(night = true, enforcing = false)
        assertEquals(0xFF0F1422.toInt(), on.background)
        assertEquals(0xFFF3EFE6.toInt(), on.text)
        assertEquals(on.background, off.background)
    }

    @Test fun only_the_mark_tells_whether_monolith_is_holding() {
        assertEquals(0xFF1B1D23.toInt(), widgetPalette(night = false, enforcing = true).accent)
        assertEquals(0xFFD8D7EE.toInt(), widgetPalette(night = true, enforcing = true).accent)
    }

    @Test fun an_idle_mark_is_solid_and_dim() {
        // An image tint with alpha mixes with the white mask instead of fading it, so a muted
        // tint came out near white. The idle mark is the muted ink already laid on the panel.
        listOf(true, false).forEach { night ->
            val idle = widgetPalette(night = night, enforcing = false)
            assertEquals(0xFF, idle.accent ushr 24)
            assertEquals(0xFF, idle.mutedSolid ushr 24)
            assertEquals(idle.mutedSolid, idle.accent)
        }
        // 55% cream over Midnight, channel by channel.
        assertEquals(0xFF8C8C8E.toInt(), widgetPalette(night = true).mutedSolid)
    }

    @Test fun bars_are_the_data_colour() {
        assertEquals(0xFF4058C8.toInt(), widgetPalette(night = false).bar)
        assertEquals(0xFF8FA2F0.toInt(), widgetPalette(night = true).bar)
    }

    @Test fun night_follows_the_system() {
        assertTrue(isNightMode(Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL))
        assertFalse(isNightMode(Configuration.UI_MODE_NIGHT_NO or Configuration.UI_MODE_TYPE_NORMAL))
        assertFalse(isNightMode(Configuration.UI_MODE_NIGHT_UNDEFINED))
    }
}
