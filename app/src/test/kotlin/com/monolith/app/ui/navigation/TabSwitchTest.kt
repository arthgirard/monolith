package com.monolith.app.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSwitchTest {
    @Test fun tab_to_tab_is_a_switch() {
        assertTrue(isTabSwitch(MainTab.HOME.route, MainTab.FRIENDS.route))
        assertTrue(isTabSwitch(MainTab.PROGRESS.route, MainTab.HOME.route))
    }

    @Test fun opening_or_leaving_a_pushed_screen_is_not() {
        assertFalse(isTabSwitch(MainTab.HOME.route, MonolithDestination.Settings.route))
        assertFalse(isTabSwitch(MonolithDestination.Settings.route, MainTab.HOME.route))
        assertFalse(isTabSwitch(null, MainTab.HOME.route))
    }
}
