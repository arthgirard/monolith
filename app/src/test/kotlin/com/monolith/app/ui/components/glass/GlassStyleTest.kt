package com.monolith.app.ui.components.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassStyleTest {
    @Test fun fallback_is_opaque_enough() {
        val off = glassStyle(lockedIn = false, blur = false)
        assertEquals(0.80f, off.tint.alpha, 0.001f)
        assertEquals(0.dp, off.blurRadius)
        assertEquals(0.85f, glassStyle(lockedIn = true, blur = false).tint.alpha, 0.001f)
    }

    @Test fun blurred_uses_spec_values() {
        val off = glassStyle(lockedIn = false, blur = true)
        assertEquals(0.42f, off.tint.alpha, 0.001f)
        assertEquals(22.dp, off.blurRadius)
        val night = glassStyle(lockedIn = true, blur = true)
        assertEquals(Color(0xFF181E30).copy(alpha = 0.42f), night.tint)
        assertEquals(Color(0xFFD8D7EE).copy(alpha = 0.14f), night.border)
    }

    @Test fun selected_fill_per_palette() {
        assertEquals(Color.White.copy(alpha = 0.85f), glassStyle(lockedIn = false, blur = true).selected)
        assertEquals(Color(0xFFD8D7EE).copy(alpha = 0.18f), glassStyle(lockedIn = true, blur = false).selected)
    }

    @Test fun popups_are_more_opaque_than_panels() {
        assertEquals(0.72f, popupGlassStyle(lockedIn = false, windowBlurred = true).tint.alpha, 0.005f)
        assertEquals(0.72f, popupGlassStyle(lockedIn = true, windowBlurred = true).tint.alpha, 0.005f)
        assertEquals(0.92f, popupGlassStyle(lockedIn = false, windowBlurred = false).tint.alpha, 0.005f)
        assertEquals(0.94f, popupGlassStyle(lockedIn = true, windowBlurred = false).tint.alpha, 0.005f)
        assertEquals(glassStyle(lockedIn = true, blur = true).border, popupGlassStyle(lockedIn = true, windowBlurred = true).border)
    }
}
