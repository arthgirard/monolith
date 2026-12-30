package com.monolith.app.ui.navigation

import androidx.annotation.StringRes
import com.monolith.app.R

/**
 * The three places you come back to, side by side in [MainPager] in this order. Everything else is
 * pushed on top and hides the bar.
 */
enum class MainTab(@StringRes val label: Int) {
    HOME(R.string.tab_home),
    PROGRESS(R.string.tab_progress),
    FRIENDS(R.string.tab_friends),
}

/** Whether the tab bar shows over [route]: only over the tabs themselves. */
fun showsTabBar(route: String?): Boolean = route == MonolithDestination.Home.route
