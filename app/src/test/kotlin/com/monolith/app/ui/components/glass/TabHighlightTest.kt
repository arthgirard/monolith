package com.monolith.app.ui.components.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class TabHighlightTest {
    private val starts = listOf(0, 70, 170)
    private val widths = listOf(68, 98, 80)

    @Test fun `at rest the highlight lies on its tab`() {
        assertEquals(0 to 68, highlightSpan(0f, starts, widths))
        assertEquals(70 to 98, highlightSpan(1f, starts, widths))
        assertEquals(170 to 80, highlightSpan(2f, starts, widths))
    }

    @Test fun `halfway it lies halfway, and half as wide again`() {
        assertEquals(35 to 83, highlightSpan(0.5f, starts, widths))
        assertEquals(120 to 89, highlightSpan(1.5f, starts, widths))
    }

    @Test fun `it never leaves the bar`() {
        assertEquals(0 to 68, highlightSpan(-0.3f, starts, widths))
        assertEquals(170 to 80, highlightSpan(2.4f, starts, widths))
    }

    @Test fun `a tab brightens as the highlight comes near`() {
        assertEquals(1f, tabNearness(1f, 1), 0.001f)
        assertEquals(0.25f, tabNearness(0.25f, 1), 0.001f)
        assertEquals(0f, tabNearness(0f, 2), 0.001f)
    }
}
