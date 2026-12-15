package com.monolith.app.ui.losttag

import com.monolith.app.domain.model.StrictnessLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class LostTagConfirmTest {

    @Test
    fun `every mode with a bypass points to it first`() {
        for (level in StrictnessLevel.entries.filter { it != StrictnessLevel.ABSOLUTE }) {
            assertEquals(level.name, true, asksBeforeLostTag(level))
        }
    }

    @Test
    fun `absolute has no bypass to point to, so the page opens straight away`() {
        assertEquals(false, asksBeforeLostTag(StrictnessLevel.ABSOLUTE))
    }
}
