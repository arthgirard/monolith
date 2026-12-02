package com.monolith.app.ui.components.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.toSize

/**
 * A screen's scene, published so glass can draw it again behind itself. [draw] paints the scene
 * into a canvas of [size]; [originInWindow] is where that canvas sits, so a glass surface knows
 * how far to shift it to line up. All three are state: glass redraws when the scene animates or
 * moves.
 */
@Stable
class SceneBackdrop(draw: DrawScope.() -> Unit) {
    var draw by mutableStateOf(draw)
    var originInWindow by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(Size.Zero)
}

/** The scene glass should blur. Null where there is none (dialogs, sheets): glass falls back. */
val LocalSceneBackdrop = staticCompositionLocalOf<SceneBackdrop?> { null }

@Composable
fun rememberSceneBackdrop(draw: DrawScope.() -> Unit): SceneBackdrop {
    val backdrop = remember { SceneBackdrop(draw) }
    SideEffect { backdrop.draw = draw }
    return backdrop
}

/** Paints [backdrop]'s scene behind this node and records where it is. */
fun Modifier.sceneBackdrop(backdrop: SceneBackdrop): Modifier = this
    .onGloballyPositioned {
        backdrop.originInWindow = it.positionInWindow()
        backdrop.size = it.size.toSize()
    }
    .drawBehind { backdrop.draw(this) }

/** A box whose background is the scene [draw] paints, with that scene published to the glass inside. */
@Composable
fun SceneBox(
    draw: DrawScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberSceneBackdrop(draw)
    CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
        Box(modifier.sceneBackdrop(backdrop), content = content)
    }
}
