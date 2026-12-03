package com.monolith.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetShapesTest {

    @Test
    fun `a 2x2 is the stone with no apps`() {
        assertEquals(WidgetLayout(WidgetShape.STONE, appRows = 0, showLabel = true), WidgetShapes.forSize(140, 148))
    }

    @Test
    fun `a tall narrow stone earns app rows`() {
        assertEquals(WidgetLayout(WidgetShape.STONE, appRows = 3, showLabel = true), WidgetShapes.forSize(140, 234))
    }

    @Test
    fun `a short widget turns the stone sideways`() {
        assertEquals(WidgetLayout(WidgetShape.STONE_WIDE, appRows = 0, showLabel = true), WidgetShapes.forSize(288, 70))
    }

    @Test
    fun `a short narrow widget drops the label`() {
        assertEquals(WidgetLayout(WidgetShape.STONE_WIDE, appRows = 0, showLabel = false), WidgetShapes.forSize(150, 70))
    }

    @Test
    fun `a squat 4x2 turns the stone sideways rather than cutting the glass off`() {
        assertEquals(WidgetShape.STONE_WIDE, WidgetShapes.forSize(288, 120).shape)
    }

    @Test
    fun `a squat 2x2 turns the stone sideways rather than cutting its caption off`() {
        assertEquals(WidgetShape.STONE_WIDE, WidgetShapes.forSize(140, 120).shape)
    }

    @Test
    fun `a 4x2 is the week`() {
        assertEquals(WidgetLayout(WidgetShape.WEEK, appRows = 0, showLabel = true), WidgetShapes.forSize(288, 148))
    }

    @Test
    fun `a tall week earns app rows`() {
        assertEquals(WidgetLayout(WidgetShape.WEEK, appRows = 2, showLabel = true), WidgetShapes.forSize(288, 232))
    }

    @Test
    fun `app rows stop at six`() {
        assertEquals(6, WidgetShapes.forSize(288, 1000).appRows)
    }

    @Test
    fun `room for a single row shows no list`() {
        assertEquals(0, WidgetShapes.forSize(288, 190).appRows)
    }

    @Test
    fun `an unreported size falls back to the week`() {
        assertEquals(WidgetLayout(WidgetShape.WEEK, appRows = 0, showLabel = true), WidgetShapes.forSize(0, 0))
    }
}
