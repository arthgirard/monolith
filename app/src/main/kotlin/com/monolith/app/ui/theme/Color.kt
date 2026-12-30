package com.monolith.app.ui.theme

import androidx.compose.ui.graphics.Color

// Two palettes, chosen by whether Monolith is on, never by the system theme. Off is a pale, cool
// day with the stone dormant; locked in is a midnight sky with Pearl light in the carving. The
// switch between them is the event, so neither follows dark mode.

/** Monolith off: pale cool grey ground, graphite ink, the stone unlit. */
object OffPalette {
    /** The page under a scene is its ground. */
    val background = Color(0xFFE9EAEE)
    val text = Color(0xFF1B1D23)
    /** Grouped rows and cards sit on the background in true white. */
    val card = Color(0xFFFFFFFF)
    val tabBar = Color(0xFFF7F8F9)

    // The stone, dormant: a dark slab with the glyph cut into it.
    val slab = Color(0xFF26282F)
    /** The lit edge of each cut, offset down-right so the groove reads as carved. */
    val lip = Color(0xFF686B75)
    val groove = Color(0xFF0E0F13)
    /** The bottom of the cut, a step lighter than the groove's shadow. */
    val floor = Color(0xFF1C1E24)

    /** The one colour data gets (chart bars, the friends live dot). Nothing else uses it. */
    val data = Color(0xFF4058C8)
}

/** Monolith off, as a scene: a pale day sky down to a lavender-grey horizon, and the ground. */
object DayPalette {
    val skyTop = Color(0xFFF7F7FA)
    val skyMid = Color(0xFFEEEFF4)
    val skyLow = Color(0xFFE1E2EA)
    val horizon = Color(0xFFD2D4E0)
    val ground = Color(0xFFE9EAEE)
}

/**
 * Frosted glass over the scene. The tint alphas are for a blurred backdrop; without blur (below
 * Android 12) the fallback alphas make the surface opaque enough to read over the sharp scene.
 */
object GlassPalette {
    val offTint = Color.White
    const val offTintAlpha = 0.42f
    const val offFallbackAlpha = 0.80f
    val offBorder = Color.White.copy(alpha = 0.65f)
    val offHighlight = Color.White.copy(alpha = 0.75f)
    val offSelected = Color.White.copy(alpha = 0.85f)

    val nightTint = Color(0xFF181E30)
    const val nightTintAlpha = 0.42f
    const val nightFallbackAlpha = 0.85f

    /** Pop-ups (dialogs, sheets) carry text to read in one go, so they sit on a firmer tint. */
    const val offPopupAlpha = 0.72f
    const val nightPopupAlpha = 0.72f
    const val offPopupFallbackAlpha = 0.92f
    const val nightPopupFallbackAlpha = 0.94f
    val nightBorder = Color(0xFFD8D7EE).copy(alpha = 0.14f)
    val nightHighlight = Color(0xFFD8D7EE).copy(alpha = 0.10f)
    val nightSelected = Color(0xFFD8D7EE).copy(alpha = 0.18f)
}

/** Monolith locked in: deep navy sky to a slate horizon, Pearl light, a white core. */
object MidnightPalette {
    val skyTop = Color(0xFF0A0E1A)
    val skyMid = Color(0xFF121A2E)
    val skyLow = Color(0xFF24304A)
    val horizon = Color(0xFF3E4A66)
    val ground = Color(0xFF0F1422)
    /** A cool white, of a kind with the Pearl light. */
    val text = Color(0xFFECECF5)
    val card = Color(0xFF161C2C)
    val tabBar = Color(0xFF0C111D)

    val slab = Color(0xFF111626)
    val groove = Color(0xFF05070D)
    /** The light in the grooves and along the horizon: silver with a breath of lavender. */
    val light = Color(0xFFD8D7EE)
    val core = Color(0xFFFFFFFF)

    /** The data colour on Midnight: cobalt lifted to read on the navy. */
    val data = Color(0xFF8FA2F0)
}

// Errors keep one red family across both palettes.
val MonolithRed = Color(0xFFB3261E)
val RedSoft = Color(0xFFE8908A)
val RedWashLight = Color(0xFFF6DEDC)
val RedWashDark = Color(0xFF331A18)
