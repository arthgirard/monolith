package com.monolith.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTextFitTest {

    @Test
    fun `text that fits keeps its size`() {
        assertEquals(20f, WidgetTextFit.sizeFor(widthAtSize = 80f, size = 20f, maxWidth = 100f), 0f)
    }

    @Test
    fun `text too wide shrinks to fit`() {
        assertEquals(16f, WidgetTextFit.sizeFor(widthAtSize = 100f, size = 20f, maxWidth = 80f), 0.01f)
    }

    @Test
    fun `text never shrinks below its floor`() {
        assertEquals(14f, WidgetTextFit.sizeFor(widthAtSize = 200f, size = 20f, maxWidth = 40f), 0.01f)
    }

    @Test
    fun `no room at all keeps the floor rather than dividing by nothing`() {
        assertEquals(14f, WidgetTextFit.sizeFor(widthAtSize = 50f, size = 20f, maxWidth = 0f), 0.01f)
    }
}
