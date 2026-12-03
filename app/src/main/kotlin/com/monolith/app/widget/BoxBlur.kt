package com.monolith.app.widget

/**
 * A plain box blur over ARGB pixels, for the widget's glass. Three passes come close to a
 * Gaussian. RenderEffect would need a hardware canvas and API 31; this runs anywhere, and the
 * images it gets are small (one pixel per dp of the widget).
 */
object BoxBlur {

    /** Blurs [pixels] ([width] x [height], row-major) in place. Samples past an edge repeat it. */
    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3) {
        if (radius <= 0 || width <= 0 || height <= 0) return
        val scratch = IntArray(pixels.size)
        repeat(passes) {
            pass(pixels, scratch, width, height, radius, horizontal = true)
            pass(scratch, pixels, width, height, radius, horizontal = false)
        }
    }

    private fun pass(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        val length = if (horizontal) width else height
        val lines = if (horizontal) height else width
        val window = 2 * radius + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, length - 1)
                return if (horizontal) src[line * width + c] else src[c * width + line]
            }
            var a = 0; var r = 0; var g = 0; var b = 0
            for (i in -radius..radius) {
                val p = at(i)
                a += p ushr 24; r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
            }
            for (i in 0 until length) {
                val out = (Math.round(a / window.toFloat()) shl 24) or
                    (Math.round(r / window.toFloat()) shl 16) or
                    (Math.round(g / window.toFloat()) shl 8) or
                    Math.round(b / window.toFloat())
                if (horizontal) dst[line * width + i] = out else dst[i * width + line] = out
                val leaving = at(i - radius)
                val entering = at(i + radius + 1)
                a += (entering ushr 24) - (leaving ushr 24)
                r += ((entering shr 16) and 0xFF) - ((leaving shr 16) and 0xFF)
                g += ((entering shr 8) and 0xFF) - ((leaving shr 8) and 0xFF)
                b += (entering and 0xFF) - (leaving and 0xFF)
            }
        }
    }
}
