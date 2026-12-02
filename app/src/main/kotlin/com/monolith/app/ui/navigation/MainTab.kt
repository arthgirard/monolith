package com.monolith.app.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation.NavController
import com.monolith.app.R

/** The three places you come back to. Everything else is pushed on top and hides the bar. */
enum class MainTab(val route: String, @StringRes val label: Int) {
    HOME(MonolithDestination.Home.route, R.string.tab_home),
    PROGRESS(MonolithDestination.TimeSaved.route, R.string.tab_progress),
    FRIENDS(MonolithDestination.Friends.route, R.string.tab_friends),
    ;

    companion object {
        /** The tab [route] belongs to, or null for a pushed screen (no bar). */
        fun forRoute(route: String?): MainTab? = entries.firstOrNull { it.route == route }
    }
}

/**
 * Switches tab the standard way: one copy of each tab on the stack, Home at the root, and each
 * tab keeps its own state (scroll, selected period) when you come back to it.
 */
fun NavController.selectTab(tab: MainTab) {
    navigate(tab.route) {
        popUpTo(MonolithDestination.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Whether going [from] one route [to] another is a switch between tabs (no transition). */
fun isTabSwitch(from: String?, to: String?): Boolean = MainTab.forRoute(from) != null && MainTab.forRoute(to) != null
