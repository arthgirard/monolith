package com.monolith.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.monolith.app.R

/** Home, Progress, Friends. Quiet: the selected tab is full ink, the others half. */
@Composable
fun MonolithBottomBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { if (tab != current) onSelect(tab) },
                icon = {
                    when (tab) {
                        MainTab.HOME -> Icon(painterResource(R.drawable.ic_monolith_mark), null, Modifier.size(22.dp))
                        MainTab.PROGRESS -> Icon(Icons.Outlined.BarChart, null)
                        MainTab.FRIENDS -> Icon(Icons.Outlined.Group, null)
                    }
                },
                label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ink,
                    selectedTextColor = ink,
                    unselectedIconColor = ink.copy(alpha = 0.5f),
                    unselectedTextColor = ink.copy(alpha = 0.5f),
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
