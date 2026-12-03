package com.monolith.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxBlurTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private fun red(c: Int) = (c shr 16) and 0xFF
    private fun alpha(c: Int) = (c ushr 24) and 0xFF

    @Test
    fun `a flat image stays flat`() {
        val px = IntArray(25) { 0xFF336699.toInt() }
        BoxBlur.blur(px, 5, 5, radius = 2)
        px.forEach { assertEquals(0xFF336699.toInt(), it) }
    }

    @Test
    fun `one pass spreads a pixel evenly over its neighbours`() {
        val px = IntArray(81) { black }
        px[4 * 9 + 4] = white
        BoxBlur.blur(px, 9, 9, radius = 1, passes = 1)
        val expected = Math.round(255 / 9f)
        for (y in 3..5) for (x in 3..5) assertEquals(expected, red(px[y * 9 + x]))
        assertEquals(0, red(px[0]))
        assertEquals(0, red(px[80]))
        // Alpha was 255 everywhere, so it stays 255.
        assertEquals(255, alpha(px[4 * 9 + 4]))
    }

    @Test
    fun `blurring keeps the light it was given`() {
        val px = IntArray(15 * 15) { black }
        px[7 * 15 + 7] = white
        BoxBlur.blur(px, 15, 15, radius = 2)
        val sum = px.sumOf { red(it) }
        assertEquals(255.0, sum.toDouble(), 12.0)
    }

    @Test
    fun `a radius wider than the image doesn't run off its edges`() {
        val px = intArrayOf(black, white, black, white, black, white, black, white, black, white, black, white)
        BoxBlur.blur(px, 4, 3, radius = 50)
        // Edges are clamped, so the result is a soft grey everywhere, never past the inputs.
        px.forEach { assertTrue("red ${red(it)}", red(it) in 64..192) }
    }
}
