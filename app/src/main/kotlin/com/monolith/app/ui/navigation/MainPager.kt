package com.monolith.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import com.monolith.app.ui.friends.FriendsScreen
import com.monolith.app.ui.home.HomeScreen
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import com.monolith.app.ui.timesaved.TimeSavedScreen
import kotlinx.coroutines.launch

/** Which tab is showing, shared by the pages and the bar that floats over them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberMainPagerState(): PagerState = rememberPagerState { MainTab.entries.size }

/** The tab the pages rest on, or are heading for. */
@OptIn(ExperimentalFoundationApi::class)
val PagerState.tab: MainTab get() = MainTab.entries[targetPage.coerceIn(MainTab.entries.indices)]

/** Slides to [tab], or jumps there when the phone has animations off. */
@OptIn(ExperimentalFoundationApi::class)
suspend fun PagerState.showTab(tab: MainTab, animate: Boolean) {
    if (animate) animateScrollToPage(tab.ordinal) else scrollToPage(tab.ordinal)
}

/**
 * Home, Progress and Friends side by side: swipe to move between them. Each page keeps its own
 * state (scroll, selected period) while another one shows. Back goes to Home first.
 *
 * [requested] is a tab asked for from outside (the widget, a notification); it is jumped to once
 * the pages are here, then reported through [onRequestShown].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainPager(
    state: PagerState,
    requested: MainTab?,
    onRequestShown: () -> Unit,
    onLinkTag: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenComputers: () -> Unit,
    onOpenFriendApps: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = rememberAnimationsEnabled()
    // Once a hold on the stone is well under way, a thumb drifting sideways is not a swipe.
    var holdingStone by remember { mutableStateOf(false) }

    LaunchedEffect(requested) {
        if (requested == null) return@LaunchedEffect
        state.scrollToPage(requested.ordinal)
        onRequestShown()
    }

    BackHandler(enabled = state.tab != MainTab.HOME) {
        scope.launch { state.showTab(MainTab.HOME, animate) }
    }

    HorizontalPager(
        state = state,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !holdingStone,
        key = { MainTab.entries[it].name },
    ) { page ->
        Box(Modifier.fillMaxSize().clipToBounds()) {
            when (MainTab.entries[page]) {
                MainTab.HOME -> HomeScreen(
                    onLinkTag = onLinkTag,
                    onOpenProgress = { scope.launch { state.showTab(MainTab.PROGRESS, animate) } },
                    onOpenSettings = onOpenSettings,
                    onOpenComputers = onOpenComputers,
                    onHoldingStone = { holdingStone = it },
                )
                MainTab.PROGRESS -> TimeSavedScreen()
                MainTab.FRIENDS -> FriendsScreen(onOpenApps = onOpenFriendApps)
            }
        }
    }
}
