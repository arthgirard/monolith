package com.monolith.app.ui.components.glass

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.GlassPalette
import com.monolith.app.ui.theme.LocalLockedIn
import com.monolith.app.ui.theme.MidnightPalette

/**
 * How a glass surface paints: its [tint] over the blurred scene, a thin [border], a [highlight]
 * along its top edge, and the [selected] fill for the chosen item of a glass control.
 */
data class GlassStyle(
    val tint: Color,
    val border: Color,
    val highlight: Color,
    val selected: Color,
    val blurRadius: Dp,
)

/** Real blur needs RenderEffect, Android 12 and up. */
fun blurSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * The glass for the palette ([lockedIn]) and whether the scene behind is blurred. Without blur
 * the tint rises to the fallback alpha: a 42% tint over a sharp scene would not read.
 */
fun glassStyle(lockedIn: Boolean, blur: Boolean): GlassStyle = if (lockedIn) {
    GlassStyle(
        tint = GlassPalette.nightTint.copy(alpha = if (blur) GlassPalette.nightTintAlpha else GlassPalette.nightFallbackAlpha),
        border = GlassPalette.nightBorder,
        highlight = GlassPalette.nightHighlight,
        selected = GlassPalette.nightSelected,
        blurRadius = if (blur) BlurRadius else 0.dp,
    )
} else {
    GlassStyle(
        tint = GlassPalette.offTint.copy(alpha = if (blur) GlassPalette.offTintAlpha else GlassPalette.offFallbackAlpha),
        border = GlassPalette.offBorder,
        highlight = GlassPalette.offHighlight,
        selected = GlassPalette.offSelected,
        blurRadius = if (blur) BlurRadius else 0.dp,
    )
}

/** The glass [night] of the way from day (0) to Midnight (1), for a surface that follows a hold's sky. */
fun glassStyle(night: Float, blur: Boolean): GlassStyle {
    val day = glassStyle(lockedIn = false, blur = blur)
    val midnight = glassStyle(lockedIn = true, blur = blur)
    return when {
        night <= 0f -> day
        night >= 1f -> midnight
        else -> GlassStyle(
            tint = lerp(day.tint, midnight.tint, night),
            border = lerp(day.border, midnight.border, night),
            highlight = lerp(day.highlight, midnight.highlight, night),
            selected = lerp(day.selected, midnight.selected, night),
            blurRadius = day.blurRadius,
        )
    }
}

private val BlurRadius = 22.dp

/**
 * How far night has come ahead of the lock while the stone is held: 0 day, 1 Midnight. Home sets
 * it; whatever floats over Home follows it, since the theme only changes once the lock is on.
 */
val LocalHoldNight = staticCompositionLocalOf<MutableFloatState> { mutableFloatStateOf(0f) }

/**
 * How far words have gone to Midnight's ink at [night]. They turn quickly, halfway: changing as
 * slowly as the glass, both would meet at the same grey and the words would vanish.
 */
internal fun inkNight(night: Float): Float = ((night - 0.4f) / 0.2f).coerceIn(0f, 1f)

/** The theme's ink for words and icons on the scene, turned for the night a hold has brought. */
@Composable
fun holdInk(): Color =
    lerp(MaterialTheme.colorScheme.onBackground, MidnightPalette.text, inkNight(LocalHoldNight.current.floatValue))

/**
 * The glass for a pop-up (a dialog, a sheet): the panel glass with a firmer tint, since a pop-up
 * is read rather than glanced at. [windowBlurred] says its window blurs the screen behind it.
 */
fun popupGlassStyle(lockedIn: Boolean, windowBlurred: Boolean): GlassStyle {
    val base = glassStyle(lockedIn, blur = windowBlurred)
    val alpha = when {
        lockedIn && windowBlurred -> GlassPalette.nightPopupAlpha
        lockedIn -> GlassPalette.nightPopupFallbackAlpha
        windowBlurred -> GlassPalette.offPopupAlpha
        else -> GlassPalette.offPopupFallbackAlpha
    }
    return base.copy(tint = base.tint.copy(alpha = alpha), blurRadius = 0.dp)
}

/** Whether the theme is Midnight, for glass. */
@Composable
fun isLockedInTheme(): Boolean = LocalLockedIn.current
