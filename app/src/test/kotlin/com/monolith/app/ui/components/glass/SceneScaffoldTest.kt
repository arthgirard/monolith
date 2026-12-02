package com.monolith.app.ui.components.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class SceneScaffoldTest {
    @Test fun horizon_sits_at_the_foot_of_the_header() {
        assertEquals(300f, scaffoldHorizon(headerBottomPx = 300f, minSkyPx = 250f), 0.001f)
    }

    @Test fun short_header_keeps_the_least_sky() {
        assertEquals(250f, scaffoldHorizon(headerBottomPx = 100f, minSkyPx = 250f), 0.001f)
    }
}
