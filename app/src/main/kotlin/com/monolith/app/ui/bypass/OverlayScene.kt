package com.monolith.app.ui.bypass

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.components.stone.MonolithStone
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.fullScreenStoneInset

/** How tall the small scene at the top of the code breaker and the waiver is, below the cutout. */
internal val OverlaySceneHeight = 132.dp

/** The fill of a quiet tile on the ground (a symbol key): ink at this alpha. */
internal const val QuietTileAlpha = 0.07f

/**
 * The top of the code breaker and the waiver: a short night sky with the stone small and dark on
 * a high horizon. Everything to read sits below it on flat ground, so nothing is drawn over the
 * stone or its sky.
 */
@Composable
fun OverlaySceneHeader(modifier: Modifier = Modifier) {
    val inset = fullScreenStoneInset()
    MonolithStone(
        light = StoneLightFrame.Dark,
        breathing = false,
        showSky = true,
        topInset = inset,
        modifier = modifier
            .fillMaxWidth()
            .height(inset + OverlaySceneHeight),
    )
}
