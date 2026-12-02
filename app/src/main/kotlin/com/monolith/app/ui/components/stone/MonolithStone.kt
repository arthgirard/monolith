package com.monolith.app.ui.components.stone

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.rememberAnimationsEnabled

/**
 * The monolith: a flat slab on a horizon with the square spiral carved into it. Dormant it reads
 * as stone with a cut in it; as [light] rises, Pearl light climbs the grooves and the core comes
 * on. While [breathing] the lit core slowly pulses.
 *
 * [showSky] paints the Midnight sky and ground behind the slab. Without it, [daySky] paints the
 * pale day sky (the scene screens); otherwise the slab stands on whatever is behind, with a faint
 * horizon line (the block wall, the tap flash). Every glow is a soft gradient, never a hard edge,
 * and no blur filter is used, so it draws the same on every API level the app supports.
 *
 * [topInset] keeps the monolith clear of a camera cutout on full-screen surfaces: the sky still
 * fills the whole box, only the stone is laid out below the inset.
 */
@Composable
fun MonolithStone(
    light: StoneLightFrame,
    breathing: Boolean,
    modifier: Modifier = Modifier,
    showSky: Boolean = light.climb > 0f,
    topInset: Dp = 0.dp,
    daySky: Boolean = false,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val sky by animateFloatAsState(
        targetValue = if (showSky) 1f else 0f,
        animationSpec = tween(if (animationsEnabled) 600 else 0),
        label = "sky",
    )
    val phase: State<Float> = if (breathing && animationsEnabled) {
        rememberInfiniteTransition(label = "breath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(StoneTiming.BreathMillis, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Spacer(
        modifier.drawWithCache {
            val slab = stoneSlabRect(size, topInset.toPx())
            val cache = StonePathCache()
            onDrawBehind {
                drawSceneSky(slab.horizonY, sky, daySky)
                drawStoneAt(slab, light, if (breathing) coreBreath(phase.value) else 1f, cache)
            }
        },
    )
}

@Preview(widthDp = 200, heightDp = 300, backgroundColor = 0xFFE9EAEE, showBackground = true)
@Composable
private fun MonolithStoneDormantPreview() {
    MonolithStone(StoneLightFrame.Dark, breathing = false, modifier = Modifier.fillMaxSize())
}

@Preview(widthDp = 200, heightDp = 300)
@Composable
private fun MonolithStoneLitPreview() {
    Box(Modifier.size(200.dp, 300.dp).background(MidnightPalette.ground)) {
        MonolithStone(StoneLightFrame.Lit, breathing = false, modifier = Modifier.fillMaxSize(), showSky = true)
    }
}

@Preview(widthDp = 200, heightDp = 300)
@Composable
private fun MonolithStoneClimbingPreview() {
    Box(Modifier.size(200.dp, 300.dp).background(MidnightPalette.ground)) {
        MonolithStone(StoneLightFrame(0.55f, 0f), breathing = false, modifier = Modifier.fillMaxSize(), showSky = true)
    }
}

@Preview(widthDp = 200, heightDp = 300)
@Composable
private fun MonolithStoneDaySkyPreview() {
    MonolithStone(StoneLightFrame.Dark, breathing = false, modifier = Modifier.fillMaxSize(), daySky = true)
}
