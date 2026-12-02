package com.monolith.app.ui.theme

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class MonolithTypeTest {
    @Test fun titles_are_inter_semibold() {
        listOf(MonolithTypography.headlineLarge, MonolithTypography.titleLarge, MonolithTypography.displaySmall).forEach {
            assertEquals(MonolithFontFamily, it.fontFamily)
            assertEquals(FontWeight.SemiBold, it.fontWeight)
        }
    }

    @Test fun brand_is_serif() {
        assertEquals(MonolithSerifFamily, MonolithBrandStyle.fontFamily)
    }
}
