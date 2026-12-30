package com.monolith.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTabTest {
    @Test fun `the tabs sit side by side as the bar names them`() {
        assertEquals(listOf(MainTab.HOME, MainTab.PROGRESS, MainTab.FRIENDS), MainTab.entries.toList())
    }

    @Test fun `the bar shows over the tabs and pushed screens hide it`() {
        assertTrue(showsTabBar("home"))
        listOf("settings", "friend_apps", "app_selector", "strictness", "onboarding", "permissions", null)
            .forEach { assertFalse("route $it", showsTabBar(it)) }
    }
}
