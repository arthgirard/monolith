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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.OffPalette
import com.monolith.app.ui.theme.rememberAnimationsEnabled

/**
 * The monolith: a flat slab on a horizon with the square spiral carved into it. Dormant it reads
 * as stone with a cut in it; as [light] rises, Pearl light climbs the grooves and the core comes
 * on. While [breathing] the lit core slowly pulses.
 *
 * [showSky] paints the Midnight sky and ground behind the slab; without it the slab stands on
 * whatever is behind, with a faint horizon line. Every glow is a soft gradient, never a hard edge,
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
    val hairline = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)

    Spacer(
        modifier.drawWithCache {
            val g = StoneTransform(size, topInset.toPx())
            val spiral = g.path(StoneGeometry.spiral, close = false)
            val core = g.path(StoneGeometry.core, close = true)
            val groovePx = StoneGeometry.glyphStroke * g.scale
            val grooveFill = strokeOutline(spiral, groovePx).apply { addPath(core) }
            val slab = Rect(
                g.x(StoneGeometry.slabLeft), g.y(StoneGeometry.slabTop),
                g.x(StoneGeometry.slabRight), g.y(StoneGeometry.horizonY),
            )
            onDrawBehind {
                drawSky(g, sky, hairline)
                drawHorizonLight(g, light)
                clipRect(slab.left, slab.top, slab.right, slab.bottom) {
                    drawRect(lerp(OffPalette.slab, MidnightPalette.slab, light.climb), slab.topLeft, slab.size)
                    drawCarving(spiral, core, grooveFill, groovePx, light.climb)
                    drawLight(g, light, if (breathing) coreBreath(phase.value) else 1f)
                }
            }
        },
    )
}

/**
 * Maps the 100 x 150 view space onto the canvas below [top]: fit the remaining height, centre
 * horizontally.
 */
private class StoneTransform(val size: Size, private val top: Float = 0f) {
    val scale = (size.height - top).coerceAtLeast(1f) / StoneGeometry.viewHeight
    private val left = (size.width - StoneGeometry.viewWidth * scale) / 2f
    fun x(v: Float) = left + v * scale
    fun y(v: Float) = top + v * scale
    fun at(p: StonePoint) = Offset(x(p.x), y(p.y))
    fun path(points: List<StonePoint>, close: Boolean) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.x), y(p.y)) else lineTo(x(p.x), y(p.y)) }
        if (close) close()
    }
}

/** The area a butt-capped, mitered stroke of [width] covers, as a fill path (for clipping). */
private fun strokeOutline(path: Path, width: Float): Path {
    val paint = android.graphics.Paint().apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = width
        strokeCap = android.graphics.Paint.Cap.BUTT
        strokeJoin = android.graphics.Paint.Join.MITER
    }
    val out = android.graphics.Path()
    paint.getFillPath(path.asAndroidPath(), out)
    return out.asComposePath()
}

private fun DrawScope.drawSky(g: StoneTransform, sky: Float, hairline: Color) {
    val horizon = g.y(StoneGeometry.horizonY)
    if (sky < 1f) {
        drawLine(hairline.copy(alpha = hairline.alpha * (1f - sky)), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
    }
    if (sky <= 0f) return
    drawRect(
        brush = Brush.verticalGradient(
            0f to MidnightPalette.skyTop,
            0.55f to MidnightPalette.skyMid,
            0.85f to MidnightPalette.skyLow,
            1f to MidnightPalette.horizon,
            startY = 0f,
            endY = horizon,
        ),
        size = Size(size.width, horizon),
        alpha = sky,
    )
    drawRect(MidnightPalette.ground, Offset(0f, horizon), Size(size.width, size.height - horizon), alpha = sky)
}

/** A wide, soft glow lying on the horizon at the slab's foot. */
private fun DrawScope.drawHorizonLight(g: StoneTransform, light: StoneLightFrame) {
    val amount = maxOf(light.climb, light.core)
    if (amount <= 0f) return
    val center = g.at(StonePoint(50f, StoneGeometry.horizonY))
    val rx = 70f * g.scale
    scale(scaleX = 1f, scaleY = 5f / 70f, pivot = center) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to MidnightPalette.light.copy(alpha = 0.5f * amount),
                0.55f to MidnightPalette.light.copy(alpha = 0.16f * amount),
                1f to Color.Transparent,
                center = center,
                radius = rx,
            ),
            radius = rx,
            center = center,
        )
    }
}

/** The cut itself: a lit lip offset down-right, the groove's shadow, and its floor. */
private fun DrawScope.drawCarving(spiral: Path, core: Path, grooveFill: Path, groovePx: Float, lit: Float) {
    val stroke = Stroke(width = groovePx, cap = StrokeCap.Butt, join = StrokeJoin.Miter)
    val dormant = 1f - lit
    if (dormant > 0f) {
        translate(0.18f * groovePx, 0.18f * groovePx) {
            drawPath(spiral, OffPalette.lip, alpha = dormant, style = stroke)
            drawPath(core, OffPalette.lip, alpha = dormant)
        }
    }
    val groove = lerp(OffPalette.groove, MidnightPalette.groove, lit)
    drawPath(spiral, groove, style = stroke)
    drawPath(core, groove)
    if (dormant > 0f) {
        clipPath(grooveFill) {
            translate(0.26f * groovePx, 0.26f * groovePx) {
                drawPath(spiral, OffPalette.floor, alpha = dormant, style = stroke)
                drawPath(core, OffPalette.floor, alpha = dormant)
            }
        }
    }
}

/** Pearl light in the grooves as far as it has climbed, and the white core. */
private fun DrawScope.drawLight(g: StoneTransform, light: StoneLightFrame, breath: Float) {
    if (light.climb > 0f) {
        val lit = g.path(StoneGeometry.spiralUpTo(light.climb), close = false)
        val px = StoneGeometry.lightStroke * g.scale
        // Bloom from wider, fainter strokes underneath: soft without a blur filter.
        drawPath(lit, MidnightPalette.light, alpha = 0.10f, style = Stroke(px * 2.4f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
        drawPath(lit, MidnightPalette.light, alpha = 0.18f, style = Stroke(px * 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
        drawPath(lit, MidnightPalette.light, style = Stroke(px, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
    }
    val coreAlpha = light.core * breath
    if (coreAlpha <= 0f) return
    val inset = (StoneGeometry.glyphStroke - StoneGeometry.lightStroke) / 2f
    val corners = StoneGeometry.core
    val tl = g.at(StonePoint(corners[0].x + inset, corners[0].y + inset))
    val br = g.at(StonePoint(corners[2].x - inset, corners[2].y - inset))
    val center = Offset((tl.x + br.x) / 2f, (tl.y + br.y) / 2f)
    val glow = 7f * g.scale
    drawCircle(
        brush = Brush.radialGradient(
            0f to MidnightPalette.core.copy(alpha = 0.45f * coreAlpha),
            1f to Color.Transparent,
            center = center,
            radius = glow,
        ),
        radius = glow,
        center = center,
    )
    drawRect(MidnightPalette.core, tl, Size(br.x - tl.x, br.y - tl.y), alpha = coreAlpha)
}

@Preview(widthDp = 200, heightDp = 300, backgroundColor = 0xFFEFF0F3, showBackground = true)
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
