package com.monolith.app.ui.components.stone

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far a full-screen monolith (the wall, the flashes) sits below the top edge: the camera
 * cutout, which those windows draw into with the system bars hidden, plus a margin so the slab's
 * top never touches the edge on phones without one.
 */
@Composable
fun fullScreenStoneInset(): Dp = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding() + 24.dp
