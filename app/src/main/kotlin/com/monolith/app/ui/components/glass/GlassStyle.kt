package com.monolith.app.ui.components.glass

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.GlassPalette
import com.monolith.app.ui.theme.LocalLockedIn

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

private val BlurRadius = 22.dp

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
