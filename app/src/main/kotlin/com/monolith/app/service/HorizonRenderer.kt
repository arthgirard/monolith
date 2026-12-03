package com.monolith.app.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.monolith.app.R
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StonePoint
import kotlin.math.roundToInt

/** Every colour the drawn layers paint, resolved once from values/ (none has a night variant). */
data class HorizonPalette(
    val slab: Int,
    val groove: Int,
    val pearl: Int,
    val cobalt: Int,
) {
    companion object {
        fun from(context: Context): HorizonPalette {
            fun c(id: Int) = ContextCompat.getColor(context, id)
            return HorizonPalette(
                slab = c(R.color.monolith_slab),
                groove = c(R.color.monolith_groove),
                pearl = c(R.color.monolith_pearl),
                cobalt = c(R.color.monolith_cobalt_light),
            )
        }
    }
}

/**
 * Where a slab stands in its own bitmap, every measure in dp. The bitmap is drawn at exactly this
 * size and the layout gives its view the same size, so the slab is never scaled.
 *
 * @property horizonDp the horizon's height from the bitmap's top.
 * @property rightDp the slab's right edge, measured from the bitmap's right edge.
 * @property leadDp a stretch of lit horizon leading in to the slab, or 0 for none.
 */
data class StoneSpec(
    val widthDp: Float,
    val heightDp: Float,
    val horizonDp: Float,
    val slabDp: Float,
    val rightDp: Float,
    val leadDp: Float,
)

/**
 * Draws the notification's pictures of the cycle, in layers that each keep their shape.
 *
 * The shade never says how wide a notification is, so nothing with a shape may stretch to fill
 * it. The sky and ground are drawables (gradients stretch freely). The timeline is the only
 * bitmap drawn at an estimated width, and it holds nothing but lines along the horizon and small
 * stems, which a little sideways stretch leaves looking the same. The slab is drawn at its exact
 * size in dp and pinned to the panel's right edge.
 *
 * Plain [Canvas], not Compose: this runs in the foreground service and ends up as RemoteViews
 * bitmaps. The slab follows [StoneGeometry] and the same strokes as the app's SceneDraw, so the
 * stone in the shade is the stone on Home.
 */
object HorizonRenderer {

    /** The timeline view is this tall in the layout; its horizon sits this far down. */
    const val TIMELINE_DP = 32f
    private const val TIMELINE_HORIZON_DP = 26f

    /** The panel's slab: 74dp on the horizon, its view 34dp..116dp down the 128dp scene. */
    val SCENE_STONE = StoneSpec(widthDp = 88f, heightDp = 82f, horizonDp = 76f, slabDp = 74f, rightDp = 18f, leadDp = 0f)

    /** The collapsed strip's slab, with its short lead of lit horizon. */
    val STRIP_STONE = StoneSpec(widthDp = 118f, heightDp = 48f, horizonDp = 39f, slabDp = 28f, rightDp = 16f, leadDp = 86f)

    private const val PAUSED_LIGHT_ALPHA = 0.32f
    private const val TICK_DP = 4.5f

    /**
     * Held time lit along the horizon, pauses dark, a cobalt stem for every reach, from the
     * cycle's start at the left edge to now at the right. [heightPx] is the view's height at the
     * screen's density; [widthPx] is the shade's width as best it can be guessed.
     */
    fun renderTimeline(widthPx: Int, heightPx: Int, spans: List<PortraitSpan>, ticks: List<Float>, palette: HorizonPalette): Bitmap {
        val w = widthPx.toFloat()
        val dp = heightPx / TIMELINE_DP
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val hy = TIMELINE_HORIZON_DP * dp
        drawTimeline(canvas, spans, 0f, w, hy, dp, palette)
        drawTicks(canvas, ticks, 0f, w, hy, dp, palette)
        return bitmap
    }

    /** The slab on its stretch of horizon, at [spec]'s exact size. Dark when [off]. */
    fun renderStone(spec: StoneSpec, density: Float, off: Boolean, palette: HorizonPalette): Bitmap {
        val widthPx = (spec.widthDp * density).roundToInt().coerceAtLeast(1)
        val heightPx = (spec.heightDp * density).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val hy = spec.horizonDp * density
        val transform = slabAt(right = widthPx - spec.rightDp * density, horizon = hy, heightPx = spec.slabDp * density)

        if (spec.leadDp > 0f) {
            // Lit while locked in, dashed while the wall is open.
            val lead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * density
                color = withAlpha(palette.pearl, if (off) 0.35f else 0.85f)
                if (off) pathEffect = DashPathEffect(floatArrayOf(2f * density, 3f * density), 0f)
            }
            val end = transform.x(StoneGeometry.slabLeft) - 2f * density
            canvas.drawPath(Path().apply { moveTo(end - spec.leadDp * density, hy); lineTo(end, hy) }, lead)
        }
        drawStone(canvas, transform, off, palette)
        return bitmap
    }

    /** Places the slab standing on [horizon] with its right edge at [right], [heightPx] tall. */
    private fun slabAt(right: Float, horizon: Float, heightPx: Float): SlabTransform {
        val scale = heightPx / (StoneGeometry.horizonY - StoneGeometry.slabTop)
        return SlabTransform(right - StoneGeometry.slabRight * scale, horizon - StoneGeometry.horizonY * scale, scale)
    }

    private class SlabTransform(val dx: Float, val dy: Float, val scale: Float) {
        fun x(v: Float) = dx + v * scale
        fun y(v: Float) = dy + v * scale

        fun path(points: List<StonePoint>, close: Boolean): Path = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.x), y(p.y)) else lineTo(x(p.x), y(p.y)) }
            if (close) close()
        }
    }

    /**
     * Held stretches lit, pauses dark, the pause running now dashed. A pause narrower than 4dp
     * is widened, taking its pixels from the holds either side, because a session must never read
     * as unbroken when it wasn't.
     */
    private fun drawTimeline(
        canvas: Canvas,
        spans: List<PortraitSpan>,
        x0: Float,
        x1: Float,
        hy: Float,
        dp: Float,
        palette: HorizonPalette,
    ) {
        val lineWidth = 2.5f * dp
        val minCut = 4f * dp
        val span = x1 - x0
        val px = { f: Float -> x0 + f * span }
        val all = spans.ifEmpty { listOf(PortraitSpan(0f, 1f, SpanKind.HELD)) }

        val cuts = all.filter { it.kind != SpanKind.HELD }.map { cut ->
            var left = px(cut.startFraction)
            var right = px(cut.endFraction)
            val short = minCut - (right - left)
            if (short > 0f) {
                left = (left - short / 2f).coerceIn(x0, x1 - minCut)
                right = left + minCut
            }
            Triple(left, right, cut.kind)
        }

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f * dp
            strokeCap = Paint.Cap.BUTT
            color = withAlpha(palette.pearl, 0.18f)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = lineWidth
            strokeCap = Paint.Cap.ROUND
            color = palette.pearl
        }

        all.filter { it.kind == SpanKind.HELD }.forEach { held ->
            var left = px(held.startFraction)
            var right = px(held.endFraction)
            cuts.forEach { (cl, cr) ->
                if (left >= cl && left < cr) left = cr
                if (right > cl && right <= cr) right = cl
            }
            if (right <= left) return@forEach
            canvas.drawLine(left, hy, right, hy, glow)
            // Round caps reach half a line past each end: pull them in so the gap keeps its width.
            val inset = minOf(lineWidth / 2f, (right - left) / 2f)
            canvas.drawLine(left + inset, hy, right - inset, hy, line)
        }

        val live = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * dp
            color = withAlpha(palette.pearl, 0.55f)
            pathEffect = DashPathEffect(floatArrayOf(2f * dp, 3f * dp), 0f)
        }
        cuts.filter { it.third == SpanKind.PAUSED_NOW }.forEach { (left, right) ->
            canvas.drawPath(Path().apply { moveTo(left, hy); lineTo(right, hy) }, live)
        }
    }

    private fun drawTicks(canvas: Canvas, ticks: List<Float>, x0: Float, x1: Float, hy: Float, dp: Float, palette: HorizonPalette) {
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * dp
            color = palette.cobalt
        }
        // A square head, like the slab's core; kept whole at either end of the bitmap.
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.cobalt }
        val half = TICK_DP * dp / 2f
        ticks.forEach { f ->
            val x = (x0 + f * (x1 - x0)).coerceIn(x0 + half, x1 - half)
            canvas.drawLine(x, hy - 3f * dp, x, hy - 18f * dp, stem)
            canvas.drawRect(x - half, hy - 18f * dp - 2f * half, x + half, hy - 18f * dp, head)
        }
    }

    private fun drawStone(canvas: Canvas, g: SlabTransform, paused: Boolean, palette: HorizonPalette) {
        drawHorizonLight(canvas, g, if (paused) 0.35f else 1f, palette)
        canvas.withClip(g.x(StoneGeometry.slabLeft), g.y(StoneGeometry.slabTop), g.x(StoneGeometry.slabRight), g.y(StoneGeometry.horizonY)) {
            drawSlab(this, g, paused, palette)
        }
    }

    /** The slab's face, its carved groove and the light in it, inside the slab's clip. */
    private fun drawSlab(canvas: Canvas, g: SlabTransform, paused: Boolean, palette: HorizonPalette) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.slab }
        canvas.drawRect(g.x(StoneGeometry.slabLeft), g.y(StoneGeometry.slabTop), g.x(StoneGeometry.slabRight), g.y(StoneGeometry.horizonY), fill)

        val spiral = g.path(StoneGeometry.spiral, close = false)
        val core = g.path(StoneGeometry.core, close = true)
        val stroke = { width: Float, color: Int ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = width
                strokeCap = Paint.Cap.BUTT
                strokeJoin = Paint.Join.MITER
                this.color = color
            }
        }
        canvas.drawPath(spiral, stroke(StoneGeometry.glyphStroke * g.scale, palette.groove))
        canvas.drawPath(core, fill.apply { color = palette.groove })

        // Bloom from wider, fainter strokes underneath, as SceneDraw does: soft without a blur.
        val lightPx = StoneGeometry.lightStroke * g.scale
        val alpha = if (paused) PAUSED_LIGHT_ALPHA else 1f
        canvas.drawPath(spiral, stroke(lightPx * 2.4f, withAlpha(palette.pearl, 0.10f * alpha)))
        canvas.drawPath(spiral, stroke(lightPx * 1.6f, withAlpha(palette.pearl, 0.18f * alpha)))
        canvas.drawPath(spiral, stroke(lightPx, withAlpha(palette.pearl, alpha)))

        if (!paused) drawCore(canvas, g)
    }

    private fun drawCore(canvas: Canvas, g: SlabTransform) {
        val inset = (StoneGeometry.glyphStroke - StoneGeometry.lightStroke) / 2f
        val corners = StoneGeometry.core
        val left = g.x(corners[0].x + inset)
        val top = g.y(corners[0].y + inset)
        val right = g.x(corners[2].x - inset)
        val bottom = g.y(corners[2].y - inset)
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        val glow = 7f * g.scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(cx, cy, glow, withAlpha(Color.WHITE, 0.45f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, glow, paint)
        paint.shader = null
        paint.color = Color.WHITE
        canvas.drawRect(left, top, right, bottom, paint)
    }

    /** A wide, soft glow lying on the horizon at the slab's foot. */
    private fun drawHorizonLight(canvas: Canvas, g: SlabTransform, amount: Float, palette: HorizonPalette) {
        val cx = g.x(50f)
        val cy = g.y(StoneGeometry.horizonY)
        val rx = 70f * g.scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            0f, 0f, rx,
            intArrayOf(withAlpha(palette.pearl, 0.5f * amount), withAlpha(palette.pearl, 0.16f * amount), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.withTranslation(cx, cy) {
            scale(1f, 5f / 70f)
            drawCircle(0f, 0f, rx, paint)
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        ColorUtils.setAlphaComponent(color, (alpha.coerceIn(0f, 1f) * 255).toInt())
}
