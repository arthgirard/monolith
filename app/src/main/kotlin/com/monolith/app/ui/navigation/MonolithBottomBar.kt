package com.monolith.app.ui.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.components.glass.GlassTabBar
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import kotlinx.coroutines.launch

/**
 * Home, Progress, Friends on a floating glass bar, 16dp above the bottom. It floats over the
 * screen, so tab screens leave [com.monolith.app.ui.components.glass.TabBarReservedHeight] free.
 * The highlight goes where the pages go, under the finger.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonolithBottomBar(pages: PagerState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val animate = rememberAnimationsEnabled()
    GlassTabBar(
        items = MainTab.entries.toList(),
        selected = pages.tab,
        position = { pages.currentPage + pages.currentPageOffsetFraction },
        label = { stringResource(it.label) },
        onSelect = { if (it != pages.tab) scope.launch { pages.showTab(it, animate) } },
        modifier = modifier.padding(bottom = 16.dp),
    )
}
