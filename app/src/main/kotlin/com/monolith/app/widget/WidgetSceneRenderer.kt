package com.monolith.app.widget

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StonePathCache
import com.monolith.app.ui.components.stone.drawStoneAt
import com.monolith.app.ui.theme.DayPalette
import com.monolith.app.ui.theme.GlassPalette
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.OffPalette
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The widget's drawn parts. Sky and ground are drawables (gradients stretch freely); what has a
 * shape is drawn here at its own size, so a launcher that reports its size loosely can't squash
 * it. The stone goes through [drawStoneAt], the code Home draws with, so it is the same stone.
 *
 * Text is drawn here too, as alpha masks the layout tints: a launcher inflates a widget in a
 * restricted context, where Android ignores an app's own fonts, so Geist only reaches
 * the home screen as pictures.
 *
 * The dp measures are the layouts' own (widget_stone.xml, widget_stone_wide.xml,
 * widget_week.xml): change one, change both.
 */
object WidgetSceneRenderer {

    /** The stone shape's slab. */
    const val STONE_SLAB_DP = 48f

    /** The week's slab, centred this far in, its bitmap this wide. */
    const val WEEK_SLAB_DP = 56f
    const val WEEK_STONE_CENTER_DP = 44f
    const val WEEK_STONE_WIDTH_DP = 22f

    /** Room the upright stone's bitmap keeps under its foot for the light lying there. */
    const val STONE_BELOW_DP = 6f

    /** The sideways stone's slab never grows past this, so its light stays inside its 72dp view. */
    const val WIDE_SLAB_MAX_DP = 48f

    const val BARS_LEFT_DP = 96f
    const val BARS_RIGHT_DP = 10f
    const val BARS_HEIGHT_DP = 60f

    const val GLASS_SIDE_DP = 10f
    const val GLASS_ABOVE_HORIZON_DP = 10f
    const val GLASS_HEIGHT_DP = 42f
    const val GLASS_CORNER_DP = 14f

    /** The sky's lower band, a fixed height above the horizon, as the sky drawables draw it. */
    const val DAY_LOW_BAND_DP = 34f
    const val NIGHT_LOW_BAND_DP = 38f

    /** A text bitmap's baseline sits this far down, as a share of its size... */
    private const val ASCENT_EM = 0.9f

    /** ...with this much under it, so lines side by side align on their baselines by their bottoms. */
    private const val DESCENT_DP = 3.5f

    /** Blur reach at one pixel per dp, about the app's glass. */
    private const val GLASS_BLUR_DP = 10

    /** The bars are rectangles; past 2 px per dp nobody sees the difference, but the binder does. */
    private const val MAX_BARS_SCALE = 2f

    private val INK = OffPalette.text.toArgb()
    private val PEARL = MidnightPalette.light.toArgb()
    private val COBALT_DAY = OffPalette.data.toArgb()
    private val COBALT_NIGHT = MidnightPalette.data.toArgb()

    private fun slabWidth(slabDp: Float) = slabDp * (StoneGeometry.slabRight - StoneGeometry.slabLeft) /
        (StoneGeometry.horizonY - StoneGeometry.slabTop)

    /** The width the upright stone's bitmap takes, wide enough for the light at its foot. */
    fun glowWidthDp(slabDp: Float): Float = ceil(slabDp * 1.5f)

    /**
     * The stone with its light lying on the horizon: [glowWidthDp] wide, [slabDp] +
     * [STONE_BELOW_DP] tall, its foot [slabDp] from the top. [lit] puts the light in the grooves.
     */
    fun stone(slabDp: Float, lit: Boolean, density: Float): Bitmap {
        val widthDp = glowWidthDp(slabDp)
        return draw(widthDp, slabDp + STONE_BELOW_DP, density) {
            drawStone(widthDp / 2f, slabDp, slabDp, lit, density)
        }
    }

    /** Only the slab, dark, its foot at the bottom edge: [slabDp] tall, its width rounded up to a whole dp. */
    fun darkSlab(slabDp: Float, density: Float): Bitmap {
        val widthDp = ceil(slabWidth(slabDp))
        return draw(widthDp, slabDp, density) { drawStone(widthDp / 2f, slabDp, slabDp, lit = false, density) }
    }

    /** The week's stone: only the slab, its foot at the bottom edge, under the glass. */
    fun weekStone(lit: Boolean, density: Float): Bitmap =
        draw(WEEK_STONE_WIDTH_DP, WEEK_SLAB_DP, density) {
            drawStone(WEEK_STONE_WIDTH_DP / 2f, WEEK_SLAB_DP, WEEK_SLAB_DP, lit, density)
        }

    /** Seven bars standing on the bottom edge, today last. */
    fun bars(fractions: List<Float>, night: Boolean, widthDp: Float, density: Float): Bitmap {
        val scale = min(density, MAX_BARS_SCALE)
        val bitmap = createBitmap(px(widthDp, scale), px(BARS_HEIGHT_DP, scale))
        drawBars(Canvas(bitmap), fractions, night, 0f, BARS_HEIGHT_DP * scale, widthDp * scale, scale)
        return bitmap
    }

    /**
     * What the week's glass shows: the scene behind it blurred, under the glass tint, its corners
     * cut. [skyDp] is the sky's height as the reported size puts it. Drawn at one pixel per dp,
     * since a blur has no detail to lose; the layout stretches it over the panel under a crisp
     * border.
     */
    fun glass(widthDp: Int, skyDp: Int, night: Boolean, stoneLit: Boolean, fractions: List<Float>): Bitmap {
        val w = widthDp.coerceAtLeast(1)
        val horizon = skyDp.coerceAtLeast(GLASS_ABOVE_HORIZON_DP.toInt())
        val h = horizon + GLASS_HEIGHT_DP.toInt()
        val scene = createBitmap(w, h)
        drawSky(Canvas(scene), w.toFloat(), horizon.toFloat(), h.toFloat(), night)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(Canvas(scene)),
            Size(w.toFloat(), h.toFloat()),
        ) { drawStone(WEEK_STONE_CENTER_DP, horizon.toFloat(), WEEK_SLAB_DP, stoneLit, 1f) }
        val barsWidth = (w - BARS_LEFT_DP - BARS_RIGHT_DP).coerceAtLeast(1f)
        drawBars(Canvas(scene), fractions, night, BARS_LEFT_DP, horizon.toFloat(), barsWidth, 1f)

        val pixels = IntArray(w * h)
        scene.getPixels(pixels, 0, w, 0, 0, w, h)
        BoxBlur.blur(pixels, w, h, GLASS_BLUR_DP)
        scene.setPixels(pixels, 0, w, 0, 0, w, h)

        val left = GLASS_SIDE_DP.toInt()
        val top = horizon - GLASS_ABOVE_HORIZON_DP.toInt()
        val panelW = (w - 2 * left).coerceAtLeast(1)
        val panelH = GLASS_HEIGHT_DP.toInt()
        val panel = createBitmap(panelW, panelH)
        val canvas = Canvas(panel)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawRoundRect(RectF(0f, 0f, panelW.toFloat(), panelH.toFloat()), GLASS_CORNER_DP, GLASS_CORNER_DP, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scene, -left.toFloat(), -top.toFloat(), paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        paint.color = if (night) {
            GlassPalette.nightTint.copy(alpha = GlassPalette.nightTintAlpha).toArgb()
        } else {
            GlassPalette.offTint.copy(alpha = GlassPalette.offTintAlpha).toArgb()
        }
        canvas.drawRect(0f, 0f, panelW.toFloat(), panelH.toFloat(), paint)
        scene.recycle()
        return panel
    }

    /** How wide [value] is at [sizeDp], in dp. */
    fun textWidthDp(value: String, typeface: Typeface, sizeDp: Float, letterSpacing: Float = 0f): Float =
        textPaint(typeface, sizeDp, 1f, letterSpacing).measureText(value)

    /**
     * [value] as an alpha mask, for an ImageView to tint. Shrinks to fit [maxWidthDp] (down to
     * [WidgetTextFit.FLOOR]) and ellipsizes past that. Its baseline sits [ASCENT_EM] of the size
     * down with [DESCENT_DP] under it, so lines of any size align by their bottoms.
     */
    fun text(
        value: String,
        typeface: Typeface,
        sizeDp: Float,
        density: Float,
        maxWidthDp: Float = Float.MAX_VALUE,
        letterSpacing: Float = 0f,
    ): Bitmap {
        val size = WidgetTextFit.sizeFor(textWidthDp(value, typeface, sizeDp, letterSpacing), sizeDp, maxWidthDp)
        val paint = textPaint(typeface, size, density, letterSpacing)
        val maxPx = if (maxWidthDp == Float.MAX_VALUE) Float.MAX_VALUE else maxWidthDp * density
        val shown = TextUtils.ellipsize(value, paint, maxPx, TextUtils.TruncateAt.END).toString()
        val baseline = ceil(ASCENT_EM * size * density)
        val width = ceil(paint.measureText(shown)).toInt().coerceAtLeast(1)
        val height = (baseline + ceil(DESCENT_DP * density)).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
        Canvas(bitmap).drawText(shown, 0f, baseline, paint)
        return bitmap
    }

    private fun textPaint(typeface: Typeface, sizeDp: Float, scale: Float, letterSpacing: Float) =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = sizeDp * scale
            this.letterSpacing = letterSpacing
        }

    private fun px(dp: Float, scale: Float) = (dp * scale).roundToInt().coerceAtLeast(1)

    private fun draw(widthDp: Float, heightDp: Float, scale: Float, block: DrawScope.() -> Unit): Bitmap {
        val bitmap = createBitmap(px(widthDp, scale), px(heightDp, scale))
        CanvasDrawScope().draw(
            Density(scale),
            LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(Canvas(bitmap)),
            Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
            block,
        )
        return bitmap
    }

    /**
     * The sky as widget_sky_day/night draws it: a gradient from the top to the lower band, the
     * band a fixed height over the horizon, then the ground. Not SceneDraw's proportional stops,
     * so the blur behind the glass matches the drawable around it.
     */
    private fun drawSky(canvas: Canvas, w: Float, horizon: Float, h: Float, night: Boolean) {
        val top = (if (night) MidnightPalette.skyTop else DayPalette.skyTop).toArgb()
        val mid = (if (night) MidnightPalette.skyMid else DayPalette.skyMid).toArgb()
        val low = (if (night) MidnightPalette.skyLow else DayPalette.skyLow).toArgb()
        val horizonColour = (if (night) MidnightPalette.horizon else DayPalette.horizon).toArgb()
        val ground = (if (night) MidnightPalette.ground else DayPalette.ground).toArgb()
        val band = if (night) NIGHT_LOW_BAND_DP else DAY_LOW_BAND_DP
        val lowAt = if (night) 0.667f else 0.75f
        val bandTop = (horizon - band).coerceAtLeast(0f)
        val paint = Paint()
        paint.shader = LinearGradient(0f, 0f, 0f, bandTop.coerceAtLeast(1f), top, mid, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, bandTop, paint)
        paint.shader = LinearGradient(
            0f, bandTop, 0f, horizon,
            intArrayOf(mid, low, horizonColour), floatArrayOf(0f, lowAt, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, bandTop, w, horizon, paint)
        paint.shader = null
        paint.color = ground
        canvas.drawRect(0f, horizon, w, h, paint)
        if (!night) {
            paint.color = (INK and 0x00FFFFFF) or (0x29 shl 24)
            canvas.drawRect(0f, horizon, w, horizon + 1f, paint)
        }
    }

    /** The slab centred on [centerDp] with its foot on [horizonDp], at [scale] px per dp. */
    private fun DrawScope.drawStone(centerDp: Float, horizonDp: Float, slabDp: Float, lit: Boolean, scale: Float) {
        val halfWidth = slabWidth(slabDp) / 2f
        val slab = Rect(
            (centerDp - halfWidth) * scale,
            (horizonDp - slabDp) * scale,
            (centerDp + halfWidth) * scale,
            horizonDp * scale,
        )
        drawStoneAt(slab, if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark, breath = 1f, cache = StonePathCache())
    }

    /**
     * Seven bars in seven equal slots from [left] across [width], standing on [bottom], at [scale]
     * px per dp. Today (last) in ink by day and Pearl at night, the other days in cobalt.
     */
    private fun drawBars(canvas: Canvas, fractions: List<Float>, night: Boolean, left: Float, bottom: Float, width: Float, scale: Float) {
        if (fractions.isEmpty()) return
        val slot = width / fractions.size
        val barWidth = min(14f * scale, slot * 0.55f)
        val corner = 3f * scale
        val maxHeight = (BARS_HEIGHT_DP - 4f) * scale
        val minHeight = 2f * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fractions.forEachIndexed { i, fraction ->
            if (fraction <= 0f) return@forEachIndexed
            val today = i == fractions.lastIndex
            val height = (fraction * maxHeight).coerceAtLeast(minHeight)
            val x = left + slot * i + (slot - barWidth) / 2f
            val rect = RectF(x, bottom - height, x + barWidth, bottom + corner)
            if (today && night) {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(PEARL, 0.35f)
                    maskFilter = BlurMaskFilter(6f * scale, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawRoundRect(rect, corner, corner, glow)
            }
            paint.color = when {
                today -> if (night) PEARL else INK
                night -> withAlpha(COBALT_NIGHT, 0.55f)
                else -> withAlpha(COBALT_DAY, 0.45f)
            }
            // The rect runs a corner's height past the foot so only its top corners show.
            canvas.withClip(x - 8f * scale, 0f, x + barWidth + 8f * scale, bottom) {
                drawRoundRect(rect, corner, corner, paint)
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha * 255).roundToInt() shl 24)
}
