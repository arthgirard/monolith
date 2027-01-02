package com.monolith.app.ui.components.glass

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.theme.GlassPanelShape
import com.monolith.app.ui.theme.OffPalette

/** The shadow of a small floating control: it fades out within the 16dp left under it. */
val ControlElevation = 6.dp

/**
 * Frosted glass over the screen's scene. Where a [LocalSceneBackdrop] exists and the device can
 * blur, the surface draws that scene again behind itself, shifted to line up with the real one
 * (it follows scrolling, since both positions are read in window space), and blurs it. Then the
 * tint, a thin border and a highlight along the top edge. With no scene or no blur it is the
 * same surface with a stronger tint. [night] is the palette, 0 day to 1 Midnight. A pop-up passes
 * its own [style] (see popupGlassStyle).
 *
 * [elevation] is how deep its shadow falls. The window ends above the gesture bar, so a control
 * floating near the bottom takes [ControlElevation]: its shadow fades out before it is cut off.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassPanelShape,
    night: Float = if (isLockedInTheme()) 1f else 0f,
    style: GlassStyle? = null,
    elevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalSceneBackdrop.current
    val blur = backdrop != null && blurSupported()
    val style = style ?: glassStyle(night, blur)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val shadowColor = lerp(OffPalette.text.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.6f), night)

    Box(
        modifier
            .shadow(elevation = elevation, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
            .onGloballyPositioned { origin = it.positionInWindow() }
            .clip(shape),
    ) {
        if (blur && backdrop != null) {
            // Its own layer, so the blur takes in only the scene and never the content on top.
            Box(
                Modifier
                    .matchParentSize()
                    .blur(style.blurRadius, BlurredEdgeTreatment.Rectangle)
                    .drawBehind {
                        val scene = backdrop.size
                        if (scene.width <= 0f || scene.height <= 0f) return@drawBehind
                        val shift = backdrop.originInWindow - origin
                        val draw = backdrop.draw
                        drawIntoCanvas { canvas ->
                            canvas.save()
                            canvas.translate(shift.x, shift.y)
                            CanvasDrawScope().draw(this, layoutDirection, canvas, scene) { draw() }
                            canvas.restore()
                        }
                    },
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(style.tint)
                    drawLine(style.highlight, Offset(0f, 0.5.dp.toPx()), Offset(size.width, 0.5.dp.toPx()), 1.dp.toPx())
                }
                .border(1.dp, style.border, shape),
        )
        content()
    }
}

@Preview(widthDp = 260, heightDp = 300)
@Composable
private fun GlassOverDayPreview() {
    SceneBox(draw = { drawSceneSky(size.height * 0.5f, night = 0f) }, modifier = Modifier.size(260.dp, 300.dp)) {
        GlassSurface(Modifier.size(220.dp, 120.dp), night = 0f) {}
    }
}

@Preview(widthDp = 260, heightDp = 300)
@Composable
private fun GlassOverNightPreview() {
    SceneBox(draw = { drawSceneSky(size.height * 0.5f, night = 1f) }, modifier = Modifier.size(260.dp, 300.dp)) {
        GlassSurface(Modifier.size(220.dp, 120.dp), night = 1f) {}
    }
}
