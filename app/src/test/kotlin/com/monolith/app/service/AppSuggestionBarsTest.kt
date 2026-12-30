package com.monolith.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSuggestionBarsTest {
    @Test fun `each day stands against the longest`() = assertEquals(listOf(0.25f, 0f, 1f), weekBars(listOf(20L, 0L, 80L)))

    @Test fun `an empty week is flat`() = assertEquals(listOf(0f, 0f), weekBars(listOf(0L, 0L)))
}
