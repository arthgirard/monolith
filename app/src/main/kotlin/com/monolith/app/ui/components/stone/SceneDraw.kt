package com.monolith.app.ui.components.stone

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
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.DayPalette
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.OffPalette

// The scene, as plain draw functions: the sky over the horizon, the ground under it, and the
// stone in any box. Screens draw it as their background and glass draws it again, blurred, behind
// itself, so both must come from the same code.

private fun lerpFloat(a: Float, b: Float, t: Float) = a + (b - a) * t

/** The sky's four gradient stops, from the day sky ([night] 0) to Midnight ([night] 1). */
fun skyStops(night: Float): List<Pair<Float, Color>> {
    val t = night.coerceIn(0f, 1f)
    return listOf(
        0f to lerp(DayPalette.skyTop, MidnightPalette.skyTop, t),
        lerpFloat(0.6f, 0.55f, t) to lerp(DayPalette.skyMid, MidnightPalette.skyMid, t),
        lerpFloat(0.9f, 0.85f, t) to lerp(DayPalette.skyLow, MidnightPalette.skyLow, t),
        1f to lerp(DayPalette.horizon, MidnightPalette.horizon, t),
    )
}

/** The ground under the horizon, day to Midnight. */
fun groundColor(night: Float): Color = lerp(DayPalette.ground, MidnightPalette.ground, night.coerceIn(0f, 1f))

/** The horizon hairline's ink. It fades out as night comes in: the Midnight horizon is light, not a line. */
private val HorizonInk = OffPalette.text

/**
 * The sky above [horizonY] and the ground below it, across the whole canvas.
 *
 * With [daySky] the sky is always painted, day to Midnight by [night]. Without it (surfaces that
 * have their own ground, like the block wall) the day state is only a hairline, and Midnight fades
 * in over it, as the stone always drew.
 */
fun DrawScope.drawSceneSky(horizonY: Float, night: Float, daySky: Boolean = true) {
    val t = night.coerceIn(0f, 1f)
    val hairline = 1.dp.toPx()
    if (daySky) {
        drawRect(
            brush = Brush.verticalGradient(*skyStops(t).toTypedArray(), startY = 0f, endY = horizonY),
            size = Size(size.width, horizonY),
        )
        drawRect(groundColor(t), Offset(0f, horizonY), Size(size.width, size.height - horizonY))
        if (t < 1f) {
            drawLine(HorizonInk.copy(alpha = 0.16f * (1f - t)), Offset(0f, horizonY), Offset(size.width, horizonY), hairline)
        }
        return
    }
    if (t < 1f) {
        drawLine(HorizonInk.copy(alpha = 0.22f * (1f - t)), Offset(0f, horizonY), Offset(size.width, horizonY), hairline)
    }
    if (t <= 0f) return
    drawRect(
        brush = Brush.verticalGradient(*skyStops(1f).toTypedArray(), startY = 0f, endY = horizonY),
        size = Size(size.width, horizonY),
        alpha = t,
    )
    drawRect(MidnightPalette.ground, Offset(0f, horizonY), Size(size.width, size.height - horizonY), alpha = t)
}

/**
 * Where the slab stands in a [canvas] when the whole 100 x 150 view space is fitted to the height
 * below [topInset] and centred: the stone's own proportions, the horizon at 112/150 of that height.
 */
fun stoneSlabRect(canvas: Size, topInset: Float): Rect {
    val scale = (canvas.height - topInset).coerceAtLeast(1f) / StoneGeometry.viewHeight
    val left = (canvas.width - StoneGeometry.viewWidth * scale) / 2f
    return Rect(
        left + StoneGeometry.slabLeft * scale,
        topInset + StoneGeometry.slabTop * scale,
        left + StoneGeometry.slabRight * scale,
        topInset + StoneGeometry.horizonY * scale,
    )
}

/** The horizon's y for a slab: its foot. */
val Rect.horizonY: Float get() = bottom

/**
 * View space mapped so the slab's top-left corner is the origin: paths built through it can be
 * cached by the slab's size and drawn anywhere with a translate.
 */
private class SlabTransform(slabSize: Size) {
    val scale = slabSize.height / (StoneGeometry.horizonY - StoneGeometry.slabTop)
    fun x(v: Float) = (v - StoneGeometry.slabLeft) * scale
    fun y(v: Float) = (v - StoneGeometry.slabTop) * scale
    fun at(p: StonePoint) = Offset(x(p.x), y(p.y))
    fun path(points: List<StonePoint>, close: Boolean) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.x), y(p.y)) else lineTo(x(p.x), y(p.y)) }
        if (close) close()
    }
}

/** The carving's paths for the last slab size drawn. Rebuilt only when that size changes. */
class StonePathCache {
    private var size: Size? = null
    internal lateinit var spiral: Path
    internal lateinit var core: Path
    internal lateinit var grooveFill: Path
    internal var groovePx = 0f

    internal fun forSize(slabSize: Size): StonePathCache {
        if (size == slabSize) return this
        val g = SlabTransform(slabSize)
        spiral = g.path(StoneGeometry.spiral, close = false)
        core = g.path(StoneGeometry.core, close = true)
        groovePx = StoneGeometry.glyphStroke * g.scale
        grooveFill = strokeOutline(spiral, groovePx).apply { addPath(core) }
        size = slabSize
        return this
    }
}

/**
 * The stone filling [slab]: the slab's face, the carving, the light as far as it has climbed and
 * the core at [breath] brightness, with the horizon light lying at its foot. [color] and [core]
 * are the light's: Pearl round a white core, unless it is a friend's stone in their own colour.
 */
fun DrawScope.drawStoneAt(
    slab: Rect,
    light: StoneLightFrame,
    breath: Float,
    cache: StonePathCache,
    color: Color = MidnightPalette.light,
    core: Color = MidnightPalette.core,
) {
    val paths = cache.forSize(slab.size)
    val g = SlabTransform(slab.size)
    translate(slab.left, slab.top) {
        drawHorizonLight(g, light, color)
        clipRect(0f, 0f, slab.width, slab.height) {
            drawRect(lerp(OffPalette.slab, MidnightPalette.slab, light.climb), Offset.Zero, slab.size)
            drawCarving(paths.spiral, paths.core, paths.grooveFill, paths.groovePx, light.climb)
            drawLight(g, light, breath, color, core)
        }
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

/** A wide, soft glow lying on the horizon at the slab's foot. */
private fun DrawScope.drawHorizonLight(g: SlabTransform, light: StoneLightFrame, color: Color) {
    val amount = maxOf(light.climb, light.core)
    if (amount <= 0f) return
    val center = g.at(StonePoint(50f, StoneGeometry.horizonY))
    val rx = 70f * g.scale
    scale(scaleX = 1f, scaleY = 5f / 70f, pivot = center) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = 0.5f * amount),
                0.55f to color.copy(alpha = 0.16f * amount),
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

/** Light in the grooves as far as it has climbed, and the core. */
private fun DrawScope.drawLight(g: SlabTransform, light: StoneLightFrame, breath: Float, color: Color, coreColor: Color) {
    if (light.climb > 0f) {
        val lit = g.path(StoneGeometry.spiralUpTo(light.climb), close = false)
        val px = StoneGeometry.lightStroke * g.scale
        // Under the light, its bloom: see StoneGeometry.bloom.
        for (stroke in StoneGeometry.bloom) {
            drawPath(lit, color, alpha = stroke.alpha, style = Stroke(stroke.width * g.scale, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
        }
        drawPath(lit, color, style = Stroke(px, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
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
            0f to coreColor.copy(alpha = 0.45f * coreAlpha),
            1f to Color.Transparent,
            center = center,
            radius = glow,
        ),
        radius = glow,
        center = center,
    )
    drawRect(coreColor, tl, Size(br.x - tl.x, br.y - tl.y), alpha = coreAlpha)
}
