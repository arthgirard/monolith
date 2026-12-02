package com.monolith.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.components.glass.GlassTabPill

/**
 * Home, Progress, Friends on a floating glass pill, 14dp above the bottom. It floats over the
 * screen, so tab screens leave [com.monolith.app.ui.components.glass.TabPillReservedHeight] free.
 */
@Composable
fun MonolithBottomBar(current: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    GlassTabPill(
        items = MainTab.entries.toList(),
        selected = current,
        label = { stringResource(it.label) },
        onSelect = { if (it != current) onSelect(it) },
        modifier = modifier.padding(bottom = 14.dp),
    )
}
