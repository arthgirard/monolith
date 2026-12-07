package com.monolith.app.ui.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class MonolithTypeTest {
    @Test fun titles_are_geist_semibold() {
        listOf(MonolithTypography.headlineLarge, MonolithTypography.titleLarge, MonolithTypography.displaySmall).forEach {
            assertEquals(MonolithFontFamily, it.fontFamily)
            assertEquals(FontWeight.SemiBold, it.fontWeight)
        }
    }

    @Test fun screen_title_is_24sp_tight() {
        assertEquals(24.sp, MonolithTypography.headlineSmall.fontSize)
        assertEquals(FontWeight.SemiBold, MonolithTypography.headlineSmall.fontWeight)
        assertEquals((-0.48).sp, MonolithTypography.headlineSmall.letterSpacing)
    }

    @Test fun brand_is_geist_medium() {
        assertEquals(MonolithFontFamily, MonolithBrandStyle.fontFamily)
        assertEquals(FontWeight.Medium, MonolithBrandStyle.fontWeight)
    }
}
