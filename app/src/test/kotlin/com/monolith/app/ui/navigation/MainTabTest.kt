package com.monolith.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainTabTest {
    @Test fun tab_routes_map_to_tabs() {
        assertEquals(MainTab.HOME, MainTab.forRoute("home"))
        assertEquals(MainTab.PROGRESS, MainTab.forRoute("time_saved"))
        assertEquals(MainTab.FRIENDS, MainTab.forRoute("friends"))
    }

    @Test fun pushed_screens_hide_the_bar() {
        listOf("settings", "friend_apps", "app_selector", "strictness", "onboarding", "permissions", null)
            .forEach { assertNull("route $it", MainTab.forRoute(it)) }
    }
}
