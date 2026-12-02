package com.monolith.app.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable

/**
 * Top bars sit on the page itself. Material paints them the surface colour, which reads as a
 * white band over the off-white page; the calm layout has no bands.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun monolithTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.background,
)
