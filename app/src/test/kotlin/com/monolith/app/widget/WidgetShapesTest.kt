package com.monolith.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        assertEquals(WidgetLayout(WidgetShape.STONE_WIDE, appRows = 0, showLabel = true, showLogo = true), WidgetShapes.forSize(288, 70))
    }

    @Test
    fun `a short narrow widget drops the label`() {
        assertEquals(WidgetLayout(WidgetShape.STONE_WIDE, appRows = 0, showLabel = false, showLogo = false), WidgetShapes.forSize(150, 70))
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
    fun `the stone and the week always carry the logo`() {
        assertEquals(true, WidgetShapes.forSize(140, 148).showLogo)
        assertEquals(true, WidgetShapes.forSize(288, 148).showLogo)
    }

    @Test
    fun `a sideways stone too short for the logo drops it`() {
        assertEquals(false, WidgetShapes.forSize(288, 60).showLogo)
    }

    @Test
    fun `the shortest upright widget is 140dp`() {
        assertEquals(WidgetShape.STONE_WIDE, WidgetShapes.forSize(288, 139).shape)
        assertEquals(WidgetShape.WEEK, WidgetShapes.forSize(288, 140).shape)
        assertEquals(WidgetShape.STONE, WidgetShapes.forSize(140, 140).shape)
    }

    @Test
    fun `the ground grows by one row height per app row`() {
        assertEquals(WidgetShapes.groundDp(WidgetShape.WEEK, 0) + WidgetShapes.WEEK_APPS_EXTRA_DP + 2 * WidgetShapes.APP_ROW_DP, WidgetShapes.groundDp(WidgetShape.WEEK, 2))
        assertEquals(WidgetShapes.groundDp(WidgetShape.STONE, 0) + WidgetShapes.STONE_APPS_EXTRA_DP + 3 * WidgetShapes.APP_ROW_DP, WidgetShapes.groundDp(WidgetShape.STONE, 3))
    }

    @Test
    fun `every upright size it picks leaves the sky its room`() {
        for (h in 140..600 step 2) for (w in listOf(140, 288)) {
            val layout = WidgetShapes.forSize(w, h)
            if (layout.shape == WidgetShape.STONE_WIDE) continue
            val sky = h - WidgetShapes.groundDp(layout.shape, layout.appRows)
            assertTrue("sky $sky at ${w}x$h", sky >= WidgetShapes.minSkyDp(layout.shape))
        }
    }

    @Test
    fun `a 4x2 is the week`() {
        assertEquals(WidgetLayout(WidgetShape.WEEK, appRows = 0, showLabel = true), WidgetShapes.forSize(288, 148))
    }

    @Test
    fun `a tall week earns app rows`() {
        assertEquals(WidgetLayout(WidgetShape.WEEK, appRows = 3, showLabel = true), WidgetShapes.forSize(288, 232))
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
