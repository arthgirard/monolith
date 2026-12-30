package com.monolith.app.ui.components.stone

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/** A point in the stone's view space (see [StoneGeometry]). */
data class StonePoint(val x: Float, val y: Float)

/** One layer of the light's bloom: a stroke along the spiral, in view units. */
data class BloomStroke(val width: Float, val alpha: Float)

/**
 * The monolith's shape, free of Android so it can be tested. Everything is in a 100 x 150 view
 * space: the slab's front face spans x 32..68 and y 18..112, and the horizon sits at y 112.
 *
 * The glyph is drawn in its own 60 x 120 space and placed on the slab with
 * `x' = 29 + 0.7x`, `y' = 15 + 0.7y`. Its legs run past the slab's foot, so when the slab clips
 * them the grooves come up out of the ground.
 */
object StoneGeometry {
    const val viewWidth = 100f
    const val viewHeight = 150f
    const val slabLeft = 32f
    const val slabRight = 68f
    /** Close above the glyph, so the rim over it matches the rim at its sides. */
    const val slabTop = 18f
    const val horizonY = 112f

    private const val SCALE = 0.7f
    private const val OFFSET_X = 29f
    private const val OFFSET_Y = 15f

    /** The width of a carved groove. */
    const val glyphStroke = 6f * SCALE

    /** The width of the light inside a groove, narrower so the groove's edge stays visible. */
    const val lightStroke = 4.44f * SCALE

    /** The bloom's strength where it meets the light, how far it reaches from the groove's middle, and its steps. */
    private const val BLOOM_PEAK = 0.2f
    private const val BLOOM_REACH = 5f
    private const val BLOOM_STEPS = 12

    /**
     * The soft light around the lit groove, as strokes to stack under it, widest first. Each adds
     * so little that no edge shows, and together they fade out smoothly: a blur's look without a
     * blur filter, the same on every API level, in bitmaps and on screen.
     */
    val bloom: List<BloomStroke> = buildList {
        val inner = lightStroke / 2f
        val step = (BLOOM_REACH - inner) / BLOOM_STEPS
        var reached = 0f
        for (i in 0 until BLOOM_STEPS) {
            val outer = BLOOM_REACH - i * step
            // How strong the bloom is in this ring, by its middle: it falls off as a square.
            val far = (outer - step / 2f - inner) / (BLOOM_REACH - inner)
            val strength = BLOOM_PEAK * (1f - far) * (1f - far)
            add(BloomStroke(width = outer * 2f, alpha = 1f - (1f - strength) / (1f - reached)))
            reached = strength
        }
    }

    /** Square spiral, glyph space: M10 170 V10 H50 V170 H20 V20 H40 V160 H30 V37. */
    private val spiralGlyph = listOf(
        10f to 170f, 10f to 10f, 50f to 10f, 50f to 170f, 20f to 170f,
        20f to 20f, 40f to 20f, 40f to 160f, 30f to 160f, 30f to 37f,
    )

    /** Square core, glyph space: M27 27 H33 V33 H27 Z. */
    private val coreGlyph = listOf(27f to 27f, 33f to 27f, 33f to 33f, 27f to 33f)

    /** The spiral's vertices in view space, from the foot of the outer leg to the inner tip. */
    val spiral: List<StonePoint> = spiralGlyph.map { (x, y) -> toView(x, y) }

    /** The core's four corners in view space. */
    val core: List<StonePoint> = coreGlyph.map { (x, y) -> toView(x, y) }

    val spiralLength: Float = spiral.zipWithNext { a, b -> distance(a, b) }.sum()

    /**
     * The part of the spiral that light has reached at [progress] (0..1, clamped) along its
     * length: whole segments, then the cut point inside the segment where it stops.
     */
    fun spiralUpTo(progress: Float): List<StonePoint> {
        val p = progress.coerceIn(0f, 1f)
        if (p >= 1f) return spiral
        var remaining = p * spiralLength
        val out = mutableListOf(spiral.first())
        for ((a, b) in spiral.zipWithNext()) {
            if (remaining <= 0f) break
            val length = distance(a, b)
            if (remaining >= length) {
                out += b
                remaining -= length
            } else {
                val t = remaining / length
                out += StonePoint(round3(a.x + (b.x - a.x) * t), round3(a.y + (b.y - a.y) * t))
                break
            }
        }
        return out
    }

    private fun toView(x: Float, y: Float) = StonePoint(round3(OFFSET_X + SCALE * x), round3(OFFSET_Y + SCALE * y))

    // Segments are axis-aligned, so the distance is the sum of both deltas (one of them zero).
    private fun distance(a: StonePoint, b: StonePoint) = abs(b.x - a.x) + abs(b.y - a.y)

    private fun round3(v: Float): Float = (v * 1000f).roundToInt() / 1000f
}

/** The core's brightness at [phase] (0..1) of one breath: full at 0, half at the midpoint. */
fun coreBreath(phase: Float): Float = 0.75f + 0.25f * cos(2f * PI.toFloat() * phase)
