package com.monolith.app.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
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

/** Every colour the horizon scene paints, resolved once from values/ (none has a night variant). */
data class HorizonPalette(
    val skyTop: Int,
    val skyMid: Int,
    val skyLow: Int,
    val skyHorizon: Int,
    val ground: Int,
    val slab: Int,
    val groove: Int,
    val pearl: Int,
    val cobalt: Int,
) {
    companion object {
        fun from(context: Context): HorizonPalette {
            fun c(id: Int) = ContextCompat.getColor(context, id)
            return HorizonPalette(
                skyTop = c(R.color.monolith_sky_top),
                skyMid = c(R.color.monolith_sky_mid),
                skyLow = c(R.color.monolith_sky_low),
                skyHorizon = c(R.color.monolith_sky_horizon),
                ground = c(R.color.monolith_midnight),
                slab = c(R.color.monolith_slab),
                groove = c(R.color.monolith_groove),
                pearl = c(R.color.monolith_pearl),
                cobalt = c(R.color.monolith_cobalt_light),
            )
        }
    }
}

/**
 * Draws the notification's two pictures of the cycle on the app's night horizon.
 *
 * The scene tops the expanded panel: time running from the moment Monolith came on (left) to now
 * (right), held time lit along the horizon, pauses left dark, a cobalt stem for every reach for a
 * blocked app, and the slab standing at now. The panel's text is laid over its sky, and the
 * panel's ground continues below it, so only its top corners are rounded.
 *
 * The strip is the collapsed row: the same sky with the slab on a short stretch of horizon at its
 * right end, the timer laid over its left.
 *
 * Plain [Canvas], not Compose: this runs in the foreground service and ends up as RemoteViews
 * bitmaps. The slab follows [StoneGeometry] and the same strokes as the app's SceneDraw, so the
 * stone in the shade is the stone on Home. Sizes are in dp, turned into pixels through the
 * bitmap's own height, which the caller renders at the view's shape and real density.
 */
object HorizonRenderer {

    /** The scene view is this tall in the layout; every scene measure below is in its dp. */
    private const val SCENE_DP = 128f
    private const val SCENE_HORIZON_DP = 110f
    private const val SCENE_SLAB_DP = 74f
    private const val SCENE_MARGIN_DP = 18f
    private const val PANEL_CORNER_DP = 20f

    private const val STRIP_DP = 48f
    private const val STRIP_HORIZON_DP = 39f
    private const val STRIP_SLAB_DP = 28f
    private const val STRIP_CORNER_DP = 14f

    private const val PAUSED_LIGHT_ALPHA = 0.32f

    fun renderScene(
        widthPx: Int,
        heightPx: Int,
        spans: List<PortraitSpan>,
        ticks: List<Float>,
        paused: Boolean,
        palette: HorizonPalette,
    ): Bitmap {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val dp = h / SCENE_DP
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        // Top corners only: the panel's ground carries on below the horizon.
        val r = PANEL_CORNER_DP * dp
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, w, h, floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), Path.Direction.CW) })

        val hy = SCENE_HORIZON_DP * dp
        drawSky(canvas, w, h, hy, dp, palette)

        val transform = slabAt(right = w - SCENE_MARGIN_DP * dp, horizon = hy, heightPx = SCENE_SLAB_DP * dp)
        val x0 = SCENE_MARGIN_DP * dp
        val x1 = transform.x(StoneGeometry.slabLeft) - 14f * dp
        drawTimeline(canvas, spans, x0, x1, hy, dp, palette)
        drawTicks(canvas, ticks, x0, x1, hy, dp, palette)
        drawStone(canvas, transform, paused, palette)
        return bitmap
    }

    fun renderStrip(widthPx: Int, heightPx: Int, paused: Boolean, palette: HorizonPalette): Bitmap {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val dp = h / STRIP_DP
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val r = STRIP_CORNER_DP * dp
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, w, h, r, r, Path.Direction.CW) })

        val hy = STRIP_HORIZON_DP * dp
        drawSky(canvas, w, h, hy, dp, palette)
        val transform = slabAt(right = w - 16f * dp, horizon = hy, heightPx = STRIP_SLAB_DP * dp)

        // A short stretch of lit horizon leading in to the slab, dashed while the wall is open.
        val lead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * dp
            color = withAlpha(palette.pearl, if (paused) 0.35f else 0.85f)
            if (paused) pathEffect = DashPathEffect(floatArrayOf(2f * dp, 3f * dp), 0f)
        }
        val end = transform.x(StoneGeometry.slabLeft) - 2f * dp
        canvas.drawPath(Path().apply { moveTo(end - 86f * dp, hy); lineTo(end, hy) }, lead)
        drawStone(canvas, transform, paused, palette)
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

    private fun drawSky(canvas: Canvas, w: Float, h: Float, hy: Float, dp: Float, palette: HorizonPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.isDither = true
        paint.shader = LinearGradient(
            0f, 0f, 0f, hy,
            intArrayOf(palette.skyTop, palette.skyMid, palette.skyLow, palette.skyHorizon),
            floatArrayOf(0f, 0.55f, 0.85f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, hy, paint)
        paint.shader = null
        paint.color = palette.ground
        canvas.drawRect(0f, hy, w, h, paint)
        paint.color = palette.skyHorizon
        paint.strokeWidth = maxOf(1f, dp)
        canvas.drawLine(0f, hy, w, hy, paint)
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
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.cobalt }
        ticks.forEach { f ->
            val x = x0 + f * (x1 - x0)
            canvas.drawLine(x, hy - 3f * dp, x, hy - 18f * dp, stem)
            canvas.drawCircle(x, hy - 20f * dp, 2.6f * dp, dot)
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
